// OTA over BLE (docs/08-laser-module.md §4.6). Flash access sits behind FlashSink so the protocol is host-tested.
#pragma once

#include <cstddef>
#include <cstdint>

#include "sha256.h"

namespace ogoh {

class FlashSink {
 public:
  virtual ~FlashSink() = default;
  virtual bool begin(uint32_t size) = 0;
  virtual bool write(const uint8_t* data, size_t len) = 0;
  virtual bool finish() = 0;  // validate the image and make it the boot partition
  virtual void abort() = 0;
};

enum class OtaOp : uint8_t { kBegin = 1, kEnd = 2, kAbort = 3, kProgress = 16 };
enum class OtaStatus : uint8_t {
  kOk = 0, kBusy = 1, kBadSize = 2, kFlashError = 3, kHashMismatch = 4, kBadSequence = 5, kNotStarted = 6,
  kBadImage = 7
};

class OtaSession {
 public:
  static constexpr size_t kResponseSize = 6;
  static constexpr uint16_t kAckEvery = 16;
  static constexpr uint8_t kImageMagic = 0xE9;

  OtaSession(FlashSink& sink, uint32_t maxSize) : sink_(sink), maxSize_(maxSize) {}

  // Each returns the response length (kResponseSize) or 0 when nothing is to be sent.
  size_t onControl(const uint8_t* data, size_t len, uint8_t out[kResponseSize]);
  size_t onData(const uint8_t* data, size_t len, uint8_t out[kResponseSize]);

  bool active() const { return active_; }
  bool rebootPending() const { return rebootPending_; }

 private:
  size_t respond(uint8_t out[kResponseSize], OtaOp op, OtaStatus status);
  void stop();

  FlashSink& sink_;
  uint32_t maxSize_;
  bool active_ = false;
  bool rebootPending_ = false;
  uint32_t size_ = 0;
  uint32_t received_ = 0;
  uint16_t nextSeq_ = 0;
  uint8_t expected_[Sha256::kDigestSize] = {};
  Sha256 hash_;
};

}  // namespace ogoh
