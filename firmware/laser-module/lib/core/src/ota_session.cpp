#include "ota_session.h"

#include <cstring>

#include "protocol.h"

namespace ogoh {

size_t OtaSession::respond(uint8_t out[kResponseSize], OtaOp op, OtaStatus status) {
  out[0] = static_cast<uint8_t>(op);
  out[1] = static_cast<uint8_t>(status);
  putU32(out + 2, received_);
  return kResponseSize;
}

void OtaSession::stop() {
  if (active_) {
    sink_.abort();
  }
  active_ = false;
}

size_t OtaSession::onControl(const uint8_t* data, size_t len, uint8_t out[kResponseSize]) {
  if (len == 0) {
    return 0;
  }
  switch (static_cast<OtaOp>(data[0])) {
    case OtaOp::kBegin: {
      if (len != 1 + 4 + Sha256::kDigestSize) {
        return respond(out, OtaOp::kBegin, OtaStatus::kBadSize);
      }
      if (active_ || rebootPending_) {
        return respond(out, OtaOp::kBegin, OtaStatus::kBusy);
      }
      const uint32_t size = getU32(data + 1);
      received_ = 0;
      if (size == 0 || size > maxSize_) {
        return respond(out, OtaOp::kBegin, OtaStatus::kBadSize);
      }
      if (!sink_.begin(size)) {
        return respond(out, OtaOp::kBegin, OtaStatus::kFlashError);
      }
      std::memcpy(expected_, data + 5, Sha256::kDigestSize);
      hash_ = Sha256();
      size_ = size;
      nextSeq_ = 0;
      active_ = true;
      return respond(out, OtaOp::kBegin, OtaStatus::kOk);
    }
    case OtaOp::kEnd: {
      if (!active_) {
        return respond(out, OtaOp::kEnd, OtaStatus::kNotStarted);
      }
      if (received_ != size_) {
        stop();
        return respond(out, OtaOp::kEnd, OtaStatus::kBadSize);
      }
      uint8_t digest[Sha256::kDigestSize];
      hash_.finish(digest);
      if (std::memcmp(digest, expected_, sizeof(digest)) != 0) {
        stop();
        return respond(out, OtaOp::kEnd, OtaStatus::kHashMismatch);
      }
      active_ = false;
      if (!sink_.finish()) {
        return respond(out, OtaOp::kEnd, OtaStatus::kFlashError);
      }
      rebootPending_ = true;
      return respond(out, OtaOp::kEnd, OtaStatus::kOk);
    }
    case OtaOp::kAbort:
      stop();
      return respond(out, OtaOp::kAbort, OtaStatus::kOk);
    default:
      return 0;
  }
}

size_t OtaSession::onData(const uint8_t* data, size_t len, uint8_t out[kResponseSize]) {
  if (!active_) {
    return respond(out, OtaOp::kProgress, OtaStatus::kNotStarted);
  }
  if (len < 3 || getU16(data) != nextSeq_ || received_ + (len - 2) > size_) {
    stop();
    return respond(out, OtaOp::kProgress, OtaStatus::kBadSequence);
  }
  const uint8_t* chunk = data + 2;
  const size_t n = len - 2;
  if (received_ == 0 && chunk[0] != kImageMagic) {
    stop();
    return respond(out, OtaOp::kProgress, OtaStatus::kBadImage);
  }
  if (!sink_.write(chunk, n)) {
    stop();
    return respond(out, OtaOp::kProgress, OtaStatus::kFlashError);
  }
  hash_.update(chunk, n);
  received_ += static_cast<uint32_t>(n);
  ++nextSeq_;
  if (nextSeq_ % kAckEvery == 0 || received_ == size_) {
    return respond(out, OtaOp::kProgress, OtaStatus::kOk);
  }
  return 0;
}

}  // namespace ogoh
