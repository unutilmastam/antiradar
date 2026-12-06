#include "threshold.h"

#include <algorithm>

namespace ogoh {

namespace {

struct Range {
  uint8_t min;
  uint8_t max;
};
constexpr Range kRanges[] = {{140, 250}, {90, 230}, {50, 210}};

}  // namespace

AutoThreshold::AutoThreshold(uint8_t sensitivity) { setSensitivity(sensitivity); }

void AutoThreshold::setSensitivity(uint8_t sensitivity) {
  const Range r = kRanges[sensitivity > 2 ? 1 : sensitivity];
  min_ = r.min;
  max_ = r.max;
  level_ = static_cast<uint8_t>(min_ + (max_ - min_) / 3);
}

void AutoThreshold::update(uint32_t nowMs, uint16_t pulsesInWindow) {
  if (!started_) {
    started_ = true;
    lastStepMs_ = nowMs;
    lastPulseMs_ = nowMs;
  }
  if (pulsesInWindow > 0) {
    lastPulseMs_ = nowMs;
  }
  if (nowMs - lastStepMs_ < kStepMs) {
    return;
  }
  lastStepMs_ = nowMs;
  if (pulsesInWindow > kNoisyPulses) {
    level_ = static_cast<uint8_t>(std::min<int>(max_, level_ + std::max(1, level_ * 5 / 100)));
  } else if (nowMs - lastPulseMs_ >= kQuietMs) {
    level_ = static_cast<uint8_t>(std::max<int>(min_, level_ - std::max(1, level_ * 2 / 100)));
  }
}

}  // namespace ogoh
