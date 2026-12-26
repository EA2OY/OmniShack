#include <jni.h>
#include <android/log.h>
#include <oboe/Oboe.h>

#include <algorithm>
#include <atomic>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <memory>
#include <mutex>
#include <string>
#include <vector>

#define LOG_TAG "OmniAudio"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

constexpr int kDefaultSampleRate = 48000;
constexpr size_t kRingCapacity = 131072; // Power of 2 (~2.73 seconds @ 48 kHz)
constexpr size_t kRingMask = kRingCapacity - 1;
constexpr float kTwoPi = 6.28318530717958647692f;

/**
 * Lock-free Single-Producer Single-Consumer ring buffer for RT-safe audio transfer (ZERO mutex/alloc in Oboe callbacks).
 */
class LockFreeRingBuffer {
public:
    LockFreeRingBuffer() : buffer_(kRingCapacity, 0.0f) {}

    void reset() {
        head_.store(0, std::memory_order_relaxed);
        tail_.store(0, std::memory_order_relaxed);
    }

    size_t write(const float* data, size_t count) {
        const size_t head = head_.load(std::memory_order_relaxed);
        const size_t tail = tail_.load(std::memory_order_acquire);
        const size_t freeSpace = kRingCapacity - (head - tail) - 1;
        const size_t toWrite = std::min(count, freeSpace);
        for (size_t i = 0; i < toWrite; ++i) {
            buffer_[(head + i) & kRingMask] = data[i];
        }
        head_.store(head + toWrite, std::memory_order_release);
        return toWrite;
    }

    size_t read(float* out, size_t maxCount) {
        const size_t tail = tail_.load(std::memory_order_relaxed);
        const size_t head = head_.load(std::memory_order_acquire);
        const size_t available = head - tail;
        const size_t toRead = std::min(maxCount, available);
        for (size_t i = 0; i < toRead; ++i) {
            out[i] = buffer_[(tail + i) & kRingMask];
        }
        tail_.store(tail + toRead, std::memory_order_release);
        return toRead;
    }

    size_t availableToRead() const {
        return head_.load(std::memory_order_acquire) - tail_.load(std::memory_order_relaxed);
    }

private:
    std::vector<float> buffer_;
    std::atomic<size_t> head_{0};
    std::atomic<size_t> tail_{0};
};

inline float dbToLinear(float db) {
    return std::pow(10.0f, db / 20.0f);
}

inline float linearToDb(float v) {
    return (v <= 1e-5f) ? -100.0f : (20.0f * std::log10(v));
}

/**
 * Dual-stream independent Oboe audio engine (ADR-003 & Carbon Review §1.1):
 * - Separate RX and TX streams prevent clock-drift xruns in Split Routing / USB Hubs
 * - InputPreset::Unprocessed verified post-open with fallback to VoiceRecognition (never Generic)
 * - SharingMode::Exclusive with automatic fallback to Shared for USB Hub codecs
 * - Channel selector (LEFT / RIGHT / MONO_SUM), pre-FFT RX gain, calibrated TX gain & TUNE generator
 */
class OmniOboeEngine {
public:
    class RxCallback : public oboe::AudioStreamDataCallback {
    public:
        explicit RxCallback(OmniOboeEngine* owner) : owner_(owner) {}

