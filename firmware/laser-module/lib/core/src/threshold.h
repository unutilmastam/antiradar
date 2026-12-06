// Automatic comparator threshold (docs/08-laser-module.md §3.2).
#pragma once

#include <cstdint>

namespace ogoh {

class AutoThreshold {
 public:
  static constexpr uint32_t kStepMs = 2000;
  static constexpr uint32_t kQuietMs = 10000;
  static constexpr uint16_t kNoisyPulses = 2000;  // per 500 ms

  explicit AutoThreshold(uint8_t sensitivity = 1);

  // 0 = Past (low), 1 = O'rta, 2 = Yuqori. Higher sensitivity = lower threshold limits.
  void setSensitivity(uint8_t sensitivity);
  void update(uint32_t nowMs, uint16_t pulsesInWindow);
  uint8_t level() const { return level_; }
  uint8_t min() const { return min_; }
  uint8_t max() const { return max_; }

 private:
  uint8_t level_ = 0;
  uint8_t min_ = 0;
  uint8_t max_ = 255;
  bool started_ = false;
  uint32_t lastStepMs_ = 0;
  uint32_t lastPulseMs_ = 0;
};

}  // namespace ogoh
