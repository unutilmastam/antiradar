// GPIO pulse capture (docs/08-laser-module.md §3.1): rising-edge interrupt → µs timestamp ring buffer.
#pragma once

#include <Arduino.h>

#include <cstddef>
#include <cstdint>

class PulseRing {
 public:
  static constexpr size_t kSize = 512;  // power of two

  void IRAM_ATTR push(uint32_t us);
  // Copies the pulses of the last `windowUs`, oldest first, into `out` (kSize entries). Returns the count.
  size_t window(uint32_t nowUs, uint32_t windowUs, uint32_t* out);

 private:
  volatile uint32_t ring_[kSize] = {};
  volatile uint32_t head_ = 0;
  portMUX_TYPE mux_ = portMUX_INITIALIZER_UNLOCKED;
};

// Attaches the interrupts. Pins < 0 are not used.
void captureBegin(int frontPin, int rearPin, int widePin);
PulseRing& frontPulses();
PulseRing& rearPulses();
PulseRing& widePulses();
