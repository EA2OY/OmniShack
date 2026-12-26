package org.ea2oy.omnishack.core.model

import kotlinx.serialization.Serializable

/**
 * Amateur radio frequency bands with ITU Region 1 (Spain / EA) limits and standard digital dial frequencies.
 */
@Serializable
enum class Band(
    val adifName: String,
    val label: String,
    val startHz: Long,
    val endHz: Long,
    val ft8DialHz: Long,
    val ft4DialHz: Long,
    val ft2DialHz: Long,
    val wsprDialHz: Long,
    val js8DialHz: Long
) {
    B160M("160m", "160m", 1_810_000L, 1_850_000L, 1_840_000L, 1_840_000L, 1_840_000L, 1_836_600L, 1_842_000L),
    B80M("80m", "80m", 3_500_000L, 3_800_000L, 3_573_000L, 3_575_500L, 3_578_000L, 3_568_600L, 3_578_000L),
    B60M("60m", "60m", 5_351_500L, 5_366_500L, 5_357_000L, 5_357_000L, 5_357_000L, 5_364_700L, 5_357_000L),
    B40M("40m", "40m", 7_000_000L, 7_200_000L, 7_074_000L, 7_047_500L, 7_050_000L, 7_038_600L, 7_078_000L),
    B30M("30m", "30m", 10_100_000L, 10_150_000L, 10_136_000L, 10_140_000L, 10_142_000L, 10_138_700L, 10_130_000L),
    B20M("20m", "20m", 14_000_000L, 14_350_000L, 14_074_000L, 14_080_000L, 14_084_000L, 14_095_600L, 14_078_000L),
    B17M("17m", "17m", 18_068_000L, 18_168_000L, 18_100_000L, 18_104_000L, 18_106_000L, 18_104_600L, 18_104_000L),
    B15M("15m", "15m", 21_000_000L, 21_450_000L, 21_074_000L, 21_140_000L, 21_144_000L, 21_094_600L, 21_078_000L),
    B12M("12m", "12m", 24_890_000L, 24_990_000L, 24_915_000L, 24_919_000L, 24_921_000L, 24_924_600L, 24_922_000L),
    B10M("10m", "10m", 28_000_000L, 29_700_000L, 28_074_000L, 28_180_000L, 28_184_000L, 28_124_600L, 28_078_000L),
    B6M("6m", "6m", 50_000_000L, 52_000_000L, 50_313_000L, 50_318_000L, 50_320_000L, 50_293_000L, 50_318_000L),
    B2M("2m", "2m", 144_000_000L, 146_000_000L, 144_174_000L, 144_170_000L, 144_174_000L, 144_489_000L, 144_178_000L),
    B70CM("70cm", "70cm", 430_000_000L, 440_000_000L, 432_174_000L, 432_174_000L, 432_174_000L, 432_300_000L, 432_178_000L);

    companion object {
        fun fromFrequencyHz(freqHz: Long): Band? = entries.firstOrNull { freqHz in it.startHz..it.endHz }

        fun fromAdif(name: String): Band? = entries.firstOrNull { it.adifName.equals(name.trim(), ignoreCase = true) }
    }
}
