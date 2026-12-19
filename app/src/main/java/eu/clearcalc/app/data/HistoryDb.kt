package eu.clearcalc.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import eu.clearcalc.app.core.VatMode
import kotlinx.coroutines.flow.Flow

/**
 * One finished calculation, always stored with "." as the decimal point so it survives a change of language.
 * [carryText] and [carryValue] hold the exact value behind a rounded first number (see core/Calculator.kt).
 */
@Entity(tableName = "history")
data class HistoryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val expression: String,
    val result: String,
    val vatRate: String? = null,
    val vatMode: VatMode? = null,
    val carryText: String? = null,
    val carryValue: String? = null,
)

@Dao
abstract class HistoryDao {
    @Query("SELECT * FROM history ORDER BY id DESC")
    abstract fun newestFirst(): Flow<List<HistoryEntry>>

    @Insert
    abstract suspend fun insert(entry: HistoryEntry)

    @Query("DELETE FROM history WHERE id NOT IN (SELECT id FROM history ORDER BY id DESC LIMIT :keep)")
    abstract suspend fun trim(keep: Int)

    @Query("DELETE FROM history")
    abstract suspend fun clear()

    @Transaction
    open suspend fun add(entry: HistoryEntry) {
        insert(entry)
        trim(MAX_ENTRIES)
    }

    companion object {
        const val MAX_ENTRIES = 500
    }
}

@Database(entities = [HistoryEntry::class], version = 1, exportSchema = false)
abstract class HistoryDb : RoomDatabase() {
    abstract fun history(): HistoryDao

    companion object {
        @Volatile private var instance: HistoryDb? = null

        fun get(context: Context): HistoryDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, HistoryDb::class.java, "history.db")
                .build().also { instance = it }
        }
    }
}
