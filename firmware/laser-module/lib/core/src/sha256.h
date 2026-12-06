// Small SHA-256 (FIPS 180-4) so the OTA image check is the same code on the host and on the chip.
#pragma once

#include <cstddef>
#include <cstdint>

namespace ogoh {

class Sha256 {
 public:
  static constexpr size_t kDigestSize = 32;

  Sha256();
  void update(const uint8_t* data, size_t len);
  void finish(uint8_t digest[kDigestSize]);

 private:
  void block(const uint8_t* chunk);

  uint32_t state_[8];
  uint8_t buffer_[64];
  size_t buffered_ = 0;
  uint64_t length_ = 0;
};

}  // namespace ogoh
