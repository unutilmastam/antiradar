// GATT server (docs/08-laser-module.md §4, docs/ble-uuids.md) on NimBLE.
#pragma once

#include <cstddef>
#include <cstdint>

#include "protocol.h"

struct LinkHandlers {
  void (*onConfig)(const ogoh::Config& config) = nullptr;
  void (*onCommand)(ogoh::Command command) = nullptr;
  // OTA_CTRL / OTA_DATA writes; the handler fills a response (returns its length, 0 = none).
  size_t (*onOtaControl)(const uint8_t* data, size_t len, uint8_t* out) = nullptr;
  size_t (*onOtaData)(const uint8_t* data, size_t len, uint8_t* out) = nullptr;
  void (*onDisconnect)() = nullptr;
};

namespace link {

void begin(const char* name, const ogoh::Config& config, const LinkHandlers& handlers);
bool connected();
size_t maxPayload();  // ATT MTU − 3 of the current connection
void sendEvent(const uint8_t* data, size_t len);
void sendStatus(const uint8_t* data, size_t len);
void sendRaw(const uint8_t* data, size_t len);
void setConfig(const ogoh::Config& config);

}  // namespace link
