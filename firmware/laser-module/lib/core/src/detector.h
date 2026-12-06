// Turns classifier results into BLE events (docs/08-laser-module.md §3.3, §3.5, §4.1).
#pragma once

#include <cstddef>
#include <cstdint>

#include "classifier.h"

namespace ogoh {

enum class EventType : uint8_t { kLaser = 1, kRadar = 2, kNoise = 3, kTest = 4 };

struct Detection {
  bool event = false;
  EventType type = EventType::kLaser;
  uint16_t prfHz = 0;
  uint16_t pulses = 0;
  bool raw = false;      // learning mode: a finished packet to stream
  Packet rawPacket;      // indexes into the analysed window
};

class Detector {
 public:
  static constexpr uint32_t kEventGapUs = 250000;      // one EVENT per 250 ms while a packet lasts
  static constexpr uint32_t kContinuousUs = 20000000;  // > 20 s non-stop: ADAS lidar, reported as NOISE
  static constexpr uint32_t kQuietUs = 3000000;        // 3 s of silence ends an episode
  static constexpr uint16_t kRawMinPulses = 4;
  static constexpr uint32_t kFreshUs = 70000;          // a packet older than this has ended: no new EVENT

  // Called every 50 ms with the pulses of the last 500 ms (ascending, µs, may wrap).
  Detection analyze(const uint32_t* timestamps, size_t n, uint16_t widePulses, uint32_t nowUs, bool learning);

 private:
  bool active_ = false;
  bool noiseReported_ = false;
  bool evented_ = false;
  uint32_t episodeStartUs_ = 0;
  uint32_t lastLaserUs_ = 0;
  uint32_t lastEventUs_ = 0;
  bool rawSent_ = false;
  uint32_t lastRawEndUs_ = 0;
  ClassifierConfig config_;
};

}  // namespace ogoh
