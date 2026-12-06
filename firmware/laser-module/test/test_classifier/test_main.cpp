// Host bench test of the classifier and detector (docs/08-laser-module.md §3.3, §5.1).
#include <unity.h>

#include "../sim/pulses.h"
#include "classifier.h"

using ogoh::Verdict;

namespace {

ogoh::Result classifyTrain(const sim::Pulses& p, uint16_t wide = 0) { return ogoh::classify(p.data(), p.size(), wide); }

void test_laser_guns_across_the_prf_range() {
  for (double prf : {130.0, 333.0, 1000.0, 2500.0, 4000.0}) {
    const ogoh::Result r = classifyTrain(sim::train(prf, 1000, 200000, 0.02));
    TEST_ASSERT_EQUAL_MESSAGE(static_cast<int>(Verdict::kLaser), static_cast<int>(r.verdict), "laser train");
    TEST_ASSERT_INT_WITHIN(static_cast<int>(prf * 0.03), static_cast<int>(prf), r.prfHz);
    TEST_ASSERT_EQUAL_STRING("unknown-generic", r.signature);
  }
}

void test_lamp_flicker_is_not_laser() {
  for (double prf : {100.0, 120.0, 200.0, 240.0, 360.0}) {
    TEST_ASSERT_EQUAL(static_cast<int>(Verdict::kNone),
                      static_cast<int>(classifyTrain(sim::train(prf, 0, 400000, 0.001)).verdict));
  }
}

void test_ir_remote_is_not_laser() {
  TEST_ASSERT_EQUAL(static_cast<int>(Verdict::kNone), static_cast<int>(classifyTrain(sim::remote(0, 300000)).verdict));
}

void test_random_pulses_are_not_laser() {
  for (uint32_t seed = 1; seed <= 50; ++seed) {
    TEST_ASSERT_EQUAL(static_cast<int>(Verdict::kNone),
                      static_cast<int>(classifyTrain(sim::random(2000, 0, 400000, seed)).verdict));
  }
}

void test_short_or_sparse_packets_are_ignored() {
  // 20 pulses at 1 kHz = 19 ms < 30 ms
  TEST_ASSERT_EQUAL(static_cast<int>(Verdict::kNone), static_cast<int>(classifyTrain(sim::train(1000, 0, 19500, 0)).verdict));
  // 5 pulses at 130 Hz: long enough but fewer than 8
  TEST_ASSERT_EQUAL(static_cast<int>(Verdict::kNone), static_cast<int>(classifyTrain(sim::train(130, 0, 38000, 0)).verdict));
}

void test_unstable_rate_is_rejected() {
  TEST_ASSERT_EQUAL(static_cast<int>(Verdict::kNone),
                    static_cast<int>(classifyTrain(sim::train(1000, 0, 200000, 0.30)).verdict));
}

void test_wide_pulses_are_rejected() {
  const sim::Pulses p = sim::train(1000, 0, 200000, 0.01);
  TEST_ASSERT_EQUAL(static_cast<int>(Verdict::kNone),
                    static_cast<int>(classifyTrain(p, static_cast<uint16_t>(p.size())).verdict));
}

void test_latest_packet_only() {
  sim::Pulses p = sim::random(3000, 0, 100000, 3);
  const sim::Pulses laser = sim::train(1000, 200000, 100000, 0.01);
  p.insert(p.end(), laser.begin(), laser.end());
  const ogoh::Result r = classifyTrain(p);
  TEST_ASSERT_EQUAL(static_cast<int>(Verdict::kLaser), static_cast<int>(r.verdict));
  TEST_ASSERT_EQUAL(laser.size(), r.packet.pulses);
}

void test_timestamp_wraparound() {
  const sim::Pulses p = sim::train(1000, 0xFFFFFFFFu - 100000u, 200000, 0.01);
  TEST_ASSERT_EQUAL(static_cast<int>(Verdict::kLaser), static_cast<int>(classifyTrain(p).verdict));
}

void test_detector_events_every_250ms_while_shooting() {
  const sim::Run r = sim::run(sim::train(1000, 0, 2000000, 0.01), 0, 3000000);
  TEST_ASSERT_INT_WITHIN(1, 8, r.laser);
  TEST_ASSERT_EQUAL(0, r.noise);
  TEST_ASSERT_INT_WITHIN(30, 1000, r.lastPrf);
}

void test_first_event_within_200ms() {
  // Gun starts at 100 ms; loop ticks every 50 ms; 30 ms packet minimum.
  const sim::Pulses p = sim::train(1000, 100000, 1000000, 0.01);
  ogoh::Detector detector;
  uint32_t firstUs = 0;
  std::vector<uint32_t> window;
  for (uint32_t now = 0; now <= 1000000 && firstUs == 0; now += 50000) {
    window.clear();
    for (uint32_t t : p) {
      if (t <= now && now - t <= 500000) {
        window.push_back(t);
      }
    }
    if (detector.analyze(window.data(), window.size(), 0, now, false).event) {
      firstUs = now;
    }
  }
  TEST_ASSERT_TRUE(firstUs > 0);
  TEST_ASSERT_LESS_OR_EQUAL(200000u, firstUs - 100000u);
}

void test_continuous_lidar_becomes_one_noise_event() {
  const sim::Run r = sim::run(sim::train(1500, 0, 40000000, 0.01), 0, 40000000);
  TEST_ASSERT_EQUAL(1, r.noise);
  TEST_ASSERT_INT_WITHIN(4, 80, r.laser);  // first 20 s only
}

void test_one_hour_of_noise_gives_no_laser() {
  // §5.2 in software: flicker, remotes and random pulses for an hour of 50 ms ticks.
  sim::Pulses p;
  for (uint32_t minute = 0; minute < 60; ++minute) {
    const uint32_t start = minute * 60000000u;
    const sim::Pulses chunks[] = {sim::train(100, start, 20000000, 0.002, minute + 1),
                                  sim::remote(start + 21000000, 3000000),
                                  sim::random(1500, start + 25000000, 30000000, minute + 100)};
    for (const auto& c : chunks) {
      p.insert(p.end(), c.begin(), c.end());
    }
  }
  const sim::Run r = sim::run(p, 0, 3600000000u);
  TEST_ASSERT_EQUAL(0, r.laser);
}

void test_learning_mode_streams_each_packet_once() {
  sim::Pulses p = sim::train(1000, 0, 100000, 0.01);
  const sim::Pulses second = sim::train(600, 400000, 100000, 0.01);
  p.insert(p.end(), second.begin(), second.end());
  TEST_ASSERT_EQUAL(2, sim::run(p, 0, 1500000, true).raw);
  TEST_ASSERT_EQUAL(0, sim::run(p, 0, 1500000, false).raw);
}

}  // namespace

extern "C" void setUp() {}
extern "C" void tearDown() {}

int main() {
  UNITY_BEGIN();
  RUN_TEST(test_laser_guns_across_the_prf_range);
  RUN_TEST(test_lamp_flicker_is_not_laser);
  RUN_TEST(test_ir_remote_is_not_laser);
  RUN_TEST(test_random_pulses_are_not_laser);
  RUN_TEST(test_short_or_sparse_packets_are_ignored);
  RUN_TEST(test_unstable_rate_is_rejected);
  RUN_TEST(test_wide_pulses_are_rejected);
  RUN_TEST(test_latest_packet_only);
  RUN_TEST(test_timestamp_wraparound);
  RUN_TEST(test_detector_events_every_250ms_while_shooting);
  RUN_TEST(test_first_event_within_200ms);
  RUN_TEST(test_continuous_lidar_becomes_one_noise_event);
  RUN_TEST(test_one_hour_of_noise_gives_no_laser);
  RUN_TEST(test_learning_mode_streams_each_packet_once);
  return UNITY_END();
}
