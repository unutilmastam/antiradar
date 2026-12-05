// OGOH Laser module — Phase 0 skeleton: blinks the status LED at 1 Hz.
// Pulse capture, classifier and BLE GATT arrive in Phase 9 (docs/08-laser-module.md).

#include <Arduino.h>

namespace {

constexpr uint8_t kLedPin = STATUS_LED_PIN;
constexpr uint32_t kBlinkHalfPeriodMs = 500;

void setLed(bool on) {
#if STATUS_LED_ACTIVE_LOW
  digitalWrite(kLedPin, on ? LOW : HIGH);
#else
  digitalWrite(kLedPin, on ? HIGH : LOW);
#endif
}

bool ledOn = false;
uint32_t lastToggleMs = 0;

}  // namespace

void setup() {
  pinMode(kLedPin, OUTPUT);
  setLed(false);
  Serial.begin(115200);
  Serial.printf("OGOH Laser fw %s\n", FW_VERSION);
}

void loop() {
  const uint32_t now = millis();
  if (now - lastToggleMs >= kBlinkHalfPeriodMs) {
    lastToggleMs = now;
    ledOn = !ledOn;
    setLed(ledOn);
  }
  delay(1);
}