        oboe::DataCallbackResult onAudioReady(
            oboe::AudioStream* stream,
            void* audioData,
            int32_t numFrames
        ) override {
            const float* in = static_cast<const float*>(audioData);
            const int32_t chCount = stream->getChannelCount();
            const int rxChanMode = owner_->rxChannelMode_.load(std::memory_order_relaxed);
            const float preGain = owner_->rxPreGainLinear_.load(std::memory_order_relaxed);

            float sumSq = 0.0f;
            float peak = 0.0f;
            float scratch[2048];
            int32_t offset = 0;

            while (offset < numFrames) {
                const int32_t block = std::min(numFrames - offset, 2048);
                for (int32_t i = 0; i < block; ++i) {
                    const int32_t idx = (offset + i) * chCount;
                    float sample = 0.0f;
                    if (chCount == 1) {
                        sample = in[idx];
                    } else if (rxChanMode == 0) {
                        sample = in[idx]; // LEFT
                    } else if (rxChanMode == 1) {
                        sample = in[idx + 1]; // RIGHT
                    } else {
                        sample = 0.5f * (in[idx] + in[idx + 1]); // MONO_SUM
                    }
                    sample *= preGain;
                    const float absVal = std::fabs(sample);
                    if (absVal > peak) peak = absVal;
                    sumSq += sample * sample;
                    scratch[i] = std::clamp(sample, -1.0f, 1.0f);
                }
                owner_->rxRing_.write(scratch, static_cast<size_t>(block));
                offset += block;
            }

            if (numFrames > 0) {
                const float rms = std::sqrt(sumSq / static_cast<float>(numFrames));
                owner_->rxRmsDbfs_.store(linearToDb(rms), std::memory_order_relaxed);
                owner_->rxPeakDbfs_.store(linearToDb(peak), std::memory_order_relaxed);
                owner_->rxClipping_.store(peak >= 0.98f, std::memory_order_relaxed);
            }

            int64_t framePos = 0;
            int64_t timeNs = 0;
            if (stream->getTimestamp(CLOCK_MONOTONIC, &framePos, &timeNs) == oboe::Result::OK) {
                owner_->lastRxTimestampNs_.store(timeNs, std::memory_order_relaxed);
            }
            return oboe::DataCallbackResult::Continue;
        }

    private:
        OmniOboeEngine* owner_;
    };

    class TxCallback : public oboe::AudioStreamDataCallback {
    public:
        explicit TxCallback(OmniOboeEngine* owner) : owner_(owner) {}

        oboe::DataCallbackResult onAudioReady(
            oboe::AudioStream* stream,
            void* audioData,
            int32_t numFrames
        ) override {
            float* out = static_cast<float*>(audioData);
            const int32_t chCount = stream->getChannelCount();
            const int txChanMode = owner_->txChannelMode_.load(std::memory_order_relaxed);
            const float txGain = owner_->txGainLinear_.load(std::memory_order_relaxed);
            const bool tuneEnabled = owner_->tuneEnabled_.load(std::memory_order_relaxed);
            const float tuneFreq = owner_->tuneFreqHz_.load(std::memory_order_relaxed);
            const float sampleRate = static_cast<float>(stream->getSampleRate());

            float scratch[2048];
            float sumSq = 0.0f;
            int32_t offset = 0;

            while (offset < numFrames) {
                const int32_t block = std::min(numFrames - offset, 2048);
                if (tuneEnabled) {
                    const float phaseInc = kTwoPi * tuneFreq / sampleRate;
                    for (int32_t i = 0; i < block; ++i) {
                        scratch[i] = std::sin(owner_->tunePhase_) * 0.7f;
                        owner_->tunePhase_ += phaseInc;
                        if (owner_->tunePhase_ >= kTwoPi) owner_->tunePhase_ -= kTwoPi;
                    }
                } else {
                    const size_t got = owner_->txRing_.read(scratch, static_cast<size_t>(block));
                    if (got < static_cast<size_t>(block)) {
                        std::memset(scratch + got, 0, (block - got) * sizeof(float));
                    }
                }

                for (int32_t i = 0; i < block; ++i) {
                    const float s = std::clamp(scratch[i] * txGain, -0.99f, 0.99f);
                    sumSq += s * s;
                    const int32_t idx = (offset + i) * chCount;
                    if (chCount == 1) {
                        out[idx] = s;
                    } else if (txChanMode == 0) {
                        out[idx] = s;
                        out[idx + 1] = 0.0f;
                    } else if (txChanMode == 1) {
                        out[idx] = 0.0f;
                        out[idx + 1] = s;
                    } else {
                        out[idx] = s;
                        out[idx + 1] = s;
                    }
                }
                offset += block;
            }

            if (numFrames > 0) {
                const float rms = std::sqrt(sumSq / static_cast<float>(numFrames));
                owner_->txRmsDbfs_.store(linearToDb(rms), std::memory_order_relaxed);
            }
            return oboe::DataCallbackResult::Continue;
        }

    private:
        OmniOboeEngine* owner_;
    };

    OmniOboeEngine() : rxCallback_(this), txCallback_(this) {}

    ~OmniOboeEngine() {
        stopAll();
    }

