package com.autodtmf.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LogLevel {
    INFO,
    SUCCESS,
    WARN,
    ERROR
}

data class CallLogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val message: String
)

object LogRepository {
    private const val PREFS_NAME = "autodtmf_logs"
    private const val KEY_LOGS = "entries"
    private const val KEY_LAST_READ_ID = "last_read_id"
    private const val MAX_ENTRIES = 100
    private const val FIELD_SEP = "\u001F"
    private const val LINE_SEP = "\u001E"

    private val _logs = MutableStateFlow<List<CallLogEntry>>(emptyList())
    val logs: StateFlow<List<CallLogEntry>> = _logs.asStateFlow()

    private val _unreadCount = MutableStateFlow(0)
    val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    private var lastReadId: Long = 0L

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            lastReadId = prefs.getLong(KEY_LAST_READ_ID, 0L)
            val raw = prefs.getString(KEY_LOGS, "") ?: ""
            if (raw.isNotEmpty()) {
                val parsed = raw.split(LINE_SEP).mapNotNull { line ->
                    val parts = line.split(FIELD_SEP)
                    if (parts.size == 4) {
                        val id = parts[0].toLongOrNull() ?: return@mapNotNull null
                        val level = runCatching { LogLevel.valueOf(parts[2]) }.getOrDefault(LogLevel.INFO)
                        CallLogEntry(id = id, timestamp = parts[1], level = level, message = parts[3])
                    } else {
                        null
                    }
                }
                _logs.value = parsed
                _unreadCount.value = parsed.count { it.id > lastReadId }
            }
            initialized = true
        }
    }

    fun append(context: Context, level: LogLevel, message: String) {
        init(context)
        val sanitizedMessage = message.replace(FIELD_SEP, " ").replace(LINE_SEP, " ")
        synchronized(this) {
            val now = System.currentTimeMillis()
            val latestId = maxOf(lastReadId, _logs.value.firstOrNull()?.id ?: 0L)
            val id = maxOf(now, latestId + 1L)
            val timeText = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date(now))
            val entry = CallLogEntry(
                id = id,
                timestamp = timeText,
                level = level,
                message = sanitizedMessage
            )
            val updated = (listOf(entry) + _logs.value).take(MAX_ENTRIES)
            _logs.value = updated
            _unreadCount.value = updated.count { it.id > lastReadId }
            persist(context, updated)
        }
    }

    fun markAllRead(context: Context) {
        init(context)
        synchronized(this) {
            val latestId = maxOf(lastReadId, _logs.value.firstOrNull()?.id ?: 0L)
            if (latestId != lastReadId || _unreadCount.value != 0) {
                lastReadId = latestId
                _unreadCount.value = 0
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putLong(KEY_LAST_READ_ID, lastReadId)
                    .apply()
            }
        }
    }

    fun clear(context: Context) {
        init(context)
        synchronized(this) {
            _logs.value = emptyList()
            _unreadCount.value = 0
            persist(context, emptyList())
        }
    }

    private fun persist(context: Context, entries: List<CallLogEntry>) {
        val serialized = entries.joinToString(LINE_SEP) { entry ->
            listOf(entry.id.toString(), entry.timestamp, entry.level.name, entry.message)
                .joinToString(FIELD_SEP)
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LOGS, serialized)
            .apply()
    }
}
