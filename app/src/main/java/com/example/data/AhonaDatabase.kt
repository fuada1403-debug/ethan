package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "transcript_messages")
data class TranscriptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val isUser: Boolean,
    val text: String,
    val actionTag: String,
    val languageCode: String,
    val timestampMs: Long
)

@Dao
interface TranscriptDao {
    @Query("SELECT * FROM transcript_messages ORDER BY timestampMs ASC, id ASC LIMIT 200")
    fun observeRecent(): Flow<List<TranscriptEntity>>

    @Insert
    suspend fun insert(entity: TranscriptEntity)

    @Query("DELETE FROM transcript_messages")
    suspend fun clearAll()
}

@Database(entities = [TranscriptEntity::class], version = 1, exportSchema = false)
abstract class AhonaDatabase : RoomDatabase() {
    abstract fun transcriptDao(): TranscriptDao

    companion object {
        @Volatile
        private var instance: AhonaDatabase? = null

        fun getInstance(context: Context): AhonaDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AhonaDatabase::class.java,
                    "ahona_local.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
