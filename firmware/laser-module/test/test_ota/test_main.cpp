// OTA protocol (docs/08-laser-module.md §4.6) against a fake flash.
#include <unity.h>

#include <cstring>
#include <vector>

#include "ota_session.h"
#include "protocol.h"
#include "sha256.h"

namespace {

struct FakeFlash : ogoh::FlashSink {
  std::vector<uint8_t> data;
  bool began = false;
  bool finished = false;
  bool aborted = false;
  bool failWrite = false;
  bool begin(uint32_t) override { began = true; data.clear(); return true; }
  bool write(const uint8_t* d, size_t n) override {
    if (failWrite) return false;
    data.insert(data.end(), d, d + n);
    return true;
  }
  bool finish() override { finished = true; return true; }
  void abort() override { aborted = true; }
};

std::vector<uint8_t> image(size_t size) {
  std::vector<uint8_t> out(size);
  for (size_t i = 0; i < size; ++i) out[i] = static_cast<uint8_t>(i * 31 + 7);
  out[0] = 0xE9;
  return out;
}

std::vector<uint8_t> beginCommand(const std::vector<uint8_t>& img, bool corruptHash = false) {
  std::vector<uint8_t> cmd(37);
  cmd[0] = 1;
  ogoh::putU32(cmd.data() + 1, static_cast<uint32_t>(img.size()));
  ogoh::Sha256 sha;
  sha.update(img.data(), img.size());
  sha.finish(cmd.data() + 5);
  if (corruptHash) cmd[5] ^= 1;
  return cmd;
}

// Sends the image in 240-byte chunks; returns the number of PROGRESS acks.
int send(ogoh::OtaSession& ota, const std::vector<uint8_t>& img, int skipSeq = -1) {
  uint8_t out[6];
  int acks = 0;
  uint16_t seq = 0;
  for (size_t off = 0; off < img.size(); off += 240, ++seq) {
    const size_t n = std::min<size_t>(240, img.size() - off);
    std::vector<uint8_t> chunk(2 + n);
    ogoh::putU16(chunk.data(), seq == skipSeq ? static_cast<uint16_t>(seq + 1) : seq);
    std::memcpy(chunk.data() + 2, img.data() + off, n);
    if (ota.onData(chunk.data(), chunk.size(), out) > 0) {
      ++acks;
      if (out[1] != 0) return -out[1];
    }
  }
  return acks;
}

void test_sha256_vectors() {
  const char* abc = "abc";
  uint8_t d[32];
  ogoh::Sha256 sha;
  sha.update(reinterpret_cast<const uint8_t*>(abc), 3);
  sha.finish(d);
  const uint8_t expected[] = {0xba, 0x78, 0x16, 0xbf, 0x8f, 0x01, 0xcf, 0xea, 0x41, 0x41, 0x40, 0xde, 0x5d, 0xae, 0x22, 0x23,
                              0xb0, 0x03, 0x61, 0xa3, 0x96, 0x17, 0x7a, 0x9c, 0xb4, 0x10, 0xff, 0x61, 0xf2, 0x00, 0x15, 0xad};
  TEST_ASSERT_EQUAL_UINT8_ARRAY(expected, d, 32);
  std::vector<uint8_t> million(1000000, 'a');
  ogoh::Sha256 big;
  big.update(million.data(), 333333);
  big.update(million.data() + 333333, million.size() - 333333);
  big.finish(d);
  const uint8_t expectedA[] = {0xcd, 0xc7, 0x6e, 0x5c, 0x99, 0x14, 0xfb, 0x92, 0x81, 0xa1, 0xc7, 0xe2, 0x84, 0xd7, 0x3e, 0x67,
                               0xf1, 0x80, 0x9a, 0x48, 0xa4, 0x97, 0x20, 0x0e, 0x04, 0x6d, 0x39, 0xcc, 0xc7, 0x11, 0x2c, 0xd0};
  TEST_ASSERT_EQUAL_UINT8_ARRAY(expectedA, d, 32);
}

void test_full_update() {
  FakeFlash flash;
  ogoh::OtaSession ota(flash, 1 << 20);
  const auto img = image(10000);
  const auto begin = beginCommand(img);
  uint8_t out[6];
  TEST_ASSERT_EQUAL(6, ota.onControl(begin.data(), begin.size(), out));
  TEST_ASSERT_EQUAL(0, out[1]);
  TEST_ASSERT_EQUAL(3, send(ota, img));  // 42 chunks: acks after 16, 32 and the last
  const uint8_t end = 2;
  ota.onControl(&end, 1, out);
  TEST_ASSERT_EQUAL(0, out[1]);
  TEST_ASSERT_EQUAL_UINT32(10000, ogoh::getU32(out + 2));
  TEST_ASSERT_TRUE(flash.finished);
  TEST_ASSERT_TRUE(ota.rebootPending());
  TEST_ASSERT_TRUE(flash.data == img);
}

void test_wrong_hash_is_refused() {
  FakeFlash flash;
  ogoh::OtaSession ota(flash, 1 << 20);
  const auto img = image(5000);
  const auto begin = beginCommand(img, true);
  uint8_t out[6];
  ota.onControl(begin.data(), begin.size(), out);
  send(ota, img);
  const uint8_t end = 2;
  ota.onControl(&end, 1, out);
  TEST_ASSERT_EQUAL(4, out[1]);
  TEST_ASSERT_FALSE(flash.finished);
  TEST_ASSERT_TRUE(flash.aborted);
  TEST_ASSERT_FALSE(ota.active());
}

void test_lost_chunk_and_bad_image_and_size() {
  uint8_t out[6];
  {
    FakeFlash flash;
    ogoh::OtaSession ota(flash, 1 << 20);
    const auto img = image(5000);
    const auto begin = beginCommand(img);
    ota.onControl(begin.data(), begin.size(), out);
    TEST_ASSERT_EQUAL(-5, send(ota, img, 3));
    TEST_ASSERT_TRUE(flash.aborted);
  }
  {
    FakeFlash flash;
    ogoh::OtaSession ota(flash, 1 << 20);
    auto img = image(1000);
    img[0] = 0x00;
    const auto begin = beginCommand(img);
    ota.onControl(begin.data(), begin.size(), out);
    TEST_ASSERT_EQUAL(-7, send(ota, img));
  }
  {
    FakeFlash flash;
    ogoh::OtaSession ota(flash, 4096);
    const auto img = image(5000);
    const auto begin = beginCommand(img);
    ota.onControl(begin.data(), begin.size(), out);
    TEST_ASSERT_EQUAL(2, out[1]);
    TEST_ASSERT_FALSE(flash.began);
  }
}

void test_data_without_begin_and_abort() {
  FakeFlash flash;
  ogoh::OtaSession ota(flash, 1 << 20);
  uint8_t out[6];
  const uint8_t chunk[] = {0, 0, 0xE9, 1};
  TEST_ASSERT_EQUAL(6, ota.onData(chunk, sizeof(chunk), out));
  TEST_ASSERT_EQUAL(6, out[1]);
  const auto img = image(1000);
  const auto begin = beginCommand(img);
  ota.onControl(begin.data(), begin.size(), out);
  ota.onControl(begin.data(), begin.size(), out);
  TEST_ASSERT_EQUAL(1, out[1]);  // busy
  const uint8_t abort = 3;
  ota.onControl(&abort, 1, out);
  TEST_ASSERT_TRUE(flash.aborted);
  TEST_ASSERT_FALSE(ota.active());
}

}  // namespace

extern "C" void setUp() {}
extern "C" void tearDown() {}

int main() {
  UNITY_BEGIN();
  RUN_TEST(test_sha256_vectors);
  RUN_TEST(test_full_update);
  RUN_TEST(test_wrong_hash_is_refused);
  RUN_TEST(test_lost_chunk_and_bad_image_and_size);
  RUN_TEST(test_data_without_begin_and_abort);
  return UNITY_END();
}
