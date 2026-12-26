#include <jni.h>
#include <pffft/pffft.h>

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <vector>

namespace {

constexpr int kFftSize = 1024;
constexpr int kFirTaps = 31;
constexpr float kPi = 3.14159265358979323846f;

class OmniDspProcessor {
public:
    OmniDspProcessor()
        : fftSetup_(pffft_new_setup(kFftSize, PFFFT_REAL)),
          fftInput_(static_cast<float*>(pffft_aligned_malloc(kFftSize * sizeof(float)))),
          fftOutput_(static_cast<float*>(pffft_aligned_malloc(kFftSize * sizeof(float)))),
          fftWork_(static_cast<float*>(pffft_aligned_malloc(kFftSize * sizeof(float)))),
          window_(kFftSize, 0.0f),
          slidingBuf_(kFftSize, 0.0f),
          decimHist_(kFirTaps, 0.0f),
          interpHist_(kFirTaps, 0.0f),
          firCoeffs_(kFirTaps, 0.0f) {
        // Hann window for clean low-sidelobe waterfall
        for (int i = 0; i < kFftSize; ++i) {
            window_[i] = 0.5f * (1.0f - std::cos(2.0f * kPi * static_cast<float>(i) / static_cast<float>(kFftSize - 1)));
        }
        // 31-tap Blackman-windowed low-pass FIR @ Fc = 0.105 * Fs (~5.04 kHz @ 48 kHz -> clean 4x decimation to 12 kHz)
        const int half = kFirTaps / 2;
        const float fc = 0.105f;
        float sum = 0.0f;
        for (int i = 0; i < kFirTaps; ++i) {
            const int n = i - half;
            const float sinc = (n == 0)
                ? (2.0f * fc)
                : (std::sin(2.0f * kPi * fc * static_cast<float>(n)) / (kPi * static_cast<float>(n)));
            const float w = 0.42f - 0.5f * std::cos(2.0f * kPi * i / (kFirTaps - 1))
                + 0.08f * std::cos(4.0f * kPi * i / (kFirTaps - 1));
            firCoeffs_[i] = sinc * w;
            sum += firCoeffs_[i];
        }
        for (float& c : firCoeffs_) c /= sum;
    }

    ~OmniDspProcessor() {
        if (fftSetup_) pffft_destroy_setup(fftSetup_);
        if (fftInput_) pffft_aligned_free(fftInput_);
        if (fftOutput_) pffft_aligned_free(fftOutput_);
        if (fftWork_) pffft_aligned_free(fftWork_);
    }

    /**
     * Decimates 48 kHz mono samples -> 12 kHz mono samples (exact 4x anti-aliased FIR).
     */
    int decimate48kTo12k(const float* in48k, int inCount, float* out12k, int maxOut) {
        int outIdx = 0;
        for (int i = 0; i < inCount; ++i) {
            decimHist_[decimPos_] = in48k[i];
            decimPos_ = (decimPos_ + 1) % kFirTaps;
            ++decimPhase_;
            if (decimPhase_ == 4) {
                decimPhase_ = 0;
                if (outIdx < maxOut) {
                    float acc = 0.0f;
                    int idx = decimPos_;
                    for (int k = 0; k < kFirTaps; ++k) {
                        acc += decimHist_[idx] * firCoeffs_[k];
                        idx = (idx + 1) % kFirTaps;
                    }
                    out12k[outIdx++] = acc;
                }
            }
        }
        return outIdx;
    }

    /**
     * Interpolates 12 kHz mono samples -> 48 kHz mono samples (exact 4x polyphase/FIR).
     */
    int interpolate12kTo48k(const float* in12k, int inCount, float* out48k, int maxOut) {
        int outIdx = 0;
        for (int i = 0; i < inCount && outIdx + 3 < maxOut; ++i) {
            for (int phase = 0; phase < 4; ++phase) {
                interpHist_[interpPos_] = (phase == 0) ? (in12k[i] * 4.0f) : 0.0f;
                interpPos_ = (interpPos_ + 1) % kFirTaps;
                float acc = 0.0f;
                int idx = interpPos_;
                for (int k = 0; k < kFirTaps; ++k) {
                    acc += interpHist_[idx] * firCoeffs_[k];
                    idx = (idx + 1) % kFirTaps;
                }
                out48k[outIdx++] = std::clamp(acc, -1.0f, 1.0f);
            }
        }
        return outIdx;
    }

