#include <jni.h>
#include <android/log.h>

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <mutex>
#include <sstream>
#include <string>
#include <unordered_set>
#include <vector>

extern "C" {
#include "ft8/constants.h"
#include "ft8/decode.h"
#include "ft8/encode.h"
#include "ft8/message.h"
#include "common/monitor.h"
}

#define LOG_TAG "OmniModemFT"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

namespace {

constexpr float kFt8SymbolBt = 2.0f;
constexpr float kFt4SymbolBt = 1.0f;
constexpr float kGfskConstK = 5.336446f;
constexpr float kTwoPi = 6.28318530717958647692f;
constexpr int kHashTableSize = 512;

struct HashEntry {
    char callsign[12];
    uint32_t hash;
};

static std::mutex gHashMutex;
static HashEntry gHashTable[kHashTableSize];

static void hashTableSave(const char* callsign, uint32_t hash) {
    std::lock_guard<std::mutex> lock(gHashMutex);
    uint16_t hash10 = (hash >> 12) & 0x3FFu;
    int idx = (hash10 * 23) % kHashTableSize;
    for (int tries = 0; tries < kHashTableSize; ++tries) {
        if (gHashTable[idx].callsign[0] == '\0' ||
            (((gHashTable[idx].hash & 0x3FFFFFu) == hash) && std::strcmp(gHashTable[idx].callsign, callsign) == 0)) {
            std::strncpy(gHashTable[idx].callsign, callsign, 11);
            gHashTable[idx].callsign[11] = '\0';
            gHashTable[idx].hash = hash & 0x3FFFFFu;
            return;
        }
        idx = (idx + 1) % kHashTableSize;
    }
}

static bool hashTableLookup(ftx_callsign_hash_type_t hashType, uint32_t hash, char* outCall) {
    std::lock_guard<std::mutex> lock(gHashMutex);
    uint8_t shift = (hashType == FTX_CALLSIGN_HASH_10_BITS) ? 12 : (hashType == FTX_CALLSIGN_HASH_12_BITS ? 10 : 0);
    uint16_t hash10 = (hash >> (12 - shift)) & 0x3FFu;
    int idx = (hash10 * 23) % kHashTableSize;
    for (int tries = 0; tries < kHashTableSize; ++tries) {
        if (gHashTable[idx].callsign[0] == '\0') break;
        if (((gHashTable[idx].hash & 0x3FFFFFu) >> shift) == hash) {
            std::strcpy(outCall, gHashTable[idx].callsign);
            return true;
        }
        idx = (idx + 1) % kHashTableSize;
    }
    outCall[0] = '\0';
    return false;
}

static ftx_callsign_hash_interface_t gHashInterface = {
    .lookup_hash = hashTableLookup,
    .save_hash = hashTableSave
};

void computeGfskPulse(int nSpsym, float symbolBt, std::vector<float>& pulse) {
    pulse.resize(static_cast<size_t>(3 * nSpsym));
    for (int i = 0; i < 3 * nSpsym; ++i) {
        float t = static_cast<float>(i) / static_cast<float>(nSpsym) - 1.5f;
        float arg1 = kGfskConstK * symbolBt * (t + 0.5f);
        float arg2 = kGfskConstK * symbolBt * (t - 0.5f);
        pulse[i] = (std::erff(arg1) - std::erff(arg2)) * 0.5f;
    }
}

std::vector<float> synthesizeGfsk(
    const uint8_t* symbols,
    int nSym,
    float f0Hz,
    float symbolBt,
    float symbolPeriodSec,
    int sampleRateHz
) {
    const int nSpsym = static_cast<int>(0.5f + sampleRateHz * symbolPeriodSec);
    const int nWave = nSym * nSpsym;
    const float dphiPeak = kTwoPi / static_cast<float>(nSpsym);

    std::vector<float> dphi(static_cast<size_t>(nWave + 2 * nSpsym), kTwoPi * f0Hz / static_cast<float>(sampleRateHz));
    std::vector<float> pulse;
    computeGfskPulse(nSpsym, symbolBt, pulse);

    for (int i = 0; i < nSym; ++i) {
        const int ib = i * nSpsym;
        for (int j = 0; j < 3 * nSpsym; ++j) {
            dphi[static_cast<size_t>(j + ib)] += dphiPeak * static_cast<float>(symbols[i]) * pulse[static_cast<size_t>(j)];
        }
    }
    for (int j = 0; j < 2 * nSpsym; ++j) {
        dphi[static_cast<size_t>(j)] += dphiPeak * pulse[static_cast<size_t>(j + nSpsym)] * static_cast<float>(symbols[0]);
        dphi[static_cast<size_t>(j + nSym * nSpsym)] += dphiPeak * pulse[static_cast<size_t>(j)] * static_cast<float>(symbols[nSym - 1]);
    }

    std::vector<float> signal(static_cast<size_t>(nWave), 0.0f);
    float phi = 0.0f;
    for (int k = 0; k < nWave; ++k) {
        signal[static_cast<size_t>(k)] = std::sinf(phi);
        phi = std::fmodf(phi + dphi[static_cast<size_t>(k + nSpsym)], kTwoPi);
    }

    const int nRamp = std::max(1, nSpsym / 8);
    for (int i = 0; i < nRamp && i < nWave; ++i) {
        float env = (1.0f - std::cosf(kTwoPi * static_cast<float>(i) / static_cast<float>(2 * nRamp))) * 0.5f;
        signal[static_cast<size_t>(i)] *= env;
        signal[static_cast<size_t>(nWave - 1 - i)] *= env;
    }
    return signal;
}

/**
 * Coherent time-domain subtraction of a decoded FT8/FT4 signal (improves crowded-band sensitivity in Deep mode).
 */
void subtractSignalFromAudio(
    std::vector<float>& audio,
    const std::vector<float>& refI,
    int startSample
) {
    const int nAudio = static_cast<int>(audio.size());
    const int nRef = static_cast<int>(refI.size());
    if (nRef <= 0) return;

    // Build quadrature (90-degree shifted) version via local difference approximation for phase-invariant projection
    double dotI = 0.0;
    double dotQ = 0.0;
    double normI = 0.0;
    double normQ = 0.0;

    const int begin = std::max(0, -startSample);
    const int end = std::min(nRef - 1, nAudio - startSample - 1);
    if (end - begin < 64) return;

    for (int k = begin; k < end; ++k) {
        const float a = audio[static_cast<size_t>(startSample + k)];
        const float si = refI[static_cast<size_t>(k)];
        const float sq = refI[static_cast<size_t>(k + 1)] - si;
        dotI += static_cast<double>(a) * static_cast<double>(si);
        dotQ += static_cast<double>(a) * static_cast<double>(sq);
        normI += static_cast<double>(si) * static_cast<double>(si);
        normQ += static_cast<double>(sq) * static_cast<double>(sq);
    }

    const float gainI = (normI > 1e-6) ? static_cast<float>(dotI / normI) : 0.0f;
    const float gainQ = (normQ > 1e-6) ? static_cast<float>(dotQ / normQ) : 0.0f;
    for (int k = begin; k < end; ++k) {
        const float si = refI[static_cast<size_t>(k)];
        const float sq = refI[static_cast<size_t>(k + 1)] - si;
        audio[static_cast<size_t>(startSample + k)] -= (gainI * si + gainQ * sq);
    }
}

struct DecodedHit {
    float freqHz;
    float dtSec;
    int snrDb;
    std::string text;
    ftx_message_t msg;
};

void runDecodePass(
    const std::vector<float>& audio12k,
    bool isFt4,
    int maxCandidates,
    int ldpcIterations,
    std::unordered_set<std::string>& seenTexts,
    std::vector<DecodedHit>& hitsOut
) {
    monitor_config_t cfg{};
    cfg.f_min = 100.0f;
    cfg.f_max = 3100.0f;
    cfg.sample_rate = 12000;
    cfg.time_osr = 2;
    cfg.freq_osr = 2;
    cfg.protocol = isFt4 ? FTX_PROTOCOL_FT4 : FTX_PROTOCOL_FT8;

    monitor_t mon{};
    monitor_init(&mon, &cfg);

    const int frameSize = mon.block_size;
    const int stepSize = mon.subblock_size;
    const int numSamples = static_cast<int>(audio12k.size());

    for (int pos = 0; pos + frameSize <= numSamples; pos += stepSize) {
        monitor_process(&mon, audio12k.data() + pos);
    }

    std::vector<ftx_candidate_t> candidates(static_cast<size_t>(maxCandidates));
    const int found = ftx_find_candidates(&mon.wf, maxCandidates, candidates.data(), 10);

    for (int i = 0; i < found; ++i) {
        ftx_message_t msg{};
        ftx_decode_status_t status{};
        if (!ftx_decode_candidate(&mon.wf, &candidates[static_cast<size_t>(i)], ldpcIterations, &msg, &status)) {
            continue;
        }
        char textBuf[64] = {0};
        ftx_message_offsets_t offsets{};
        if (ftx_message_decode(&msg, &gHashInterface, textBuf, &offsets) != FTX_MESSAGE_RC_OK) {
            continue;
        }
        std::string decodedStr(textBuf);
        if (decodedStr.empty() || seenTexts.count(decodedStr) > 0) {
            continue;
        }
        seenTexts.insert(decodedStr);

        const auto& cand = candidates[static_cast<size_t>(i)];
        const float freqHz = (mon.min_bin + cand.freq_offset + static_cast<float>(cand.freq_sub) / mon.wf.freq_osr) / mon.symbol_period;
        const float dtSec = (cand.time_offset + static_cast<float>(cand.time_sub) / mon.wf.time_osr) * mon.symbol_period - 0.5f;
        const int snrDb = std::clamp(static_cast<int>(cand.score * 0.5f - 24.0f), -24, 24);

        hitsOut.push_back(DecodedHit{freqHz, dtSec, snrDb, decodedStr, msg});
    }

    monitor_free(&mon);
}

} // namespace

