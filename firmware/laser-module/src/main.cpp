// OGOH Laser module firmware (docs/08-laser-module.md). Passive receiver only: nothing is emitted.
//
// Loop: every 50 ms the pulses of the last 500 ms go through the classifier (lib/core); LASER/NOISE become
// BLE EVENTs, STATUS is notified every 5 s, the comparator threshold adapts every 2 s.

#include <Arduino.h>
#include <Preferences.h>
#include <esp_system.h>

#include <algorithm>

#include "ble_link.h"
#include "capture.h"
#include "detector.h"
#include "esp_flash.h"
#include "ota_session.h"
#include "protocol.h"
#include "threshold.h"

#ifndef REAR_PULSE_PIN
#define REAR_PULSE_PIN -1
#endif
#ifndef WIDE_PULSE_PIN
#define WIDE_PULSE_PIN -1
#endif
#ifndef BUZZER_PIN
#define BUZZER_PIN -1
#endif
#ifndef VIN_ADC_PIN
#define VIN_ADC_PIN -1
#endif
#ifndef VIN_DIVIDER
#define VIN_DIVIDER 11
#endif

namespace {

constexpr uint32_t kTickMs = 50;
constexpr uint32_t kWindowUs = 500000;
constexpr uint32_t kStatusMs = 5000;
constexpr uint32_t kAlertLightMs = 1000;
constexpr uint8_t kThresholdChannel = 0;
constexpr uint16_t kBuild = ogoh::fwBuild(FW_MAJOR, FW_MINOR, FW_PATCH);

struct Sensor {
  PulseRing& ring;
  ogoh::Detector detector;
  uint8_t id;
};

Sensor sensors[] = {{frontPulses(), {}, 0}, {rearPulses(), {}, 1}};
ogoh::AutoThreshold threshold;
ogoh::Config config;
EspFlash flash;
ogoh::OtaSession* ota = nullptr;
Preferences prefs;

volatile bool learning = false;
volatile bool testRequested = false;
volatile bool rebootRequested = false;
uint32_t lastTickMs = 0;
uint32_t lastStatusMs = 0;
uint32_t alertUntilMs = 0;
uint32_t rebootAtMs = 0;
uint32_t window[PulseRing::kSize];
uint32_t wideWindow[PulseRing::kSize];

void setLed(bool on) {
#if STATUS_LED_ACTIVE_LOW
  digitalWrite(STATUS_LED_PIN, on ? LOW : HIGH);
#else
  digitalWrite(STATUS_LED_PIN, on ? HIGH : LOW);
#endif
}

void setBuzzer(bool on) {
  if (BUZZER_PIN >= 0) {
    digitalWrite(BUZZER_PIN, on ? HIGH : LOW);
  }
}

void saveConfig(const ogoh::Config& value) {
  config = value;
  threshold.setSensitivity(value.sensitivity);
  prefs.putUChar("sens", value.sensitivity);
  prefs.putUChar("buzz", value.buzzer);
  prefs.putUChar("rear", value.rearEnabled);
}

void onCommand(ogoh::Command command) {
  switch (command) {
    case ogoh::Command::kTest:
      testRequested = true;
      break;
    case ogoh::Command::kLearnOn:
      learning = true;
      break;
    case ogoh::Command::kLearnOff:
      learning = false;
      break;
    case ogoh::Command::kReboot:
      rebootRequested = true;
      break;
  }
}

size_t onOtaControl(const uint8_t* data, size_t len, uint8_t* out) { return ota->onControl(data, len, out); }
size_t onOtaData(const uint8_t* data, size_t len, uint8_t* out) { return ota->onData(data, len, out); }

void onDisconnect() {
  learning = false;  // §4.4: learning ends with the connection
  if (ota->active()) {
    const uint8_t abort = static_cast<uint8_t>(ogoh::OtaOp::kAbort);
    uint8_t out[ogoh::OtaSession::kResponseSize];
    ota->onControl(&abort, 1, out);
  }
}

void sendEvent(ogoh::EventType type, uint8_t sensor, uint16_t prfHz, uint16_t pulses) {
  uint8_t out[ogoh::kEventSize];
  ogoh::encodeEvent(out, type, sensor, threshold.level(), prfHz, pulses, millis());
  if (link::connected()) {
    link::sendEvent(out, sizeof(out));
  }
  if (type == ogoh::EventType::kLaser || type == ogoh::EventType::kTest) {
    alertUntilMs = millis() + kAlertLightMs;
  }
}

void sendStatus() {
  uint8_t flags = ogoh::kFlagArmed;
  if (learning) flags |= ogoh::kFlagLearning;
  if (ota->active()) flags |= ogoh::kFlagOta;
  uint16_t vinMv = 0;
  if (VIN_ADC_PIN >= 0) {
    vinMv = static_cast<uint16_t>(analogReadMilliVolts(VIN_ADC_PIN) * VIN_DIVIDER);
  }
  const int8_t temp = static_cast<int8_t>(temperatureRead());
  uint8_t out[ogoh::kStatusSize];
  ogoh::encodeStatus(out, flags, vinMv, temp, threshold.level(), kBuild);
  link::sendStatus(out, sizeof(out));
}

void analyse(uint32_t nowUs) {
  const size_t wide = WIDE_PULSE_PIN >= 0 ? widePulses().window(nowUs, kWindowUs, wideWindow) : 0;
  uint16_t frontCount = 0;
  for (Sensor& s : sensors) {
    if (s.id == 1 && (REAR_PULSE_PIN < 0 || config.rearEnabled == 0)) {
      continue;
    }
    const size_t n = s.ring.window(nowUs, kWindowUs, window);
    if (s.id == 0) {
      frontCount = static_cast<uint16_t>(n);
    }
    const ogoh::Detection d = s.detector.analyze(window, n, static_cast<uint16_t>(wide), nowUs, learning);
    if (d.event) {
      sendEvent(d.type, s.id, d.prfHz, d.pulses);
    }
    if (d.raw && link::connected()) {
      uint8_t raw[256];
      const size_t len = ogoh::encodeRaw(raw, std::min(sizeof(raw), link::maxPayload()), s.id, millis(), window,
                                         d.rawPacket.first, d.rawPacket.pulses);
      if (len > 0) {
        link::sendRaw(raw, len);
      }
    }
  }
  threshold.update(millis(), frontCount);
  ledcWrite(kThresholdChannel, threshold.level());
}

void indicate(uint32_t nowMs) {
  const bool alert = static_cast<int32_t>(alertUntilMs - nowMs) > 0;
  if (alert) {
    setLed((nowMs / 100) % 2 == 0);
  } else if (link::connected()) {
    setLed(true);
  } else {
    setLed((nowMs / 1000) % 2 == 0);
  }
  // Buzzer only without a phone: the app has its own sound (§2.2 "Indikator").
  setBuzzer(alert && config.buzzer == 1 && !link::connected() && (nowMs / 150) % 2 == 0);
}

}  // namespace

