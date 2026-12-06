// BLE payload layouts (docs/08-laser-module.md §4) and the automatic threshold (§3.2).
#include <unity.h>

#include "protocol.h"
#include "threshold.h"

namespace {

void test_event_layout() {
  uint8_t out[ogoh::kEventSize];
  ogoh::encodeEvent(out, ogoh::EventType::kLaser, 1, 200, 0x1234, 0x0056, 0xA1B2C3D4);
  const uint8_t expected[] = {1, 1, 1, 200, 0x34, 0x12, 0x56, 0x00, 0xD4, 0xC3, 0xB2, 0xA1};
  TEST_ASSERT_EQUAL_UINT8_ARRAY(expected, out, sizeof(expected));
}

void test_status_layout_and_version_encoding() {
  uint8_t out[ogoh::kStatusSize];
  ogoh::encodeStatus(out, ogoh::kFlagArmed | ogoh::kFlagLearning, 12400, -5, 130, ogoh::fwBuild(0, 9, 0));
  const uint8_t expected[] = {1, 3, 0x70, 0x30, 0xFB, 130, 0x40, 0x02};
  TEST_ASSERT_EQUAL_UINT8_ARRAY(expected, out, sizeof(expected));
  TEST_ASSERT_EQUAL_HEX16(0x0842, ogoh::fwBuild(1, 1, 2));
}

void test_config_round_trip_and_validation() {
  ogoh::Config config;
  const uint8_t good[] = {2, 0, 1, 0};
  TEST_ASSERT_TRUE(ogoh::decodeConfig(good, sizeof(good), config));
  uint8_t out[ogoh::kConfigSize];
  ogoh::encodeConfig(out, config);
  TEST_ASSERT_EQUAL_UINT8_ARRAY(good, out, sizeof(good));
  const uint8_t badSensitivity[] = {3, 0, 0, 0};
  const uint8_t shortWrite[] = {1, 1};
  TEST_ASSERT_FALSE(ogoh::decodeConfig(badSensitivity, sizeof(badSensitivity), config));
  TEST_ASSERT_FALSE(ogoh::decodeConfig(shortWrite, sizeof(shortWrite), config));
  TEST_ASSERT_EQUAL(2, config.sensitivity);
}

void test_raw_packet_clamps_and_fits_mtu() {
  const uint32_t ts[] = {10, 1010, 2010, 72010, 72011};
  uint8_t out[64];
  const size_t n = ogoh::encodeRaw(out, sizeof(out), 0, 777, ts, 0, 5);
  TEST_ASSERT_EQUAL(8 + 2 * 4, n);
  TEST_ASSERT_EQUAL(4, out[1]);
  TEST_ASSERT_EQUAL_UINT16(1000, ogoh::getU16(out + 8));
  TEST_ASSERT_EQUAL_UINT16(65535, ogoh::getU16(out + 12));
  TEST_ASSERT_EQUAL_UINT16(1, ogoh::getU16(out + 14));
  TEST_ASSERT_EQUAL_UINT32(777, ogoh::getU32(out + 4));
  TEST_ASSERT_EQUAL(8 + 2 * 2, ogoh::encodeRaw(out, 13, 0, 0, ts, 0, 5));
}

void test_threshold_rises_on_noise_and_falls_when_quiet() {
  ogoh::AutoThreshold t(1);
  const uint8_t start = t.level();
  t.update(0, 3000);
  t.update(2000, 3000);
  t.update(4000, 3000);
  TEST_ASSERT_TRUE(t.level() > start);
  const uint8_t noisy = t.level();
  for (uint32_t ms = 6000; ms <= 12000; ms += 2000) {
    t.update(ms, 0);  // quiet, but not for 10 s yet
  }
  TEST_ASSERT_EQUAL(noisy, t.level());
  for (uint32_t ms = 14000; ms <= 600000; ms += 2000) {
    t.update(ms, 0);
  }
  TEST_ASSERT_EQUAL(t.min(), t.level());
  for (uint32_t ms = 602000; ms <= 900000; ms += 2000) {
    t.update(ms, 5000);
  }
  TEST_ASSERT_EQUAL(t.max(), t.level());
}

void test_sensitivity_moves_the_limits() {
  ogoh::AutoThreshold low(0);
  ogoh::AutoThreshold high(2);
  TEST_ASSERT_TRUE(low.min() > high.min());
  TEST_ASSERT_TRUE(low.level() > high.level());
  high.setSensitivity(7);  // out of range → medium
  TEST_ASSERT_EQUAL(ogoh::AutoThreshold(1).min(), high.min());
}

}  // namespace

extern "C" void setUp() {}
extern "C" void tearDown() {}

int main() {
  UNITY_BEGIN();
  RUN_TEST(test_event_layout);
  RUN_TEST(test_status_layout_and_version_encoding);
  RUN_TEST(test_config_round_trip_and_validation);
  RUN_TEST(test_raw_packet_clamps_and_fits_mtu);
  RUN_TEST(test_threshold_rises_on_noise_and_falls_when_quiet);
  RUN_TEST(test_sensitivity_moves_the_limits);
  return UNITY_END();
}
