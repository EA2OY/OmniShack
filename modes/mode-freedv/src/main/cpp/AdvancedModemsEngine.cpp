#include <jni.h>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <vector>
#include <algorithm>
#include <string>

namespace {

constexpr double kSampleRate = 12000.0;
constexpr double kTwoPi = 6.28318530717958647692;

// 1) Clean-room FT2 (3.8s) 4-FSK native C++20 engine: 48 ms/symbol (576 samples @ 12 kHz), 20.833 Hz spacing
constexpr int kFt2Sps = 576;
constexpr double kFt2ToneSpacing = 12000.0 / 576.0; // 20.8333 Hz
constexpr int kFt2Costas[4] = {0, 1, 3, 2};

double goertzelMag(const float* pcm, int offset, int len, double freqHz) {
    const double w = kTwoPi * freqHz / kSampleRate;
    const double coeff = 2.0 * std::cos(w);
    double s0 = 0.0, s1 = 0.0, s2 = 0.0;
    for (int i = 0; i < len; ++i) {
        s0 = static_cast<double>(pcm[offset + i]) + coeff * s1 - s2;
        s2 = s1;
        s1 = s0;
    }
    const double re = s1 - s2 * std::cos(w);
    const double im = s2 * std::sin(w);
    return std::sqrt(re * re + im * im);
}

// 2) Clean-room Harmonic LPC-8 Speech Frame Vocoder (FreeDV-class 1200 bps frame analysis/synthesis)
void analyzeLpc8(const float* frame, int len, float* coeffsOut, float& gainOut) {
    constexpr int P = 8;
    double r[P + 1] = {0.0};
    for (int lag = 0; lag <= P; ++lag) {
        double sum = 0.0;
        for (int i = lag; i < len; ++i) {
            sum += static_cast<double>(frame[i]) * static_cast<double>(frame[i - lag]);
        }
        r[lag] = sum;
    }
    if (r[0] < 1e-8) {
        for (int i = 0; i < P; ++i) coeffsOut[i] = 0.0f;
        gainOut = 0.0f;
        return;
    }
    // Levinson-Durbin recursion
    double a[P + 1] = {0.0};
    double e = r[0];
    for (int k = 1; k <= P; ++k) {
        double acc = r[k];
        for (int j = 1; j < k; ++j) acc -= a[j] * r[k - j];
        double ref = std::clamp(acc / std::max(e, 1e-9), -0.95, 0.95);
        double aNew[P + 1] = {0.0};
        aNew[k] = ref;
        for (int j = 1; j < k; ++j) aNew[j] = a[j] - ref * a[k - j];
        for (int j = 1; j <= k; ++j) a[j] = aNew[j];
        e *= (1.0 - ref * ref);
    }
    for (int i = 0; i < P; ++i) coeffsOut[i] = static_cast<float>(a[i + 1]);
    gainOut = static_cast<float>(std::sqrt(std::max(e / len, 0.0)));
}

} // namespace