void setup() {
  pinMode(STATUS_LED_PIN, OUTPUT);
  setLed(false);
  if (BUZZER_PIN >= 0) {
    pinMode(BUZZER_PIN, OUTPUT);
    setBuzzer(false);
  }
  Serial.begin(115200);
  Serial.printf("OGOH Laser fw %s\n", FW_VERSION);

  prefs.begin("ogoh", false);
  config.sensitivity = prefs.getUChar("sens", 1);
  config.buzzer = prefs.getUChar("buzz", 1);
  config.rearEnabled = prefs.getUChar("rear", 0);
  threshold.setSensitivity(config.sensitivity);

  ledcSetup(kThresholdChannel, 20000, 8);
  ledcAttachPin(THRESHOLD_PWM_PIN, kThresholdChannel);
  ledcWrite(kThresholdChannel, threshold.level());
  captureBegin(PULSE_PIN, REAR_PULSE_PIN, WIDE_PULSE_PIN);

  static ogoh::OtaSession session(flash, flash.capacity());
  ota = &session;

  uint8_t mac[6];
  esp_read_mac(mac, ESP_MAC_BT);
  char name[16];
  snprintf(name, sizeof(name), "OGOH-L-%02X%02X", mac[4], mac[5]);
  LinkHandlers handlers;
  handlers.onConfig = saveConfig;
  handlers.onCommand = onCommand;
  handlers.onOtaControl = onOtaControl;
  handlers.onOtaData = onOtaData;
  handlers.onDisconnect = onDisconnect;
  link::begin(name, config, handlers);
}

void loop() {
  const uint32_t nowMs = millis();
  if (nowMs - lastTickMs >= kTickMs) {
    lastTickMs = nowMs;
    analyse(static_cast<uint32_t>(esp_timer_get_time()));
  }
  if (testRequested) {
    testRequested = false;
    sendEvent(ogoh::EventType::kTest, 0, 0, 0);
  }
  if (link::connected() && nowMs - lastStatusMs >= kStatusMs) {
    lastStatusMs = nowMs;
    sendStatus();
  }
  if ((ota->rebootPending() || rebootRequested) && rebootAtMs == 0) {
    rebootAtMs = nowMs + 1000;  // let the END response reach the phone
  }
  if (rebootAtMs != 0 && static_cast<int32_t>(nowMs - rebootAtMs) >= 0) {
    ESP.restart();
  }
  indicate(nowMs);
  delay(1);
}
