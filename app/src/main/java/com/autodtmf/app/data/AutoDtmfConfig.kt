package com.autodtmf.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AutoDtmfConfig(
    val enabled: Boolean = true,
    val numberPrefixes: String = "0213834",
    val answerDelayMs: Long = 0L,
    val muteOnAnswer: Boolean = true,
    val dtmfDelayMs: Long = 3500L,
    val dtmfDigits: String = "1",
    val toneDurationMs: Long = 400L,
    val interDigitPauseMs: Long = 1500L,
    val autoHangup: Boolean = true,
    val hangupDelayMs: Long = 3000L
)

object ConfigRepository {
    private const val PREFS_NAME = "autodtmf_config"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_PREFIXES = "number_prefixes"
    private const val KEY_ANSWER_DELAY = "answer_delay_ms"
    private const val KEY_MUTE_ON_ANSWER = "mute_on_answer"
    private const val KEY_DTMF_DELAY = "dtmf_delay_ms"
    private const val KEY_DTMF_DIGITS = "dtmf_digits"
    private const val KEY_TONE_DURATION = "tone_duration_ms"
    private const val KEY_INTER_DIGIT_PAUSE = "inter_digit_pause_ms"
    private const val KEY_AUTO_HANGUP = "auto_hangup"
    private const val KEY_HANGUP_DELAY = "hangup_delay_ms"

    private val _config = MutableStateFlow(AutoDtmfConfig())
    val config: StateFlow<AutoDtmfConfig> = _config.asStateFlow()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            _config.value = AutoDtmfConfig(
                enabled = prefs.getBoolean(KEY_ENABLED, true),
                numberPrefixes = prefs.getString(KEY_PREFIXES, "0213834") ?: "0213834",
                answerDelayMs = prefs.getLong(KEY_ANSWER_DELAY, 0L),
                muteOnAnswer = prefs.getBoolean(KEY_MUTE_ON_ANSWER, true),
                dtmfDelayMs = prefs.getLong(KEY_DTMF_DELAY, 3500L),
                dtmfDigits = prefs.getString(KEY_DTMF_DIGITS, "1") ?: "1",
                toneDurationMs = prefs.getLong(KEY_TONE_DURATION, 400L),
                interDigitPauseMs = prefs.getLong(KEY_INTER_DIGIT_PAUSE, 1500L),
                autoHangup = prefs.getBoolean(KEY_AUTO_HANGUP, true),
                hangupDelayMs = prefs.getLong(KEY_HANGUP_DELAY, 3000L)
            )
            initialized = true
        }
    }

    fun get(context: Context): AutoDtmfConfig {
        init(context)
        return _config.value
    }

    fun save(context: Context, newConfig: AutoDtmfConfig) {
        init(context)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_ENABLED, newConfig.enabled)
            .putString(KEY_PREFIXES, newConfig.numberPrefixes)
            .putLong(KEY_ANSWER_DELAY, newConfig.answerDelayMs)
            .putBoolean(KEY_MUTE_ON_ANSWER, newConfig.muteOnAnswer)
            .putLong(KEY_DTMF_DELAY, newConfig.dtmfDelayMs)
            .putString(KEY_DTMF_DIGITS, newConfig.dtmfDigits)
            .putLong(KEY_TONE_DURATION, newConfig.toneDurationMs)
            .putLong(KEY_INTER_DIGIT_PAUSE, newConfig.interDigitPauseMs)
            .putBoolean(KEY_AUTO_HANGUP, newConfig.autoHangup)
            .putLong(KEY_HANGUP_DELAY, newConfig.hangupDelayMs)
            .apply()
        _config.value = newConfig
    }
}