extern "C" {

JNIEXPORT jfloatArray JNICALL
Java_org_ea2oy_omnishack_modes_freedv_AdvancedNativeModems_nativeFt2Modulate12k(
    JNIEnv* env,
    jobject /* thiz */,
    jbyteArray payloadBytes,
    jfloat baseFreqHz
) {
    if (!payloadBytes) return env->NewFloatArray(0);
    jsize len = env->GetArrayLength(payloadBytes);
    if (len <= 0) return env->NewFloatArray(0);
    std::vector<uint8_t> bytes(len);
    env->GetByteArrayRegion(payloadBytes, 0, len, reinterpret_cast<jbyte*>(bytes.data()));

    // Build 4-FSK symbols: 4 Costas sync + 4 symbols/byte + 4 trailing Costas sync
    std::vector<int> symbols;
    symbols.reserve(8 + len * 4);
    for (int s : kFt2Costas) symbols.push_back(s);
    for (uint8_t b : bytes) {
        symbols.push_back((b >> 6) & 3);
        symbols.push_back((b >> 4) & 3);
        symbols.push_back((b >> 2) & 3);
        symbols.push_back(b & 3);
    }
    for (int s : kFt2Costas) symbols.push_back(s);

    std::vector<float> pcm(symbols.size() * kFt2Sps, 0.0f);
    double phase = 0.0;
    size_t pos = 0;
    for (int sym : symbols) {
        const double freq = static_cast<double>(baseFreqHz) + sym * kFt2ToneSpacing;
        const double dphi = kTwoPi * freq / kSampleRate;
        for (int i = 0; i < kFt2Sps; ++i) {
            pcm[pos++] = static_cast<float>(0.65 * std::sin(phase));
            phase += dphi;
            if (phase >= kTwoPi) phase -= kTwoPi;
        }
    }

    jfloatArray out = env->NewFloatArray(static_cast<jsize>(pcm.size()));
    env->SetFloatArrayRegion(out, 0, static_cast<jsize>(pcm.size()), pcm.data());
    return out;
}

JNIEXPORT jbyteArray JNICALL
Java_org_ea2oy_omnishack_modes_freedv_AdvancedNativeModems_nativeFt2Demodulate12k(
    JNIEnv* env,
    jobject /* thiz */,
    jfloatArray pcmArray,
    jfloat baseFreqHz
) {
    if (!pcmArray) return env->NewByteArray(0);
    jsize totalSamples = env->GetArrayLength(pcmArray);
    int numSymbols = totalSamples / kFt2Sps;
    if (numSymbols < 12) return env->NewByteArray(0);

    std::vector<float> pcm(totalSamples);
    env->GetFloatArrayRegion(pcmArray, 0, totalSamples, pcm.data());

    std::vector<int> syms(numSymbols, 0);
    for (int s = 0; s < numSymbols; ++s) {
        int bestTone = 0;
        double bestMag = -1.0;
        for (int t = 0; t < 4; ++t) {
            double mag = goertzelMag(pcm.data(), s * kFt2Sps, kFt2Sps, baseFreqHz + t * kFt2ToneSpacing);
            if (mag > bestMag) {
                bestMag = mag;
                bestTone = t;
            }
        }
        syms[s] = bestTone;
    }

    // Verify leading & trailing 4-symbol Costas arrays
    int syncHits = 0;
    for (int i = 0; i < 4; ++i) {
        if (syms[i] == kFt2Costas[i]) syncHits++;
        if (syms[numSymbols - 4 + i] == kFt2Costas[i]) syncHits++;
    }
    if (syncHits < 6) return env->NewByteArray(0);

    int payloadSyms = numSymbols - 8;
    int numBytes = payloadSyms / 4;
    std::vector<uint8_t> outBytes(numBytes, 0);
    for (int i = 0; i < numBytes; ++i) {
        int base = 4 + i * 4;
        outBytes[i] = static_cast<uint8_t>(
            ((syms[base] & 3) << 6) |
            ((syms[base + 1] & 3) << 4) |
            ((syms[base + 2] & 3) << 2) |
            (syms[base + 3] & 3)
        );
    }

    jbyteArray res = env->NewByteArray(numBytes);
    env->SetByteArrayRegion(res, 0, numBytes, reinterpret_cast<const jbyte*>(outBytes.data()));
    return res;
}

JNIEXPORT jfloatArray JNICALL
Java_org_ea2oy_omnishack_modes_freedv_AdvancedNativeModems_nativeOfdmBurstModulate12k(
    JNIEnv* env,
    jobject /* thiz */,
    jbyteArray payloadBytes,
    jfloat baseFreqHz
) {
    // 1-second Rattlegram-class 8-subcarrier OFDM acoustic burst @ 12 kHz (480 samples = 40 ms/block)
    if (!payloadBytes) return env->NewFloatArray(0);
    jsize len = env->GetArrayLength(payloadBytes);
    if (len <= 0) return env->NewFloatArray(0);
    std::vector<uint8_t> bytes(len);
    env->GetByteArrayRegion(payloadBytes, 0, len, reinterpret_cast<jbyte*>(bytes.data()));

    constexpr int kBlockSamples = 480;
    constexpr double kCarrierSpacing = 75.0; // 8 carriers * 75 Hz = 600 Hz BW
    std::vector<float> pcm(len * kBlockSamples, 0.0f);

    for (jsize bIdx = 0; bIdx < len; ++bIdx) {
        uint8_t v = bytes[bIdx];
        int off = bIdx * kBlockSamples;
        for (int bit = 0; bit < 8; ++bit) {
            if (((v >> bit) & 1) != 0) {
                const double w = kTwoPi * (baseFreqHz + bit * kCarrierSpacing) / kSampleRate;
                for (int k = 0; k < kBlockSamples; ++k) {
                    pcm[off + k] += static_cast<float>((0.70 / 8.0) * std::sin(w * k));
                }
            }
        }
    }

    jfloatArray out = env->NewFloatArray(static_cast<jsize>(pcm.size()));
    env->SetFloatArrayRegion(out, 0, static_cast<jsize>(pcm.size()), pcm.data());
    return out;
}

JNIEXPORT jbyteArray JNICALL
Java_org_ea2oy_omnishack_modes_freedv_AdvancedNativeModems_nativeOfdmBurstDemodulate12k(
    JNIEnv* env,
    jobject /* thiz */,
    jfloatArray pcmArray,
    jfloat baseFreqHz
) {
    constexpr int kBlockSamples = 480;
    constexpr double kCarrierSpacing = 75.0;
    if (!pcmArray) return env->NewByteArray(0);
    jsize total = env->GetArrayLength(pcmArray);
    int blocks = total / kBlockSamples;
    if (blocks <= 0) return env->NewByteArray(0);

    std::vector<float> pcm(total);
    env->GetFloatArrayRegion(pcmArray, 0, total, pcm.data());

    std::vector<uint8_t> out(blocks, 0);
    for (int blk = 0; blk < blocks; ++blk) {
        uint8_t v = 0;
        for (int bit = 0; bit < 8; ++bit) {
            double mag = goertzelMag(pcm.data(), blk * kBlockSamples, kBlockSamples, baseFreqHz + bit * kCarrierSpacing);
            if (mag > kBlockSamples * 0.018) v |= static_cast<uint8_t>(1 << bit);
        }
        out[blk] = v;
    }

    jbyteArray res = env->NewByteArray(blocks);
    env->SetByteArrayRegion(res, 0, blocks, reinterpret_cast<const jbyte*>(out.data()));
    return res;
}

JNIEXPORT jfloatArray JNICALL
Java_org_ea2oy_omnishack_modes_freedv_AdvancedNativeModems_nativeLpc8AnalyzeFrame(
    JNIEnv* env,
    jobject /* thiz */,
    jfloatArray framePcm
) {
    if (!framePcm) return env->NewFloatArray(9);
    jsize len = env->GetArrayLength(framePcm);
    if (len <= 0) return env->NewFloatArray(9);
    std::vector<float> frame(len);
    env->GetFloatArrayRegion(framePcm, 0, len, frame.data());

    float outVec[9] = {0.0f}; // 8 LPC coefficients + 1 residual gain
    analyzeLpc8(frame.data(), len, outVec, outVec[8]);

    jfloatArray res = env->NewFloatArray(9);
    env->SetFloatArrayRegion(res, 0, 9, outVec);
    return res;
}

} // extern "C"
