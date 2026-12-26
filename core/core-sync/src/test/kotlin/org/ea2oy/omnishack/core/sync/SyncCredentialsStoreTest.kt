package org.ea2oy.omnishack.core.sync

import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SyncCredentialsStoreTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun roundTripSavesAndLoadsSyncServiceConfigs() {
        val file = tmp.newFile("vault.enc")
        file.delete()
        val store = SyncCredentialsStore(file)
        val defaults = store.loadConfigs()
        assertThat(defaults.map { it.service }).contains(SyncService.QRZ_LOGBOOK)

        val updated = defaults.map {
            if (it.service == SyncService.QRZ_LOGBOOK) it.copy(enabled = true, apiKey = "SECRET-KEY-EA2OY") else it
        }
        store.saveConfigs(updated)
        val reloaded = store.loadConfigs()
        val qrz = reloaded.first { it.service == SyncService.QRZ_LOGBOOK }
        assertThat(qrz.enabled).isTrue()
        assertThat(qrz.apiKey).isEqualTo("SECRET-KEY-EA2OY")
    }
}
