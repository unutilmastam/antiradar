// BLE payloads (docs/08-laser-module.md §4). All multi-byte fields little-endian.
#pragma once

#include <cstddef>
#include <cstdint>

#include "detector.h"

namespace ogoh {

constexpr uint8_t kProtocolVersion = 1;
constexpr size_t kEventSize = 12;
constexpr size_t kStatusSize = 8;
constexpr size_t kConfigSize = 4;
constexpr size_t kRawHeaderSize = 8;

constexpr uint8_t kFlagArmed = 0x01;
constexpr uint8_t kFlagLearning = 0x02;
constexpr uint8_t kFlagOta = 0x04;

enum class Command : uint8_t { kTest = 1, kLearnOn = 2, kLearnOff = 3, kReboot = 4 };

struct Config {
  uint8_t sensitivity = 1;
  uint8_t buzzer = 1;
  uint8_t rearEnabled = 0;
};

constexpr uint16_t fwBuild(uint8_t major, uint8_t minor, uint8_t patch) {
  return static_cast<uint16_t>((major & 0x1F) << 11 | (minor & 0x1F) << 6 | (patch & 0x3F));
}

void encodeEvent(uint8_t out[kEventSize], EventType type, uint8_t sensor, uint8_t strength, uint16_t prfHz,
                 uint16_t pulses, uint32_t uptimeMs);
void encodeStatus(uint8_t out[kStatusSize], uint8_t flags, uint16_t vinMv, int8_t tempC, uint8_t threshold,
                  uint16_t build);
void encodeConfig(uint8_t out[kConfigSize], const Config& config);
// Rejects wrong length and out-of-range values; `config` is untouched then.
bool decodeConfig(const uint8_t* data, size_t len, Config& config);
// IPIs of timestamps[first .. first + pulses); returns bytes written (0 if `capacity` < header + 1 IPI).
size_t encodeRaw(uint8_t* out, size_t capacity, uint8_t sensor, uint32_t uptimeMs, const uint32_t* timestamps,
                 size_t first, size_t pulses);

void putU16(uint8_t* out, uint16_t value);
void putU32(uint8_t* out, uint32_t value);
uint16_t getU16(const uint8_t* in);
uint32_t getU32(const uint8_t* in);

}  // namespace ogoh