    bool startRx(int32_t inputDeviceId, int32_t sampleRateHz, int rxChannelMode, float preGainDb) {
        std::lock_guard<std::mutex> lock(streamMutex_);
        stopRxLocked();
        rxRing_.reset();
        rxChannelMode_.store(rxChannelMode, std::memory_order_relaxed);
        rxPreGainLinear_.store(dbToLinear(preGainDb), std::memory_order_relaxed);

        const oboe::InputPreset presets[2] = {
            oboe::InputPreset::Unprocessed,
            oboe::InputPreset::VoiceRecognition
        };
        const oboe::SharingMode sharingModes[2] = {
            oboe::SharingMode::Exclusive,
            oboe::SharingMode::Shared
        };

        for (auto preset : presets) {
            for (auto sharing : sharingModes) {
                oboe::AudioStreamBuilder builder;
                builder.setDirection(oboe::Direction::Input)
                    ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
                    ->setSharingMode(sharing)
                    ->setFormat(oboe::AudioFormat::Float)
                    ->setSampleRate(sampleRateHz > 0 ? sampleRateHz : kDefaultSampleRate)
                    ->setSampleRateConversionQuality(oboe::SampleRateConversionQuality::Medium)
                    ->setChannelCount(oboe::ChannelCount::Stereo)
                    ->setInputPreset(preset)
                    ->setDataCallback(&rxCallback_);
                if (inputDeviceId > 0) {
                    builder.setDeviceId(inputDeviceId);
                }

                oboe::Result res = builder.openStream(rxStream_);
                if (res != oboe::Result::OK) {
                    // Fallback to Mono if Stereo fails on built-in mic
                    builder.setChannelCount(oboe::ChannelCount::Mono);
                    res = builder.openStream(rxStream_);
                }
                if (res == oboe::Result::OK && rxStream_) {
                    // Verify actual preset granted by OEM HAL (Carbon Review §1.1.2)
                    const auto granted = rxStream_->getInputPreset();
                    if (preset == oboe::InputPreset::Unprocessed && granted != oboe::InputPreset::Unprocessed) {
                        LOGW("OEM HAL ignored Unprocessed preset (got %d); trying VoiceRecognition fallback", static_cast<int>(granted));
                        rxStream_->close();
                        rxStream_.reset();
                        continue;
                    }
                    activeInputPresetName_ = (granted == oboe::InputPreset::Unprocessed)
                        ? "UNPROCESSED"
                        : "VOICE_RECOGNITION";
                    if (rxStream_->requestStart() == oboe::Result::OK) {
                        LOGI("RX stream started: sr=%d ch=%d preset=%s", rxStream_->getSampleRate(),
                             rxStream_->getChannelCount(), activeInputPresetName_.c_str());
                        return true;
                    }
                    rxStream_->close();
                    rxStream_.reset();
                }
            }
        }
        LOGE("Failed to open RX Oboe stream for deviceId=%d", inputDeviceId);
        return false;
    }

    bool startTx(int32_t outputDeviceId, int32_t sampleRateHz, int txChannelMode, float txGainDb) {
        std::lock_guard<std::mutex> lock(streamMutex_);
        stopTxLocked();
        txRing_.reset();
        txChannelMode_.store(txChannelMode, std::memory_order_relaxed);
        txGainLinear_.store(dbToLinear(txGainDb), std::memory_order_relaxed);
        tunePhase_ = 0.0f;

        const oboe::SharingMode sharingModes[2] = {
            oboe::SharingMode::Exclusive,
            oboe::SharingMode::Shared
        };
        for (auto sharing : sharingModes) {
            oboe::AudioStreamBuilder builder;
            builder.setDirection(oboe::Direction::Output)
                ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
                ->setSharingMode(sharing)
                ->setFormat(oboe::AudioFormat::Float)
                ->setSampleRate(sampleRateHz > 0 ? sampleRateHz : kDefaultSampleRate)
                ->setSampleRateConversionQuality(oboe::SampleRateConversionQuality::Medium)
                ->setChannelCount(oboe::ChannelCount::Stereo)
                ->setUsage(oboe::Usage::Media)
                ->setContentType(oboe::ContentType::Sonification)
                ->setDataCallback(&txCallback_);
            if (outputDeviceId > 0) {
                builder.setDeviceId(outputDeviceId);
            }

            if (builder.openStream(txStream_) == oboe::Result::OK && txStream_) {
                if (txStream_->requestStart() == oboe::Result::OK) {
                    LOGI("TX stream started: sr=%d ch=%d", txStream_->getSampleRate(), txStream_->getChannelCount());
                    return true;
                }
                txStream_->close();
                txStream_.reset();
            }
        }
        LOGE("Failed to open TX Oboe stream for deviceId=%d", outputDeviceId);
        return false;
    }