    /**
     * Feeds 12 kHz samples into sliding window and computes normalized [0..1] waterfall bins
     * spanning [0 .. maxFreqHz] (e.g., 0..3200 Hz).
     */
    void computeWaterfallRow(
        const float* in12k,
        int inCount,
        float sampleRateHz,
        float maxFreqHz,
        float* outBins,
        int outBinCount
    ) {
        if (!fftSetup_ || outBinCount <= 0) return;

        // Shift sliding buffer
        const int copyCount = std::min(inCount, kFftSize);
        if (copyCount < kFftSize) {
            std::memmove(slidingBuf_.data(), slidingBuf_.data() + copyCount, (kFftSize - copyCount) * sizeof(float));
            std::memcpy(slidingBuf_.data() + (kFftSize - copyCount), in12k + (inCount - copyCount), copyCount * sizeof(float));
        } else {
            std::memcpy(slidingBuf_.data(), in12k + (inCount - kFftSize), kFftSize * sizeof(float));
        }

        for (int i = 0; i < kFftSize; ++i) {
            fftInput_[i] = slidingBuf_[i] * window_[i];
        }
        pffft_transform_ordered(fftSetup_, fftInput_, fftOutput_, fftWork_, PFFFT_FORWARD);

        const int maxUsefulBin = std::min(kFftSize / 2 - 1,
            static_cast<int>(std::ceil(maxFreqHz * kFftSize / sampleRateHz)));
        const float scale = 1.0f / static_cast<float>(kFftSize);

        for (int x = 0; x < outBinCount; ++x) {
            const float fBin = (static_cast<float>(x) / static_cast<float>(outBinCount)) * static_cast<float>(maxUsefulBin);
            const int b = std::clamp(static_cast<int>(fBin), 1, kFftSize / 2 - 1);
            const float re = fftOutput_[2 * b] * scale;
            const float im = fftOutput_[2 * b + 1] * scale;
            const float mag = std::sqrt(re * re + im * im);
            const float db = (mag <= 1e-6f) ? -120.0f : (20.0f * std::log10(mag));
            // Map [-105 dB .. -25 dB] -> [0.0 .. 1.0]
            outBins[x] = std::clamp((db + 105.0f) / 80.0f, 0.0f, 1.0f);
        }
    }

private:
    PFFFT_Setup* fftSetup_;
    float* fftInput_;
    float* fftOutput_;
    float* fftWork_;
    std::vector<float> window_;
    std::vector<float> slidingBuf_;
    std::vector<float> decimHist_;
    std::vector<float> interpHist_;
    std::vector<float> firCoeffs_;
    int decimPos_{0};
    int decimPhase_{0};
    int interpPos_{0};
};

} // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_org_ea2oy_omnishack_core_dsp_OmniDspEngine_nativeCreate(JNIEnv*, jobject) {
    return reinterpret_cast<jlong>(new OmniDspProcessor());
}

JNIEXPORT void JNICALL
Java_org_ea2oy_omnishack_core_dsp_OmniDspEngine_nativeDestroy(JNIEnv*, jobject, jlong handle) {
    delete reinterpret_cast<OmniDspProcessor*>(handle);
}

