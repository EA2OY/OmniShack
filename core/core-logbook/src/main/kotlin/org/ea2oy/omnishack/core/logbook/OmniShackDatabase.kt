package org.ea2oy.omnishack.core.logbook

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.ea2oy.omnishack.core.model.QsoRecord
import org.ea2oy.omnishack.core.model.StationProfile
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Dao
interface OmniShackDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQso(entity: QsoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQsos(entities: List<QsoEntity>)

    @Query("DELETE FROM qsos WHERE uuid = :uuid")
    suspend fun deleteQsoByUuid(uuid: String)

    @Query("SELECT * FROM qsos ORDER BY qsoDate DESC, timeOn DESC LIMIT :limit")
    fun observeRecentQsos(limit: Int = 500): Flow<List<QsoEntity>>

    @Query("SELECT * FROM qsos ORDER BY qsoDate DESC, timeOn DESC")
    suspend fun getAllQsos(): List<QsoEntity>

    @Query("SELECT * FROM qsos WHERE call = :call ORDER BY qsoDate DESC, timeOn DESC")
    suspend fun getPreviousQsosWith(call: String): List<QsoEntity>

    @Query("SELECT COUNT(*) FROM qsos WHERE call = :call AND band = :band AND mode = :mode")
    suspend fun countWorkedBefore(call: String, band: String, mode: String): Int

    @Query("SELECT COUNT(*) FROM qsos")
    fun observeQsoCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStationProfile(profile: StationProfileEntity): Long

    @Query("SELECT * FROM station_profiles ORDER BY id ASC")
    fun observeStationProfiles(): Flow<List<StationProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOperation(operation: OperationEntity): Long

    @Query("SELECT * FROM operations ORDER BY startedAtUtcMillis DESC")
    fun observeOperations(): Flow<List<OperationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAwardCredit(award: QsoAwardEntity)
}

@Database(
    entities = [
        StationProfileEntity::class,
        OperationEntity::class,
        QsoEntity::class,
        QsoAwardEntity::class,
        QsoSyncStatusEntity::class,
        SyncQueueEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class OmniShackDatabase : RoomDatabase() {
    abstract fun dao(): OmniShackDao

    companion object {
        @Volatile
        private var instance: OmniShackDatabase? = null

        fun getInstance(context: Context): OmniShackDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    OmniShackDatabase::class.java,
                    "omnishack_logbook.db"
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

class LogbookRepository(
    private val dao: OmniShackDao,
    private val backupDir: File
) {
    fun observeRecentQsos(limit: Int = 500): Flow<List<QsoRecord>> =
        dao.observeRecentQsos(limit).map { list -> list.map { it.toDomain() } }

    fun observeQsoCount(): Flow<Int> = dao.observeQsoCount()

    fun observeStationProfiles(): Flow<List<StationProfile>> =
        dao.observeStationProfiles().map { list -> list.map { it.toDomain() } }

    suspend fun saveQso(record: QsoRecord) {
        dao.upsertQso(record.toEntity())
    }

    suspend fun deleteQso(uuid: String) {
        dao.deleteQsoByUuid(uuid)
    }

    suspend fun isWorkedBefore(call: String, band: String, mode: String): Boolean =
        dao.countWorkedBefore(call.uppercase(), band.lowercase(), mode.uppercase()) > 0

    suspend fun getPreviousQsos(call: String): List<QsoRecord> =
        dao.getPreviousQsosWith(call.uppercase()).map { it.toDomain() }

    suspend fun saveStationProfile(profile: StationProfile): Long =
        dao.upsertStationProfile(profile.toEntity())

    suspend fun getAllQsosSnapshot(): List<QsoRecord> = dao.getAllQsos().map { it.toDomain() }

    suspend fun exportAllToAdif(): String = AdifCodec.exportAdif(dao.getAllQsos().map { it.toDomain() })

    suspend fun importAdif(rawAdif: String): Int {
        val parsed = AdifCodec.parseAdif(rawAdif)
        if (parsed.isNotEmpty()) {
            dao.upsertQsos(parsed.map { it.toEntity() })
        }
        return parsed.size
    }

    /**
     * Rotative automatic ADIF backup (Log4OM v2 pattern, keeps latest 7 snapshots).
     */
    suspend fun writeRotativeAdifBackup(maxKeep: Int = 7): File? {
        val all = dao.getAllQsos().map { it.toDomain() }
        if (all.isEmpty()) return null
        if (!backupDir.exists()) backupDir.mkdirs()
        val fmt = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val outFile = File(backupDir, "omnishack_backup_${fmt.format(Date())}.adi")
        outFile.writeText(AdifCodec.exportAdif(all), Charsets.UTF_8)

        val existing = backupDir.listFiles { f -> f.name.startsWith("omnishack_backup_") && f.name.endsWith(".adi") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
        existing.drop(maxKeep).forEach { it.delete() }
        return outFile
    }

    companion object {
        fun open(context: Context): LogbookRepository {
            val db = OmniShackDatabase.getInstance(context)
            return LogbookRepository(db.dao(), File(context.filesDir, "adif_backups"))
        }
    }
}
