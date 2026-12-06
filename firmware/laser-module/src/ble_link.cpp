#include "ble_link.h"

#include <NimBLEDevice.h>

namespace link {

namespace {

constexpr char kService[] = "DBAA0000-E723-40D0-9FA7-0D910D92CA9D";
constexpr char kEvent[] = "DBAA0001-E723-40D0-9FA7-0D910D92CA9D";
constexpr char kStatus[] = "DBAA0002-E723-40D0-9FA7-0D910D92CA9D";
constexpr char kConfig[] = "DBAA0003-E723-40D0-9FA7-0D910D92CA9D";
constexpr char kCommand[] = "DBAA0004-E723-40D0-9FA7-0D910D92CA9D";
constexpr char kRaw[] = "DBAA0005-E723-40D0-9FA7-0D910D92CA9D";
constexpr char kOtaCtrl[] = "DBAA0006-E723-40D0-9FA7-0D910D92CA9D";
constexpr char kOtaData[] = "DBAA0007-E723-40D0-9FA7-0D910D92CA9D";
constexpr uint16_t kMtu = 247;

LinkHandlers handlers;
NimBLEServer* server = nullptr;
NimBLECharacteristic* event = nullptr;
NimBLECharacteristic* status = nullptr;
NimBLECharacteristic* config = nullptr;
NimBLECharacteristic* raw = nullptr;
NimBLECharacteristic* otaCtrl = nullptr;
uint16_t connHandle = 0xFFFF;
ogoh::Config current;

class ServerCallbacks : public NimBLEServerCallbacks {
  void onConnect(NimBLEServer*, ble_gap_conn_desc* desc) override { connHandle = desc->conn_handle; }
  void onDisconnect(NimBLEServer*) override {
    connHandle = 0xFFFF;
    if (handlers.onDisconnect != nullptr) {
      handlers.onDisconnect();
    }
  }
};

class ConfigCallbacks : public NimBLECharacteristicCallbacks {
  void onWrite(NimBLECharacteristic* c) override {
    const NimBLEAttValue value = c->getValue();
    ogoh::Config decoded = current;
    if (ogoh::decodeConfig(value.data(), value.length(), decoded) && handlers.onConfig != nullptr) {
      handlers.onConfig(decoded);
    }
    setConfig(decoded);  // a rejected write reads back the active config
  }
};

class CommandCallbacks : public NimBLECharacteristicCallbacks {
  void onWrite(NimBLECharacteristic* c) override {
    const NimBLEAttValue value = c->getValue();
    if (value.length() == 1 && handlers.onCommand != nullptr) {
      handlers.onCommand(static_cast<ogoh::Command>(value.data()[0]));
    }
  }
};

class OtaCallbacks : public NimBLECharacteristicCallbacks {
 public:
  explicit OtaCallbacks(bool data) : data_(data) {}
  void onWrite(NimBLECharacteristic* c) override {
    const NimBLEAttValue value = c->getValue();
    uint8_t out[8];
    const auto handler = data_ ? handlers.onOtaData : handlers.onOtaControl;
    const size_t n = handler == nullptr ? 0 : handler(value.data(), value.length(), out);
    if (n > 0) {
      otaCtrl->setValue(out, n);
      otaCtrl->notify();
    }
  }

 private:
  bool data_;
};

NimBLECharacteristic* add(NimBLEService* service, const char* uuid, uint32_t properties,
                          NimBLECharacteristicCallbacks* callbacks = nullptr) {
  NimBLECharacteristic* c = service->createCharacteristic(uuid, properties);
  if (callbacks != nullptr) {
    c->setCallbacks(callbacks);
  }
  return c;
}

}  // namespace

void begin(const char* name, const ogoh::Config& initial, const LinkHandlers& h) {
  handlers = h;
  NimBLEDevice::init(name);
  NimBLEDevice::setMTU(kMtu);
  server = NimBLEDevice::createServer();
  server->setCallbacks(new ServerCallbacks());
  NimBLEService* service = server->createService(kService);
  event = add(service, kEvent, NIMBLE_PROPERTY::NOTIFY);
  status = add(service, kStatus, NIMBLE_PROPERTY::READ | NIMBLE_PROPERTY::NOTIFY);
  config = add(service, kConfig, NIMBLE_PROPERTY::READ | NIMBLE_PROPERTY::WRITE, new ConfigCallbacks());
  add(service, kCommand, NIMBLE_PROPERTY::WRITE, new CommandCallbacks());
  raw = add(service, kRaw, NIMBLE_PROPERTY::NOTIFY);
  otaCtrl = add(service, kOtaCtrl, NIMBLE_PROPERTY::WRITE | NIMBLE_PROPERTY::NOTIFY, new OtaCallbacks(false));
  add(service, kOtaData, NIMBLE_PROPERTY::WRITE_NR, new OtaCallbacks(true));
  setConfig(initial);
  service->start();
  NimBLEAdvertising* advertising = NimBLEDevice::getAdvertising();
  advertising->addServiceUUID(kService);
  advertising->setScanResponse(true);
  advertising->start();
}

bool connected() { return server != nullptr && server->getConnectedCount() > 0; }

size_t maxPayload() {
  if (!connected() || connHandle == 0xFFFF) {
    return 20;
  }
  return server->getPeerMTU(connHandle) - 3;
}

void sendEvent(const uint8_t* data, size_t len) {
  event->setValue(data, len);
  event->notify();
}

void sendStatus(const uint8_t* data, size_t len) {
  status->setValue(data, len);
  status->notify();
}

void sendRaw(const uint8_t* data, size_t len) {
  raw->setValue(data, len);
  raw->notify();
}

void setConfig(const ogoh::Config& value) {
  current = value;
  uint8_t out[ogoh::kConfigSize];
  ogoh::encodeConfig(out, value);
  config->setValue(out, sizeof(out));
}

}  // namespace link