JNIEXPORT jint JNICALL
Java_org_ea2oy_omnishack_core_dsp_OmniDspEngine_nativeDecimate48kTo12k(
    JNIEnv* env, jobject, jlong handle, jfloatArray in48k, jint inCount, jfloatArray out12k
) {
    auto* dsp = reinterpret_cast<OmniDspProcessor*>(handle);
    if (!dsp || !in48k || !out12k || inCount <= 0) return 0;
    const jint safeIn = std::min<jint>(inCount, env->GetArrayLength(in48k));
    const jsize maxOut = env->GetArrayLength(out12k);
    if (safeIn <= 0 || maxOut <= 0) return 0;
    if (safeIn <= 4096 && maxOut <= 2048) {
        float inBuf[4096];
        float outBuf[2048];
        env->GetFloatArrayRegion(in48k, 0, safeIn, inBuf);
        const int produced = dsp->decimate48kTo12k(inBuf, safeIn, outBuf, maxOut);
        if (produced > 0) env->SetFloatArrayRegion(out12k, 0, produced, outBuf);
        return produced;
    }
    std::vector<float> inBuf(static_cast<size_t>(safeIn));
    std::vector<float> outBuf(static_cast<size_t>(maxOut));
    env->GetFloatArrayRegion(in48k, 0, safeIn, inBuf.data());
    const int produced = dsp->decimate48kTo12k(inBuf.data(), safeIn, outBuf.data(), maxOut);
    if (produced > 0) {
        env->SetFloatArrayRegion(out12k, 0, produced, outBuf.data());
    }
    return produced;
}

JNIEXPORT jint JNICALL
Java_org_ea2oy_omnishack_core_dsp_OmniDspEngine_nativeInterpolate12kTo48k(
    JNIEnv* env, jobject, jlong handle, jfloatArray in12k, jint inCount, jfloatArray out48k
) {
    auto* dsp = reinterpret_cast<OmniDspProcessor*>(handle);
    if (!dsp || !in12k || !out48k || inCount <= 0) return 0;
    const jint safeIn = std::min<jint>(inCount, env->GetArrayLength(in12k));
    const jsize maxOut = env->GetArrayLength(out48k);
    if (safeIn <= 0 || maxOut <= 0) return 0;
    std::vector<float> inBuf(static_cast<size_t>(safeIn));
    std::vector<float> outBuf(static_cast<size_t>(maxOut));
    env->GetFloatArrayRegion(in12k, 0, safeIn, inBuf.data());
    const int produced = dsp->interpolate12kTo48k(inBuf.data(), safeIn, outBuf.data(), maxOut);
    if (produced > 0) {
        env->SetFloatArrayRegion(out48k, 0, produced, outBuf.data());
    }
    return produced;
}

JNIEXPORT void JNICALL
Java_org_ea2oy_omnishack_core_dsp_OmniDspEngine_nativeComputeWaterfallRow(
    JNIEnv* env, jobject, jlong handle, jfloatArray in12k, jint inCount, jfloat sampleRateHz, jfloat maxFreqHz, jfloatArray outBins
) {
    auto* dsp = reinterpret_cast<OmniDspProcessor*>(handle);
    if (!dsp || !in12k || !outBins || inCount <= 0) return;
    const jint safeIn = std::min<jint>(inCount, env->GetArrayLength(in12k));
    const jsize binCount = env->GetArrayLength(outBins);
    if (safeIn <= 0 || binCount <= 0) return;
    if (safeIn <= 2048 && binCount <= 1024) {
        float inBuf[2048];
        float outBuf[1024];
        env->GetFloatArrayRegion(in12k, 0, safeIn, inBuf);
        dsp->computeWaterfallRow(inBuf, safeIn, sampleRateHz, maxFreqHz, outBuf, binCount);
        env->SetFloatArrayRegion(outBins, 0, binCount, outBuf);
        return;
    }
    std::vector<float> inBuf(static_cast<size_t>(safeIn));
    std::vector<float> outBuf(static_cast<size_t>(binCount));
    env->GetFloatArrayRegion(in12k, 0, safeIn, inBuf.data());
    dsp->computeWaterfallRow(inBuf.data(), safeIn, sampleRateHz, maxFreqHz, outBuf.data(), binCount);
    env->SetFloatArrayRegion(outBins, 0, binCount, outBuf.data());
}

} // extern "C"
