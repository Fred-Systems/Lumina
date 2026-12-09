package com.lumina.launcher.data

import androidx.room.*
import com.lumina.launcher.model.ChatMessage
import com.lumina.launcher.model.ChatThread
import com.lumina.launcher.model.GestureType
import com.lumina.launcher.model.ShortcutAction

@Entity(tableName = "hidden_apps")
data class HiddenAppEntity(
    @PrimaryKey val packageName: String,
    val label: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Dao
interface HiddenAppDao {
    @Query("SELECT * FROM hidden_apps") suspend fun all(): List<HiddenAppEntity>
    @Query("SELECT * FROM hidden_apps") fun flow(): kotlinx.coroutines.flow.Flow<List<HiddenAppEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun add(app: HiddenAppEntity)
    @Query("DELETE FROM hidden_apps WHERE packageName = :pkg") suspend fun remove(pkg: String)
    @Query("DELETE FROM hidden_apps") suspend fun clear()
}

@Entity(tableName = "app_meta")
data class AppMetaEntity(
    @PrimaryKey val packageName: String,
    val customLabel: String? = null,
    val customIconUri: String? = null,
    val category: String = "Other",
    val shape: String = "ROUNDED_SQUARE",
    val favorite: Boolean = false,
    val usageCount: Int = 0,
    val lastUsed: Long = 0L,
    val sortOrder: Int = 0,
    val lockedShortcutAllowed: Boolean = false
)

@Dao
interface AppMetaDao {
    @Query("SELECT * FROM app_meta") fun flow(): kotlinx.coroutines.flow.Flow<List<AppMetaEntity>>
    @Query("SELECT * FROM app_meta WHERE packageName = :pkg") suspend fun get(pkg: String): AppMetaEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(meta: AppMetaEntity)
    @Query("UPDATE app_meta SET customLabel = :label WHERE packageName = :pkg")
    suspend fun rename(pkg: String, label: String)
    @Query("UPDATE app_meta SET category = :category WHERE packageName = :pkg")
    suspend fun setCategory(pkg: String, category: String)
    @Query("UPDATE app_meta SET favorite = :fav WHERE packageName = :pkg")
    suspend fun setFavorite(pkg: String, fav: Boolean)
    @Query("UPDATE app_meta SET usageCount = usageCount + 1, lastUsed = :now WHERE packageName = :pkg")
    suspend fun recordUse(pkg: String, now: Long)
}

@Entity(tableName = "shortcuts")
data class ShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val gesture: String,
    val keys: String = "",
    val enabled: Boolean = true,
    val allowLockedApps: Boolean = false
)

@Dao
interface ShortcutDao {
    @Query("SELECT * FROM shortcuts") fun flow(): kotlinx.coroutines.flow.Flow<List<ShortcutEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun add(shortcut: ShortcutEntity)
    @Query("DELETE FROM shortcuts WHERE id = :id") suspend fun remove(id: Long)
    @Query("UPDATE shortcuts SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)
}

@Entity(tableName = "chat_threads")
data class ChatThreadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val saved: Boolean = false,
    val systemPrompt: String = ""
) {
    fun toModel() = ChatThread(id, title, createdAt, updatedAt, saved, systemPrompt)
}

fun ChatThread.toEntity() = ChatThreadEntity(id, title, createdAt, updatedAt, saved, systemPrompt)

@Entity(tableName = "messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val threadId: Long = 0,
    val role: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val attachmentUri: String? = null
) {
    fun toModel() = ChatMessage(id, threadId, role, content, timestamp, attachmentUri)
}

fun ChatMessage.toEntity() = ChatMessageEntity(id, threadId, role, content, timestamp, attachmentUri)

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_threads ORDER BY updatedAt DESC") fun threads(): kotlinx.coroutines.flow.Flow<List<ChatThreadEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveThread(thread: ChatThreadEntity): Long
    @Query("UPDATE chat_threads SET saved = :saved WHERE id = :id") suspend fun setSaved(id: Long, saved: Boolean)
    @Query("DELETE FROM chat_threads WHERE id = :id") suspend fun deleteThread(id: Long)

    @Query("SELECT * FROM messages WHERE threadId = :threadId ORDER BY timestamp ASC")
    fun messages(threadId: Long): kotlinx.coroutines.flow.Flow<List<ChatMessageEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun addMessage(msg: ChatMessageEntity)
    @Query("DELETE FROM messages WHERE threadId = :threadId") suspend fun clearThread(threadId: Long)
}

@Entity(tableName = "usage_events")
data class UsageEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val start: Long,
    val end: Long,
    val durationMillis: Long
)

@Dao
interface UsageDao {
    @Query("SELECT * FROM usage_events WHERE start >= :from ORDER BY start DESC")
    suspend fun eventsSince(from: Long): List<UsageEventEntity>
    @Query("SELECT packageName, SUM(durationMillis) as total FROM usage_events WHERE start >= :from GROUP BY packageName ORDER BY total DESC")
    suspend fun totalsSince(from: Long): List<PackageTotal>
    @Insert suspend fun add(event: UsageEventEntity)
    @Query("DELETE FROM usage_events WHERE start < :before") suspend fun prune(before: Long)
}

data class PackageTotal(val packageName: String, val total: Long)

@Entity(tableName = "widgets")
data class WidgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val type: String,
    val page: Int = 0,
    val x: Int = 0,
    val y: Int = 0,
    val widthCells: Int = 2,
    val heightCells: Int = 2,
    val config: String = "{}"
)

@Dao
interface WidgetDao {
    @Query("SELECT * FROM widgets ORDER BY page, y, x") fun flow(): kotlinx.coroutines.flow.Flow<List<WidgetEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun add(widget: WidgetEntity)
    @Query("DELETE FROM widgets WHERE id = :id") suspend fun remove(id: Int)
    @Query("UPDATE widgets SET x = :x, y = :y, widthCells = :w, heightCells = :h WHERE id = :id")
    suspend fun updateGeometry(id: Int, x: Int, y: Int, w: Int, h: Int)
}

@Database(
    entities = [HiddenAppEntity::class, AppMetaEntity::class, ShortcutEntity::class,
        ChatThreadEntity::class, ChatMessageEntity::class, UsageEventEntity::class, WidgetEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class LuminaDatabase : RoomDatabase() {
    abstract fun hiddenApps(): HiddenAppDao
    abstract fun appMeta(): AppMetaDao
    abstract fun shortcuts(): ShortcutDao
    abstract fun chats(): ChatDao
    abstract fun usage(): UsageDao
    abstract fun widgets(): WidgetDao

    companion object {
        @Volatile private var INSTANCE: LuminaDatabase? = null
        fun get(context: android.content.Context): LuminaDatabase =
            INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(context.applicationContext, LuminaDatabase::class.java, "lumina.db")
                    .build().also { INSTANCE = it }
            }
    }
}

class Converters {
    @TypeConverter fun fromStringMap(value: String): Map<String, String> =
        runCatching {
            org.json.JSONObject(value).let { json ->
                json.keys().asSequence().associateWith { json.getString(it) }
            }
        }.getOrDefault(emptyMap())

    @TypeConverter fun toStringMap(value: Map<String, String>): String =
        org.json.JSONObject(value).toString()
}
