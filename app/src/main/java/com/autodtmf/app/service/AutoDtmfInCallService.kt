package com.autodtmf.app.service

import android.telecom.Call
import android.telecom.InCallService
import android.telecom.VideoProfile
import com.autodtmf.app.data.AutoDtmfConfig
import com.autodtmf.app.data.ConfigRepository
import com.autodtmf.app.data.LogLevel
import com.autodtmf.app.data.LogRepository
import com.autodtmf.app.util.PhoneNumberMatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AutoDtmfInCallService : InCallService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val activeJobs = mutableMapOf<Call, Job>()
    private val callCallbacks = mutableMapOf<Call, Call.Callback>()

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        val config = ConfigRepository.get(this)
        val rawNumber = call.details?.handle?.schemeSpecificPart.orEmpty()
        val direction = call.details?.callDirection
        val isIncoming = direction == Call.Details.DIRECTION_INCOMING ||
            call.details?.state == Call.STATE_RINGING

        if (!isIncoming) {
            return
        }

        if (!config.enabled) {
            LogRepository.append(this, LogLevel.INFO, "来电 $rawNumber（总开关已关闭，忽略）")
            return
        }

        val matched = PhoneNumberMatcher.matchesAnyPrefix(rawNumber, config.numberPrefixes)
        if (!matched) {
            LogRepository.append(this, LogLevel.INFO, "来电 $rawNumber（未命中前缀 ${config.numberPrefixes}）")
            return
        }

        LogRepository.append(this, LogLevel.SUCCESS, "命中来电 $rawNumber，准备自动接听")
        handleMatchedCall(call, rawNumber, config)
    }

    private fun handleMatchedCall(call: Call, rawNumber: String, config: AutoDtmfConfig) {
        var dtmfTriggered = false

        val callback = object : Call.Callback() {
            override fun onStateChanged(call: Call, state: Int) {
                when (state) {
                    Call.STATE_ACTIVE -> {
                        if (!dtmfTriggered) {
                            dtmfTriggered = true
                            LogRepository.append(
                                this@AutoDtmfInCallService,
                                LogLevel.INFO,
                                "通话已接通 ($rawNumber)，等待 ${config.dtmfDelayMs}ms 后发送按键"
                            )
                            startDtmfSequence(call, rawNumber, config)
                        }
                    }

                    Call.STATE_DISCONNECTED -> {
                        LogRepository.append(
                            this@AutoDtmfInCallService,
                            LogLevel.INFO,
                            "通话已结束 ($rawNumber)"
                        )
                        cleanupCall(call)
                    }
                }
            }
        }

        callCallbacks[call] = callback
        call.registerCallback(callback)

        if (call.details?.state == Call.STATE_ACTIVE) {
            dtmfTriggered = true
            startDtmfSequence(call, rawNumber, config)
            return
        }

        activeJobs[call] = serviceScope.launch {
            if (config.answerDelayMs > 0) {
                delay(config.answerDelayMs)
            }
            if (call.details?.state == Call.STATE_RINGING) {
                runCatching {
                    call.answer(VideoProfile.STATE_AUDIO_ONLY)
                    LogRepository.append(
                        this@AutoDtmfInCallService,
                        LogLevel.SUCCESS,
                        "已调用自动接听 ($rawNumber)"
                    )
                }.onFailure { err ->
                    LogRepository.append(
                        this@AutoDtmfInCallService,
                        LogLevel.ERROR,
                        "自动接听失败: ${err.message}"
                    )
                }
            }
        }
    }

    private fun startDtmfSequence(call: Call, rawNumber: String, config: AutoDtmfConfig) {
        activeJobs[call]?.cancel()
        activeJobs[call] = serviceScope.launch {
            if (config.dtmfDelayMs > 0) {
                delay(config.dtmfDelayMs)
            }

            if (call.details?.state != Call.STATE_ACTIVE) {
                LogRepository.append(
                    this@AutoDtmfInCallService,
                    LogLevel.WARN,
                    "发键前通话已非接通状态 ($rawNumber)，中止发键"
                )
                return@launch
            }

            val validDigits = config.dtmfDigits
                .uppercase()
                .filter { it in '0'..'9' || it == '*' || it == '#' || it in 'A'..'D' }

            if (validDigits.isEmpty()) {
                LogRepository.append(
                    this@AutoDtmfInCallService,
                    LogLevel.WARN,
                    "未配置有效 DTMF 按键，跳过发键"
                )
                return@launch
            }

            for ((index, digit) in validDigits.withIndex()) {
                if (call.details?.state != Call.STATE_ACTIVE) break

                runCatching {
                    call.playDtmfTone(digit)
                    delay(config.toneDurationMs.coerceIn(100L, 2000L))
                    call.stopDtmfTone()
                    LogRepository.append(
                        this@AutoDtmfInCallService,
                        LogLevel.SUCCESS,
                        "已发送 DTMF 按键 '$digit' (时长 ${config.toneDurationMs}ms)"
                    )
                }.onFailure { err ->
                    LogRepository.append(
                        this@AutoDtmfInCallService,
                        LogLevel.ERROR,
                        "发送 DTMF '$digit' 失败: ${err.message}"
                    )
                }

                if (index < validDigits.lastIndex && config.interDigitPauseMs > 0) {
                    delay(config.interDigitPauseMs)
                }
            }

            if (config.autoHangup && call.details?.state == Call.STATE_ACTIVE) {
                if (config.hangupDelayMs > 0) {
                    delay(config.hangupDelayMs)
                }
                if (call.details?.state == Call.STATE_ACTIVE) {
                    runCatching {
                        call.disconnect()
                        LogRepository.append(
                            this@AutoDtmfInCallService,
                            LogLevel.INFO,
                            "已自动挂断 ($rawNumber)"
                        )
                    }.onFailure { err ->
                        LogRepository.append(
                            this@AutoDtmfInCallService,
                            LogLevel.ERROR,
                            "自动挂断失败: ${err.message}"
                        )
                    }
                }
            }
        }
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        cleanupCall(call)
    }

    private fun cleanupCall(call: Call) {
        activeJobs.remove(call)?.cancel()
        callCallbacks.remove(call)?.let { cb ->
            runCatching { call.unregisterCallback(cb) }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        callCallbacks.forEach { (call, cb) ->
            runCatching { call.unregisterCallback(cb) }
        }
        callCallbacks.clear()
        serviceScope.cancel()
    }
}
