#include "capture.h"

#include <esp_timer.h>

namespace {

PulseRing front;
PulseRing rear;
PulseRing wide;

void IRAM_ATTR onFront() { front.push(static_cast<uint32_t>(esp_timer_get_time())); }
void IRAM_ATTR onRear() { rear.push(static_cast<uint32_t>(esp_timer_get_time())); }
void IRAM_ATTR onWide() { wide.push(static_cast<uint32_t>(esp_timer_get_time())); }

}  // namespace

void IRAM_ATTR PulseRing::push(uint32_t us) {
  portENTER_CRITICAL_ISR(&mux_);
  ring_[head_ & (kSize - 1)] = us;
  head_ = head_ + 1;
  portEXIT_CRITICAL_ISR(&mux_);
}

size_t PulseRing::window(uint32_t nowUs, uint32_t windowUs, uint32_t* out) {
  uint32_t copy[kSize];
  portENTER_CRITICAL(&mux_);
  const uint32_t head = head_;
  const size_t count = head < kSize ? head : kSize;
  for (size_t i = 0; i < count; ++i) {
    copy[i] = ring_[(head - count + i) & (kSize - 1)];
  }
  portEXIT_CRITICAL(&mux_);
  size_t n = 0;
  for (size_t i = 0; i < count; ++i) {
    if (nowUs - copy[i] <= windowUs) {
      out[n++] = copy[i];
    }
  }
  return n;
}

void captureBegin(int frontPin, int rearPin, int widePin) {
  const int pins[] = {frontPin, rearPin, widePin};
  void (*handlers[])() = {onFront, onRear, onWide};
  for (int i = 0; i < 3; ++i) {
    if (pins[i] >= 0) {
      pinMode(pins[i], INPUT);
      attachInterrupt(digitalPinToInterrupt(pins[i]), handlers[i], RISING);
    }
  }
}

PulseRing& frontPulses() { return front; }
PulseRing& rearPulses() { return rear; }
PulseRing& widePulses() { return wide; }
