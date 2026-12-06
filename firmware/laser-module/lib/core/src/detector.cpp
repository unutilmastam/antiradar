#include "detector.h"

namespace ogoh {

Detection Detector::analyze(const uint32_t* timestamps, size_t n, uint16_t widePulses, uint32_t nowUs,
                            bool learning) {
  Detection out;
  const Result result = classify(timestamps, n, widePulses, config_);

  if (active_ && nowUs - lastLaserUs_ > kQuietUs) {
    active_ = false;
  }
  if (result.verdict == Verdict::kLaser && nowUs - result.packet.lastUs <= kFreshUs) {
    if (!active_) {
      active_ = true;
      noiseReported_ = false;
      evented_ = false;
      episodeStartUs_ = nowUs;
    }
    lastLaserUs_ = nowUs;
    if (nowUs - episodeStartUs_ > kContinuousUs) {
      if (!noiseReported_) {
        noiseReported_ = true;
        out.event = true;
        out.type = EventType::kNoise;
      }
    } else if (!evented_ || nowUs - lastEventUs_ >= kEventGapUs) {
      evented_ = true;
      lastEventUs_ = nowUs;
      out.event = true;
      out.type = EventType::kLaser;
    }
    out.prfHz = result.prfHz;
    out.pulses = result.packet.pulses;
  }

  if (learning) {
    const Packet& p = result.packet;
    const bool finished = p.pulses >= kRawMinPulses && nowUs - p.lastUs > config_.packetGapUs;
    if (finished && (!rawSent_ || p.lastUs != lastRawEndUs_)) {
      rawSent_ = true;
      lastRawEndUs_ = p.lastUs;
      out.raw = true;
      out.rawPacket = p;
    }
  }
  return out;
}

}  // namespace ogoh
