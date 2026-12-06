#include "protocol.h"

#include <algorithm>

namespace ogoh {

void putU16(uint8_t* out, uint16_t value) {
  out[0] = static_cast<uint8_t>(value);
  out[1] = static_cast<uint8_t>(value >> 8);
}

void putU32(uint8_t* out, uint32_t value) {
  for (int i = 0; i < 4; ++i) {
    out[i] = static_cast<uint8_t>(value >> (8 * i));
  }
}

uint16_t getU16(const uint8_t* in) { return static_cast<uint16_t>(in[0] | in[1] << 8); }

uint32_t getU32(const uint8_t* in) {
  return static_cast<uint32_t>(in[0]) | static_cast<uint32_t>(in[1]) << 8 | static_cast<uint32_t>(in[2]) << 16 |
         static_cast<uint32_t>(in[3]) << 24;
}

void encodeEvent(uint8_t out[kEventSize], EventType type, uint8_t sensor, uint8_t strength, uint16_t prfHz,
                 uint16_t pulses, uint32_t uptimeMs) {
  out[0] = kProtocolVersion;
  out[1] = static_cast<uint8_t>(type);
  out[2] = sensor;
  out[3] = strength;
  putU16(out + 4, prfHz);
  putU16(out + 6, pulses);
  putU32(out + 8, uptimeMs);
}

void encodeStatus(uint8_t out[kStatusSize], uint8_t flags, uint16_t vinMv, int8_t tempC, uint8_t threshold,
                  uint16_t build) {
  out[0] = kProtocolVersion;
  out[1] = flags;
  putU16(out + 2, vinMv);
  out[4] = static_cast<uint8_t>(tempC);
  out[5] = threshold;
  putU16(out + 6, build);
}

void encodeConfig(uint8_t out[kConfigSize], const Config& config) {
  out[0] = config.sensitivity;
  out[1] = config.buzzer;
  out[2] = config.rearEnabled;
  out[3] = 0;
}

bool decodeConfig(const uint8_t* data, size_t len, Config& config) {
  if (len != kConfigSize || data[0] > 2 || data[1] > 1 || data[2] > 1) {
    return false;
  }
  config.sensitivity = data[0];
  config.buzzer = data[1];
  config.rearEnabled = data[2];
  return true;
}

size_t encodeRaw(uint8_t* out, size_t capacity, uint8_t sensor, uint32_t uptimeMs, const uint32_t* timestamps,
                 size_t first, size_t pulses) {
  if (pulses < 2 || capacity < kRawHeaderSize + 2) {
    return 0;
  }
  const size_t count = std::min<size_t>({pulses - 1, (capacity - kRawHeaderSize) / 2, 255});
  out[0] = kProtocolVersion;
  out[1] = static_cast<uint8_t>(count);
  out[2] = sensor;
  out[3] = 0;
  putU32(out + 4, uptimeMs);
  for (size_t i = 0; i < count; ++i) {
    const uint32_t ipi = timestamps[first + i + 1] - timestamps[first + i];
    putU16(out + kRawHeaderSize + 2 * i, static_cast<uint16_t>(std::min<uint32_t>(ipi, 65535)));
  }
  return kRawHeaderSize + 2 * count;
}

}  // namespace ogoh
