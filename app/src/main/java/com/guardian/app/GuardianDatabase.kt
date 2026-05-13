package com.guardian.app

import androidx.room.*
import kotlinx.coroutines.flow.Flow

// ─── Entity ──────────────────────────────────────────────────────────────────

@Entity(tableName = "intruder_records")
data class IntruderRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "photo_path")
    val photoPath: String,

    /** Тип попытки: PASSWORD_FAIL, FACE_FAIL, PATTERN_FAIL, FINGERPRINT_FAIL */
    val trigger: String,

    /** Формат: "yyyyMMdd_HHmmss" */
    val timestamp: String,

    val latitude: Double?,
    val longitude: Double?,

    /** LOW / MEDIUM / HIGH */
    @ColumnInfo(name = "risk_level")
    val riskLevel: String = "MEDIUM",

    /** Просмотрено владельцем? */
    val reviewed: Boolean = false
)

// ─── DAO ─────────────────────────────────────────────────────────────────────

@Dao
interface IntruderDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(record: IntruderRecord): Long

    @Query("SELECT * FROM intruder_records ORDER BY id DESC")
    fun getAllFlow(): Flow<List<IntruderRecord>>

    @Query("SELECT * FROM intruder_records ORDER BY id DESC")
    fun getAll(): List<IntruderRecord>

    @Query("SELECT COUNT(*) FROM intruder_records WHERE timestamp LIKE :datePrefix || '%'")
    fun countToday(datePrefix: String): Int

    @Query("UPDATE intruder_records SET reviewed = 1 WHERE id = :id")
    fun markReviewed(id: Long)

    @Query("DELETE FROM intruder_records WHERE id = :id")
    fun delete(id: Long)

    /** Удалить записи старше N дней */
    @Query("DELETE FROM intruder_records WHERE id IN (SELECT id FROM intruder_records ORDER BY id ASC LIMIT :count)")
    fun deleteOldest(count: Int)
}

// ─── Database ─────────────────────────────────────────────────────────────────

@Database(entities = [IntruderRecord::class], version = 1, exportSchema = false)
abstract class GuardianDatabase : RoomDatabase() {

    abstract fun intruderDao(): IntruderDao

    companion object {
        @Volatile private var INSTANCE: GuardianDatabase? = null

        fun getInstance(context: android.content.Context): GuardianDatabase {
            return INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    GuardianDatabase::class.java,
                    "guardian_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
