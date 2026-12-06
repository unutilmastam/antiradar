// FlashSink on the ESP-IDF OTA API: writes the inactive app slot and switches boot to it.
#pragma once

#include <esp_ota_ops.h>

#include "ota_session.h"

class EspFlash : public ogoh::FlashSink {
 public:
  uint32_t capacity() const {
    const esp_partition_t* next = esp_ota_get_next_update_partition(nullptr);
    return next == nullptr ? 0 : next->size;
  }

  bool begin(uint32_t size) override {
    partition_ = esp_ota_get_next_update_partition(nullptr);
    if (partition_ == nullptr || size > partition_->size) {
      return false;
    }
    // Sequential erase keeps each BLE write short (no 1 s erase up front).
    open_ = esp_ota_begin(partition_, OTA_WITH_SEQUENTIAL_WRITES, &handle_) == ESP_OK;
    return open_;
  }

  bool write(const uint8_t* data, size_t len) override { return esp_ota_write(handle_, data, len) == ESP_OK; }

  bool finish() override {
    open_ = false;
    return esp_ota_end(handle_) == ESP_OK && esp_ota_set_boot_partition(partition_) == ESP_OK;
  }

  void abort() override {
    if (open_) {
      esp_ota_abort(handle_);
      open_ = false;
    }
  }

 private:
  const esp_partition_t* partition_ = nullptr;
  esp_ota_handle_t handle_ = 0;
  bool open_ = false;
};
