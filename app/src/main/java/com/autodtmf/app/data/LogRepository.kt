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
    private const val MAX_ENTRIES = 100
    private const val FIELD_SEP = "\u001F"
    private const val LINE_SEP = "\u001E"

    private val _logs = MutableStateFlow<List<CallLogEntry>>(emptyList())
    val logs: StateFlow<List<CallLogEntry>> = _logs.asStateFlow()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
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
            }
            initialized = true
        }
    }

    fun append(context: Context, level: LogLevel, message: String) {
        init(context)
        val now = System.currentTimeMillis()
        val timeText = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date(now))
        val entry = CallLogEntry(
            id = now,
            timestamp = timeText,
            level = level,
            message = message.replace(FIELD_SEP, " ").replace(LINE_SEP, " ")
        )
        synchronized(this) {
            val updated = (listOf(entry) + _logs.value).take(MAX_ENTRIES)
            _logs.value = updated
            persist(context, updated)
        }
    }

    fun clear(context: Context) {
        init(context)
        synchronized(this) {
            _logs.value = emptyList()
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
