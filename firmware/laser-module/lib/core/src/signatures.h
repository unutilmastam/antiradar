// Known laser gun signatures (docs/08-laser-module.md §3.4). Compiled in; new ones ship with firmware OTA.
#pragma once

#include <cstddef>
#include <cstdint>

namespace ogoh {

struct Signature {
  const char* id;
  uint32_t ipiMinUs;
  uint32_t ipiMaxUs;
  float cvMax;
  uint16_t minPulses;
};

constexpr Signature kSignatures[] = {
    {"unknown-generic", 200, 10000, 0.15f, 8},
};
constexpr size_t kSignatureCount = sizeof(kSignatures) / sizeof(kSignatures[0]);

}  // namespace ogoh
