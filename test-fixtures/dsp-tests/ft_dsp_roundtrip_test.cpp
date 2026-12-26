#include <cmath>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <iostream>
#include <random>
#include <string>
#include <vector>

extern "C" {
#include "ft8/constants.h"
#include "ft8/decode.h"
#include "ft8/encode.h"
#include "ft8/message.h"
#include "common/monitor.h"
}

namespace {

constexpr int kSampleRate = 12000;
constexpr double kTwoPi = 6.283185307179586476925286766559;

void addGfskSignal(
    std::vector<float>& buffer,
    const std::string& text,
    ftx_protocol_t proto,
    float baseFreqHz,
    float startSec,
    float amplitude
) {
    ftx_message_t msg;
    ftx_message_init(&msg);
    if (ftx_message_encode(&msg, nullptr, text.c_str()) != FTX_MESSAGE_RC_OK) {
        std::fprintf(stderr, "Failed to encode message: %s\n", text.c_str());
        std::exit(1);
    }

    uint8_t tones[FT8_NN];
    int numTones = (proto == FTX_PROTOCOL_FT4) ? FT4_NN : FT8_NN;
    double symbolPeriod = (proto == FTX_PROTOCOL_FT4) ? FT4_SYMBOL_PERIOD : FT8_SYMBOL_PERIOD;
    if (proto == FTX_PROTOCOL_FT4) {
        ft4_encode(msg.payload, tones);
    } else {
        ft8_encode(msg.payload, tones);
    }

    const int nSps = static_cast<int>(std::lround(symbolPeriod * kSampleRate));
    const double toneSpacing = 1.0 / symbolPeriod;
    const int startSample = static_cast<int>(std::lround(startSec * kSampleRate));

    double phase = 0.0;
    for (int sym = 0; sym < numTones; ++sym) {
        const double freq = baseFreqHz + static_cast<double>(tones[sym]) * toneSpacing;
        const double dphi = kTwoPi * freq / static_cast<double>(kSampleRate);
        for (int i = 0; i < nSps; ++i) {
            const int idx = startSample + sym * nSps + i;
            if (idx >= 0 && idx < static_cast<int>(buffer.size())) {
                buffer[idx] += amplitude * static_cast<float>(std::sin(phase));
            }
            phase += dphi;
            if (phase >= kTwoPi) phase -= kTwoPi;
        }
    }
}

std::vector<std::string> runDecode(const std::vector<float>& pcm, ftx_protocol_t proto) {
    monitor_config_t cfg{};
    cfg.f_min = 200.0f;
    cfg.f_max = 3000.0f;
    cfg.sample_rate = kSampleRate;
    cfg.time_osr = 2;
    cfg.freq_osr = 2;
    cfg.protocol = proto;

    monitor_t mon{};
    monitor_init(&mon, &cfg);

    const int blockSize = mon.block_size;
    for (size_t pos = 0; pos + static_cast<size_t>(blockSize) <= pcm.size(); pos += static_cast<size_t>(blockSize)) {
        monitor_process(&mon, pcm.data() + pos);
    }

    ftx_candidate_t candidates[120];
    int numCandidates = ftx_find_candidates(&mon.wf, 120, candidates, 10);

    std::vector<std::string> decoded;
    for (int i = 0; i < numCandidates; ++i) {
        ftx_message_t msg;
        ftx_decode_status_t st{};
        if (!ftx_decode_candidate(&mon.wf, &candidates[i], 25, &msg, &st)) continue;

        char textBuf[64]{};
        ftx_message_offsets_t offsets{};
        if (ftx_message_decode(&msg, nullptr, textBuf, &offsets) == FTX_MESSAGE_RC_OK) {
            std::string s(textBuf);
            bool dup = false;
            for (const auto& existing : decoded) {
                if (existing == s) { dup = true; break; }
            }
            if (!dup) decoded.push_back(s);
        }
    }

    monitor_free(&mon);
    return decoded;
}

bool containsMsg(const std::vector<std::string>& list, const std::string& expected) {
    for (const auto& s : list) {
        if (s == expected) return true;
    }
    return false;
}

} // namespace

int main() {
    std::mt19937 rng(42);
    std::normal_distribution<float> awgn(0.0f, 0.08f);

    // Test 1: Multi-signal FT8 (15 s) with AWGN
    {
        std::vector<float> buf(kSampleRate * 15, 0.0f);
        for (float& s : buf) s = awgn(rng);
        addGfskSignal(buf, "CQ EA2OY IN92", FTX_PROTOCOL_FT8, 1000.0f, 0.50f, 0.40f);
        addGfskSignal(buf, "EA2OY K1ABC -12", FTX_PROTOCOL_FT8, 1650.0f, 0.60f, 0.35f);
        addGfskSignal(buf, "CQ POTA F5XYZ JN03", FTX_PROTOCOL_FT8, 2200.0f, 0.45f, 0.38f);

        auto res = runDecode(buf, FTX_PROTOCOL_FT8);
        std::printf("FT8 decoded %zu signals:\n", res.size());
        for (const auto& m : res) std::printf("  - %s\n", m.c_str());

        if (!containsMsg(res, "CQ EA2OY IN92") || !containsMsg(res, "EA2OY K1ABC -12")) {
            std::fprintf(stderr, "FAIL: Expected FT8 messages not recovered!\n");
            return 2;
        }
    }

    // Test 2: Multi-signal FT4 (7.5 s) with AWGN
    {
        std::vector<float> buf(kSampleRate * 8, 0.0f);
        for (float& s : buf) s = awgn(rng);
        addGfskSignal(buf, "CQ EA2OY IN92", FTX_PROTOCOL_FT4, 1200.0f, 0.50f, 0.45f);
        addGfskSignal(buf, "EA2OY DL1ABC R-05", FTX_PROTOCOL_FT4, 1900.0f, 0.55f, 0.40f);

        auto res = runDecode(buf, FTX_PROTOCOL_FT4);
        std::printf("FT4 decoded %zu signals:\n", res.size());
        for (const auto& m : res) std::printf("  - %s\n", m.c_str());

        if (!containsMsg(res, "CQ EA2OY IN92") || !containsMsg(res, "EA2OY DL1ABC R-05")) {
            std::fprintf(stderr, "FAIL: Expected FT4 messages not recovered!\n");
            return 3;
        }
    }

    std::printf("PASS: FT8 & FT4 multi-signal AWGN DSP round-trip verified!\n");
    return 0;
}