extern "C" {

JNIEXPORT jfloatArray JNICALL
Java_org_ea2oy_omnishack_modes_ft_NativeFtModemBridge_nativeEncodeMessage(
    JNIEnv* env, jobject, jstring jText, jboolean jIsFt4, jfloat jBaseFreqHz, jint jSampleRateHz
) {
    if (!jText) return nullptr;
    const char* rawText = env->GetStringUTFChars(jText, nullptr);
    ftx_message_t msg{};
    const ftx_message_rc_t rc = ftx_message_encode(&msg, &gHashInterface, rawText);
    env->ReleaseStringUTFChars(jText, rawText);
    if (rc != FTX_MESSAGE_RC_OK) {
        return nullptr;
    }

    const bool isFt4 = (jIsFt4 == JNI_TRUE);
    const int numTones = isFt4 ? FT4_NN : FT8_NN;
    const float symbolPeriod = isFt4 ? FT4_SYMBOL_PERIOD : FT8_SYMBOL_PERIOD;
    const float symbolBt = isFt4 ? kFt4SymbolBt : kFt8SymbolBt;

    uint8_t tones[FT4_NN] = {0};
    if (isFt4) {
        ft4_encode(msg.payload, tones);
    } else {
        ft8_encode(msg.payload, tones);
    }

    const std::vector<float> wave = synthesizeGfsk(tones, numTones, jBaseFreqHz, symbolBt, symbolPeriod, jSampleRateHz);
    jfloatArray out = env->NewFloatArray(static_cast<jsize>(wave.size()));
    env->SetFloatArrayRegion(out, 0, static_cast<jsize>(wave.size()), wave.data());
    return out;
}

JNIEXPORT jobjectArray JNICALL
Java_org_ea2oy_omnishack_modes_ft_NativeFtModemBridge_nativeDecodeBuffer12k(
    JNIEnv* env, jobject, jfloatArray jAudio12k, jboolean jIsFt4, jboolean jDeepMode
) {
    if (!jAudio12k) return nullptr;
    const jsize len = env->GetArrayLength(jAudio12k);
    if (len < 12000 * 4) return nullptr;

    std::vector<float> audio(static_cast<size_t>(len));
    env->GetFloatArrayRegion(jAudio12k, 0, len, audio.data());

    const bool isFt4 = (jIsFt4 == JNI_TRUE);
    const bool deep = (jDeepMode == JNI_TRUE);

    std::unordered_set<std::string> seen;
    std::vector<DecodedHit> hits;

    // Pass 1
    runDecodePass(audio, isFt4, deep ? 180 : 100, deep ? 35 : 20, seen, hits);

    // Pass 2 (Deep mode): coherent subtraction of Pass 1 hits to pull weaker overlapping signals
    if (deep && !hits.empty()) {
        const int numTones = isFt4 ? FT4_NN : FT8_NN;
        const float symbolPeriod = isFt4 ? FT4_SYMBOL_PERIOD : FT8_SYMBOL_PERIOD;
        const float symbolBt = isFt4 ? kFt4SymbolBt : kFt8SymbolBt;
        const size_t pass1Count = hits.size();

        for (size_t i = 0; i < pass1Count; ++i) {
            uint8_t tones[FT4_NN] = {0};
            if (isFt4) ft4_encode(hits[i].msg.payload, tones);
            else ft8_encode(hits[i].msg.payload, tones);
            auto refWave = synthesizeGfsk(tones, numTones, hits[i].freqHz, symbolBt, symbolPeriod, 12000);
            const int startSample = static_cast<int>((hits[i].dtSec + 0.5f) * 12000.0f);
            subtractSignalFromAudio(audio, refWave, startSample);
        }

        runDecodePass(audio, isFt4, 160, 40, seen, hits);
    }

    jclass stringClass = env->FindClass("java/lang/String");
    jobjectArray result = env->NewObjectArray(static_cast<jsize>(hits.size()), stringClass, nullptr);
    for (size_t i = 0; i < hits.size(); ++i) {
        std::ostringstream oss;
        oss << hits[i].freqHz << "|" << hits[i].dtSec << "|" << hits[i].snrDb << "|" << hits[i].text;
        jstring s = env->NewStringUTF(oss.str().c_str());
        env->SetObjectArrayElement(result, static_cast<jsize>(i), s);
        env->DeleteLocalRef(s);
    }
    return result;
}

} // extern "C"
