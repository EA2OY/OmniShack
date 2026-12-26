package org.ea2oy.omnishack.core.sync

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypted local credentials vault backed by Android Keystore AES-256-GCM
 * for QRZ.com, eQSL.cc, Club Log, Wavelog/Cloudlog, HRDLog, HamQTH, and LoTW.
 */
class SyncCredentialsStore(private val storageFile: File) {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }

    fun loadConfigs(): List<SyncServiceConfig> {
        if (!storageFile.exists()) return defaultConfigs()
        return runCatching {
            val raw = storageFile.readText(Charsets.UTF_8)
            val decrypted = decryptWithKeystore(raw)
            val saved = json.decodeFromString<List<SyncServiceConfig>>(decrypted)
            val existingServices = saved.mapTo(HashSet()) { it.service }
            saved + defaultConfigs().filter { it.service !in existingServices }
        }.getOrElse { defaultConfigs() }
    }

    fun saveConfigs(configs: List<SyncServiceConfig>) {
        storageFile.parentFile?.mkdirs()
        val serialized = json.encodeToString(configs)
        val encrypted = encryptWithKeystore(serialized)
        storageFile.writeText(encrypted, Charsets.UTF_8)
    }

    private fun getOrCreateKeystoreKey(): SecretKey? = runCatching {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey) ?: run {
            val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            gen.init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            gen.generateKey()
        }
    }.getOrNull()

    private fun encryptWithKeystore(plainText: String): String {
        val key = getOrCreateKeystoreKey() ?: return "PLAIN:$plainText"
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ct = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(ct, Base64.NO_WRAP)
        return "GCM:$ivB64:$ctB64"
    }

    private fun decryptWithKeystore(stored: String): String {
        if (stored.startsWith("PLAIN:")) return stored.removePrefix("PLAIN:")
        if (!stored.startsWith("GCM:")) return stored
        val parts = stored.split(':')
        if (parts.size != 3) error("Corrupt vault")
        val key = getOrCreateKeystoreKey() ?: error("Keystore unavailable")
        val iv = Base64.decode(parts[1], Base64.NO_WRAP)
        val ct = Base64.decode(parts[2], Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "omnishack_sync_vault_aes256"

        fun open(context: Context): SyncCredentialsStore =
            SyncCredentialsStore(File(context.filesDir, "sync_vault/credentials.enc"))

        fun defaultConfigs(): List<SyncServiceConfig> = listOf(
            SyncServiceConfig(SyncService.QRZ_LOGBOOK, false, "https://logbook.qrz.com/api"),
            SyncServiceConfig(SyncService.EQSL_CC, false, "https://www.eqsl.cc/qslcard/importADIF.cfm"),
            SyncServiceConfig(SyncService.CLUB_LOG, false, "https://clublog.org/realtime.php"),
            SyncServiceConfig(SyncService.WAVELOG_CLOUDLOG, false, "https://wavelog.example.org/index.php/api/qso"),
            SyncServiceConfig(SyncService.QSONET_ADIF, false, "https://qsonet.es"),
            SyncServiceConfig(SyncService.HRDLOG, false, "https://robot.hrdlog.net/newentry.aspx"),
            SyncServiceConfig(SyncService.LOTW, false, SyncFanOutEngine.DEFAULT_LOTW_REPORT_URL)
        )
    }
}