    void stopRx() {
        std::lock_guard<std::mutex> lock(streamMutex_);
        stopRxLocked();
    }

    void stopTx() {
        std::lock_guard<std::mutex> lock(streamMutex_);
        stopTxLocked();
    }

    void stopAll() {
        std::lock_guard<std::mutex> lock(streamMutex_);
        stopTxLocked();
        stopRxLocked();
    }

    void clearTxBuffer() {
        tuneEnabled_.store(false, std::memory_order_relaxed);
        txRing_.reset();
    }

    void setTuneEnabled(bool enabled, float freqHz) {
        tuneFreqHz_.store(freqHz, std::memory_order_relaxed);
        tuneEnabled_.store(enabled, std::memory_order_relaxed);
    }

    void setGains(float rxPreGainDb, float txGainDb) {
        rxPreGainLinear_.store(dbToLinear(rxPreGainDb), std::memory_order_relaxed);
        txGainLinear_.store(dbToLinear(txGainDb), std::memory_order_relaxed);
    }

    void setChannels(int rxChanMode, int txChanMode) {
        rxChannelMode_.store(rxChanMode, std::memory_order_relaxed);
        txChannelMode_.store(txChanMode, std::memory_order_relaxed);
    }

    size_t readRx(float* out, size_t maxCount) { return rxRing_.read(out, maxCount); }
    size_t writeTx(const float* in, size_t count) { return txRing_.write(in, count); }
    size_t getTxBufferedFrames() const { return txRing_.availableToRead(); }

    float getRxRmsDbfs() const { return rxRmsDbfs_.load(std::memory_order_relaxed); }
    float getRxPeakDbfs() const { return rxPeakDbfs_.load(std::memory_order_relaxed); }
    bool isRxClipping() const { return rxClipping_.load(std::memory_order_relaxed); }
    float getTxRmsDbfs() const { return txRmsDbfs_.load(std::memory_order_relaxed); }
    int64_t getLastRxTimestampNs() const { return lastRxTimestampNs_.load(std::memory_order_relaxed); }
    std::string getActivePresetName() const {
        std::lock_guard<std::mutex> lock(streamMutex_);
        return activeInputPresetName_;
    }

    int32_t getRxXRunCount() {
        std::lock_guard<std::mutex> lock(streamMutex_);
        if (!rxStream_) return 0;
        auto res = rxStream_->getXRunCount();
        return res ? res.value() : 0;
    }

    int32_t getTxXRunCount() {
        std::lock_guard<std::mutex> lock(streamMutex_);
        if (!txStream_) return 0;
        auto res = txStream_->getXRunCount();
        return res ? res.value() : 0;
    }

    bool isRxActive() {
        std::lock_guard<std::mutex> lock(streamMutex_);
        return rxStream_ != nullptr;
    }

    bool isTxActive() {
        std::lock_guard<std::mutex> lock(streamMutex_);
        return txStream_ != nullptr;
    }

private:
    void stopRxLocked() {
        if (rxStream_) {
            rxStream_->requestStop();
            rxStream_->close();
            rxStream_.reset();
        }
    }

    void stopTxLocked() {
        tuneEnabled_.store(false, std::memory_order_relaxed);
        if (txStream_) {
            txStream_->requestStop();
            txStream_->close();
            txStream_.reset();
        }
    }

    mutable std::mutex streamMutex_;
    std::shared_ptr<oboe::AudioStream> rxStream_;
    std::shared_ptr<oboe::AudioStream> txStream_;
    RxCallback rxCallback_;
    TxCallback txCallback_;
    LockFreeRingBuffer rxRing_;
    LockFreeRingBuffer txRing_;

    std::atomic<int> rxChannelMode_{0};
    std::atomic<int> txChannelMode_{0};
    std::atomic<float> rxPreGainLinear_{1.0f};
    std::atomic<float> txGainLinear_{0.5f};
    std::atomic<bool> tuneEnabled_{false};
    std::atomic<float> tuneFreqHz_{1500.0f};
    float tunePhase_{0.0f};

