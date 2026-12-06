// Packet classifier (docs/08-laser-module.md §3.3). Pure logic, unit-tested on the host.
#pragma once

#include <cstddef>
#include <cstdint>

#include "signatures.h"

namespace ogoh {

enum class Verdict : uint8_t { kNone = 0, kLaser = 1, kNoise = 3 };

struct Packet {
  size_t first = 0;      // index of the first pulse of the packet in the input
  uint16_t pulses = 0;   // pulses in the packet
  uint32_t durationUs = 0;
  uint32_t lastUs = 0;   // timestamp of the last pulse
};

struct Result {
  Verdict verdict = Verdict::kNone;
  Packet packet;
  uint16_t prfHz = 0;
  float cv = 0.0f;
  const char* signature = nullptr;
};

struct ClassifierConfig {
  uint32_t packetGapUs = 20000;     // a longer silence ends a packet
  uint32_t minDurationUs = 30000;   // §3.3
  uint32_t remoteIpiUs = 100;       // IR remotes (38 kHz): IPI < 0.1 ms
  float bandShare = 0.8f;           // share of IPIs that must sit around the median
  float mainsTolerance = 0.02f;     // lamp flicker: 100/120 Hz and multiples up to 480 Hz
  float wideShareMax = 0.5f;        // pulses wider than 1 µs (second comparator channel)
};

// Finds the latest packet in [timestamps, n) (ascending µs) and classifies it.
// `widePulses` is how many pulses of the window the width channel saw as wide (> 1 µs).
Result classify(const uint32_t* timestamps, size_t n, uint16_t widePulses = 0,
                const ClassifierConfig& config = ClassifierConfig{});

// Latest packet only (used by the learning mode as well).
Packet latestPacket(const uint32_t* timestamps, size_t n, uint32_t gapUs);

bool isMainsFlicker(float prfHz, float tolerance);

}  // namespace ogoh
