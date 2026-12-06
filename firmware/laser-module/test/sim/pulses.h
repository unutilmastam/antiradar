// Synthetic pulse trains for the host "bench test" (docs/08-laser-module.md §5.1, software part).
#pragma once

#include <cstdint>
#include <random>
#include <vector>

#include "detector.h"

namespace sim {

using Pulses = std::vector<uint32_t>;

// Regular train: `prfHz` with relative jitter, starting at `startUs`, lasting `durationUs`.
inline Pulses train(double prfHz, uint32_t startUs, uint32_t durationUs, double jitter, uint32_t seed = 1) {
  std::mt19937 rng(seed);
  std::normal_distribution<double> noise(0.0, jitter > 0 ? jitter : 1.0);
  Pulses out;
  const double ipi = 1e6 / prfHz;
  for (double t = 0; t < durationUs; t += ipi * (1.0 + (jitter > 0 ? noise(rng) : 0.0))) {
    out.push_back(startUs + static_cast<uint32_t>(t));
  }
  return out;
}

// Random pulses with exponential gaps (mean `meanGapUs`).
inline Pulses random(double meanGapUs, uint32_t startUs, uint32_t durationUs, uint32_t seed = 7) {
  std::mt19937 rng(seed);
  std::exponential_distribution<double> gap(1.0 / meanGapUs);
  Pulses out;
  for (double t = gap(rng); t < durationUs; t += gap(rng)) {
    out.push_back(startUs + static_cast<uint32_t>(t));
  }
  return out;
}

// IR remote: 38 kHz carrier bursts of 560 µs every 1.1 ms.
inline Pulses remote(uint32_t startUs, uint32_t durationUs) {
  Pulses out;
  for (uint32_t burst = 0; burst < durationUs; burst += 1125) {
    for (uint32_t t = 0; t < 560; t += 26) {
      out.push_back(startUs + burst + t);
    }
  }
  return out;
}

struct Run {
  int laser = 0;
  int noise = 0;
  int raw = 0;
  uint16_t lastPrf = 0;
};

// Runs the 50 ms analysis loop of main.cpp over `pulses` (ascending, no wrap) until `endUs`.
inline Run run(const Pulses& pulses, uint32_t startUs, uint32_t endUs, bool learning = false) {
  ogoh::Detector detector;
  Run result;
  size_t lo = 0;
  size_t hi = 0;
  for (uint32_t now = startUs; now <= endUs; now += 50000) {
    while (hi < pulses.size() && pulses[hi] <= now) {
      ++hi;
    }
    while (lo < hi && now - pulses[lo] > 500000) {
      ++lo;
    }
    const ogoh::Detection d = detector.analyze(pulses.data() + lo, hi - lo, 0, now, learning);
    if (d.event && d.type == ogoh::EventType::kLaser) {
      ++result.laser;
      result.lastPrf = d.prfHz;
    }
    if (d.event && d.type == ogoh::EventType::kNoise) {
      ++result.noise;
    }
    if (d.raw) {
      ++result.raw;
    }
  }
  return result;
}

}  // namespace sim