    std::atomic<float> rxRmsDbfs_{-90.0f};
    std::atomic<float> rxPeakDbfs_{-90.0f};
    std::atomic<bool> rxClipping_{false};
    std::atomic<float> txRmsDbfs_{-90.0f};
    std::atomic<int64_t> lastRxTimestampNs_{0};
    std::string activeInputPresetName_{"UNPROCESSED"};
};

} // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_org_ea2oy_omnishack_core_audio_NativeOboeBridge_nativeCreate(JNIEnv*, jobject) {
    return reinterpret_cast<jlong>(new OmniOboeEngine());
}

JNIEXPORT void JNICALL
Java_org_ea2oy_omnishack_core_audio_NativeOboeBridge_nativeDestroy(JNIEnv*, jobject, jlong handle) {
    delete reinterpret_cast<OmniOboeEngine*>(handle);
}

JNIEXPORT jboolean JNICALL
Java_org_ea2oy_omnishack_core_audio_NativeOboeBridge_nativeStartRx(
    JNIEnv*, jobject, jlong handle, jint deviceId, jint sampleRateHz, jint rxChannelMode, jfloat preGainDb
) {
    auto* eng = reinterpret_cast<OmniOboeEngine*>(handle);
    return eng && eng->startRx(deviceId, sampleRateHz, rxChannelMode, preGainDb) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_org_ea2oy_omnishack_core_audio_NativeOboeBridge_nativeStartTx(
    JNIEnv*, jobject, jlong handle, jint deviceId, jint sampleRateHz, jint txChannelMode, jfloat txGainDb
) {
    auto* eng = reinterpret_cast<OmniOboeEngine*>(handle);
    return eng && eng->startTx(deviceId, sampleRateHz, txChannelMode, txGainDb) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_org_ea2oy_omnishack_core_audio_NativeOboeBridge_nativeStopRx(JNIEnv*, jobject, jlong handle) {
    if (auto* eng = reinterpret_cast<OmniOboeEngine*>(handle)) eng->stopRx();
}

JNIEXPORT void JNICALL
Java_org_ea2oy_omnishack_core_audio_NativeOboeBridge_nativeStopTx(JNIEnv*, jobject, jlong handle) {
    if (auto* eng = reinterpret_cast<OmniOboeEngine*>(handle)) eng->stopTx();
}

JNIEXPORT void JNICALL
Java_org_ea2oy_omnishack_core_audio_NativeOboeBridge_nativeClearTx(JNIEnv*, jobject, jlong handle) {
    if (auto* eng = reinterpret_cast<OmniOboeEngine*>(handle)) eng->clearTxBuffer();
}

JNIEXPORT void JNICALL
Java_org_ea2oy_omnishack_core_audio_NativeOboeBridge_nativeSetTune(
    JNIEnv*, jobject, jlong handle, jboolean enabled, jfloat freqHz
) {
    if (auto* eng = reinterpret_cast<OmniOboeEngine*>(handle)) eng->setTuneEnabled(enabled == JNI_TRUE, freqHz);
}

JNIEXPORT void JNICALL
Java_org_ea2oy_omnishack_core_audio_NativeOboeBridge_nativeSetGains(
    JNIEnv*, jobject, jlong handle, jfloat rxPreGainDb, jfloat txGainDb
) {
    if (auto* eng = reinterpret_cast<OmniOboeEngine*>(handle)) eng->setGains(rxPreGainDb, txGainDb);
}

JNIEXPORT void JNICALL
Java_org_ea2oy_omnishack_core_audio_NativeOboeBridge_nativeSetChannels(
    JNIEnv*, jobject, jlong handle, jint rxChannelMode, jint txChannelMode
) {
    if (auto* eng = reinterpret_cast<OmniOboeEngine*>(handle)) eng->setChannels(rxChannelMode, txChannelMode);
}

JNIEXPORT jint JNICALL
Java_org_ea2oy_omnishack_core_audio_NativeOboeBridge_nativeReadRx(
    JNIEnv* env, jobject, jlong handle, jfloatArray outArray, jint maxCount
) {
    auto* eng = reinterpret_cast<OmniOboeEngine*>(handle);
    if (!eng || !outArray || maxCount <= 0) return 0;
    const jsize arrLen = env->GetArrayLength(outArray);
    const jint safeMax = std::min<jint>(maxCount, arrLen);
    if (safeMax <= 0) return 0;
    if (safeMax <= 4096) {
        float stackBuf[4096];
        const size_t got = eng->readRx(stackBuf, static_cast<size_t>(safeMax));
        if (got > 0) {
            env->SetFloatArrayRegion(outArray, 0, static_cast<jsize>(got), stackBuf);
        }
        return static_cast<jint>(got);
    }
    std::vector<float> tmp(static_cast<size_t>(safeMax));
    const size_t got = eng->readRx(tmp.data(), tmp.size());
    if (got > 0) {
        env->SetFloatArrayRegion(outArray, 0, static_cast<jsize>(got), tmp.data());
    }
    return static_cast<jint>(got);
}

JNIEXPORT jint JNICALL
Java_org_ea2oy_omnishack_core_audio_NativeOboeBridge_nativeWriteTx(
    JNIEnv* env, jobject, jlong handle, jfloatArray inArray, jint count
) {
    auto* eng = reinterpret_cast<OmniOboeEngine*>(handle);
    if (!eng || !inArray || count <= 0) return 0;
    const jsize arrLen = env->GetArrayLength(inArray);
    const jint safeCount = std::min<jint>(count, arrLen);
    if (safeCount <= 0) return 0;
    if (safeCount <= 4096) {
        float stackBuf[4096];
        env->GetFloatArrayRegion(inArray, 0, safeCount, stackBuf);
        return static_cast<jint>(eng->writeTx(stackBuf, static_cast<size_t>(safeCount)));
    }
    std::vector<float> tmp(static_cast<size_t>(safeCount));
    env->GetFloatArrayRegion(inArray, 0, safeCount, tmp.data());
    return static_cast<jint>(eng->writeTx(tmp.data(), tmp.size()));
}

JNIEXPORT jint JNICALL
Java_org_ea2oy_omnishack_core_audio_NativeOboeBridge_nativeGetTxBufferedFrames(
    JNIEnv*, jobject, jlong handle
) {
    auto* eng = reinterpret_cast<OmniOboeEngine*>(handle);
    return eng ? static_cast<jint>(eng->getTxBufferedFrames()) : 0;
}

JNIEXPORT jfloatArray JNICALL
Java_org_ea2oy_omnishack_core_audio_NativeOboeBridge_nativeGetMetrics(JNIEnv* env, jobject, jlong handle) {
    auto* eng = reinterpret_cast<OmniOboeEngine*>(handle);
    jfloat values[7] = {-90.f, -90.f, 0.f, -90.f, 0.f, 0.f, 0.f};
    if (eng) {
        values[0] = eng->getRxRmsDbfs();
        values[1] = eng->getRxPeakDbfs();
        values[2] = eng->isRxClipping() ? 1.f : 0.f;
        values[3] = eng->getTxRmsDbfs();
        values[4] = static_cast<float>(eng->getRxXRunCount());
        values[5] = static_cast<float>(eng->getTxXRunCount());
        values[6] = (eng->isRxActive() ? 1.f : 0.f) + (eng->isTxActive() ? 2.f : 0.f);
    }
    jfloatArray arr = env->NewFloatArray(7);
    env->SetFloatArrayRegion(arr, 0, 7, values);
    return arr;
}

JNIEXPORT jlong JNICALL
Java_org_ea2oy_omnishack_core_audio_NativeOboeBridge_nativeGetLastRxTimestampNs(JNIEnv*, jobject, jlong handle) {
    auto* eng = reinterpret_cast<OmniOboeEngine*>(handle);
    return eng ? eng->getLastRxTimestampNs() : 0L;
}

JNIEXPORT jstring JNICALL
Java_org_ea2oy_omnishack_core_audio_NativeOboeBridge_nativeGetActivePreset(JNIEnv* env, jobject, jlong handle) {
    auto* eng = reinterpret_cast<OmniOboeEngine*>(handle);
    const std::string name = eng ? eng->getActivePresetName() : "UNKNOWN";
    return env->NewStringUTF(name.c_str());
}

} // extern "C"
