#include "classifier.h"

#include <algorithm>
#include <cmath>

namespace ogoh {

namespace {

constexpr size_t kMaxPulses = 512;

uint32_t median(uint32_t* values, size_t n) {
  std::nth_element(values, values + n / 2, values + n);
  return values[n / 2];
}

}  // namespace

Packet latestPacket(const uint32_t* timestamps, size_t n, uint32_t gapUs) {
  Packet packet;
  if (n == 0) {
    return packet;
  }
  size_t first = n - 1;
  while (first > 0 && timestamps[first] - timestamps[first - 1] <= gapUs) {
    --first;
  }
  packet.first = first;
  packet.pulses = static_cast<uint16_t>(n - first);
  packet.durationUs = timestamps[n - 1] - timestamps[first];
  packet.lastUs = timestamps[n - 1];
  return packet;
}

bool isMainsFlicker(float prfHz, float tolerance) {
  for (float base : {100.0f, 120.0f}) {
    for (float f = base; f <= 480.0f; f += base) {
      if (std::fabs(prfHz - f) <= f * tolerance) {
        return true;
      }
    }
  }
  return false;
}

Result classify(const uint32_t* timestamps, size_t n, uint16_t widePulses, const ClassifierConfig& config) {
  Result result;
  if (n > kMaxPulses) {  // keep the newest pulses, like the ring buffer on the chip
    timestamps += n - kMaxPulses;
    n = kMaxPulses;
  }
  result.packet = latestPacket(timestamps, n, config.packetGapUs);
  const Packet& packet = result.packet;
  if (packet.pulses < 2) {
    return result;
  }
  const size_t gaps = packet.pulses - 1;
  uint32_t ipi[kMaxPulses];
  size_t remote = 0;
  for (size_t i = 0; i < gaps; ++i) {
    ipi[i] = timestamps[packet.first + i + 1] - timestamps[packet.first + i];
    if (ipi[i] < config.remoteIpiUs) {
      ++remote;
    }
  }
  if (remote * 4 > gaps) {
    return result;  // IR remote, automatic door: 38 kHz bursts
  }
  if (static_cast<float>(widePulses) > config.wideShareMax * packet.pulses) {
    return result;  // sunlight / lamp: long pulses
  }

  uint32_t sorted[kMaxPulses];
  std::copy(ipi, ipi + gaps, sorted);
  const uint32_t mid = median(sorted, gaps);
  double sum = 0;
  double squares = 0;
  size_t inBand = 0;
  for (size_t i = 0; i < gaps; ++i) {
    if (ipi[i] >= mid / 2 && ipi[i] <= mid + mid / 2) {
      sum += ipi[i];
      squares += static_cast<double>(ipi[i]) * ipi[i];
      ++inBand;
    }
  }
  if (inBand == 0 || static_cast<float>(inBand) < config.bandShare * gaps) {
    return result;  // random pulses: no stable repetition rate
  }
  const double mean = sum / inBand;
  const double variance = std::max(0.0, squares / inBand - mean * mean);
  result.cv = static_cast<float>(std::sqrt(variance) / mean);
  const float prf = static_cast<float>(1e6 / mean);
  result.prfHz = static_cast<uint16_t>(std::min(65535.0f, prf + 0.5f));

  if (packet.durationUs < config.minDurationUs || isMainsFlicker(prf, config.mainsTolerance)) {
    return result;
  }
  for (size_t i = 0; i < kSignatureCount; ++i) {
    const Signature& s = kSignatures[i];
    if (packet.pulses >= s.minPulses && mean >= s.ipiMinUs && mean <= s.ipiMaxUs && result.cv <= s.cvMax) {
      result.verdict = Verdict::kLaser;
      result.signature = s.id;
      return result;
    }
  }
  return result;
}

}  // namespace ogoh
