package com.autodtmf.app.service

import android.media.AudioManager
import android.telecom.Call
import android.telecom.InCallService
import android.telecom.VideoProfile
import com.autodtmf.app.data.AutoDtmfConfig
import com.autodtmf.app.data.ConfigRepository
import com.autodtmf.app.data.LogLevel
import com.autodtmf.app.data.LogRepository
import com.autodtmf.app.util.CallNotificationHelper
import com.autodtmf.app.util.PhoneNumberMatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AutoDtmfInCallService : InCallService() {

    private enum class CallStage {
        RINGING,
        ANSWERED,
        SENDING_DTMF,
        DTMF_DONE,
        COMPLETED,
        FAILED
    }

    private class CallSession(
        val rawNumber: String,
        val config: AutoDtmfConfig,
        val notificationId: Int,
        var stage: CallStage = CallStage.RINGING,
        var sentDigits: String = "",
        var ongoingNotified: Boolean = false,
        var audioMutedApplied: Boolean = false,
        var previousMicMuted: Boolean? = null,
        var previousVoiceVolume: Int? = null
    ) {
        val displayNumber: String
            get() = rawNumber.ifBlank { "未知号码" }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val activeJobs = mutableMapOf<Call, Job>()
    private val callCallbacks = mutableMapOf<Call, Call.Callback>()
    private val callSessions = mutableMapOf<Call, CallSession>()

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
        val session = CallSession(
            rawNumber = rawNumber,
            config = config,
            notificationId = CallNotificationHelper.nextNotificationId()
        )
        callSessions[call] = session
        handleMatchedCall(call, session)
    }

    private fun handleMatchedCall(call: Call, session: CallSession) {
        val rawNumber = session.rawNumber
        val config = session.config
        var dtmfTriggered = false

        val callback = object : Call.Callback() {
            override fun onStateChanged(call: Call, state: Int) {
                when (state) {
                    Call.STATE_ACTIVE -> {
                        if (!dtmfTriggered) {
                            dtmfTriggered = true
                            session.stage = CallStage.ANSWERED
                            applyMuteIfNeeded(session)
                            LogRepository.append(
                                this@AutoDtmfInCallService,
                                LogLevel.INFO,
                                "通话已接通 ($rawNumber)，等待 ${config.dtmfDelayMs}ms 后发送按键"
                            )
                            notifyOngoingOnce(session)
                            startDtmfSequence(call, session)
                        }
                    }

                    Call.STATE_DISCONNECTED -> {
                        LogRepository.append(
                            this@AutoDtmfInCallService,
                            LogLevel.INFO,
                            "通话已结束 ($rawNumber)"
                        )
                        finalizeSessionOnDisconnect(session)
                        cleanupCall(call)
                    }
                }
            }
        }

        callCallbacks[call] = callback
        call.registerCallback(callback)

        if (call.details?.state == Call.STATE_ACTIVE) {
            dtmfTriggered = true
            session.stage = CallStage.ANSWERED
            applyMuteIfNeeded(session)
            notifyOngoingOnce(session)
            startDtmfSequence(call, session)
            return
        }

        activeJobs[call] = serviceScope.launch {
            if (config.answerDelayMs > 0) {
                delay(config.answerDelayMs)
            }
            if (call.details?.state == Call.STATE_RINGING) {
                runCatching {
                    call.answer(VideoProfile.STATE_AUDIO_ONLY)
                    session.stage = CallStage.ANSWERED
                    applyMuteIfNeeded(session)
                    LogRepository.append(
                        this@AutoDtmfInCallService,
                        LogLevel.SUCCESS,
                        "已调用自动接听 ($rawNumber)"
                    )
                    notifyOngoingOnce(session)
                }.onFailure { err ->
                    session.stage = CallStage.FAILED
                    LogRepository.append(
                        this@AutoDtmfInCallService,
                        LogLevel.ERROR,
                        "自动接听失败: ${err.message}"
                    )
                    notifyFailure(session, "接听失败")
                }
            }
        }
    }

    private fun startDtmfSequence(call: Call, session: CallSession) {
        val rawNumber = session.rawNumber
        val config = session.config

        activeJobs[call]?.cancel()
        activeJobs[call] = serviceScope.launch {
            if (config.dtmfDelayMs > 0) {
                delay(config.dtmfDelayMs)
            }

            if (call.details?.state != Call.STATE_ACTIVE) {
                session.stage = CallStage.FAILED
                LogRepository.append(
                    this@AutoDtmfInCallService,
                    LogLevel.WARN,
                    "发键前通话已非接通状态 ($rawNumber)，中止发键"
                )
                notifyFailure(session, "通话提前结束")
                return@launch
            }

            val validDigits = config.dtmfDigits
                .uppercase()
                .filter { it in '0'..'9' || it == '*' || it == '#' || it in 'A'..'D' }

            if (validDigits.isEmpty()) {
                session.stage = CallStage.FAILED
                LogRepository.append(
                    this@AutoDtmfInCallService,
                    LogLevel.WARN,
                    "未配置有效 DTMF 按键，跳过发键"
                )
                notifyFailure(session, "未配置按键")
                return@launch
            }

            session.stage = CallStage.SENDING_DTMF

            val sentBuilder = StringBuilder()
            for ((index, digit) in validDigits.withIndex()) {
                if (call.details?.state != Call.STATE_ACTIVE) break

                runCatching {
                    call.playDtmfTone(digit)
                    delay(config.toneDurationMs.coerceIn(100L, 2000L))
                    call.stopDtmfTone()
                    sentBuilder.append(digit)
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

            session.sentDigits = sentBuilder.toString()

            if (session.sentDigits.isEmpty()) {
                session.stage = CallStage.FAILED
                notifyFailure(session, "按键失败")
                return@launch
            }

            if (call.details?.state != Call.STATE_ACTIVE) {
                if (session.sentDigits.length == validDigits.length) {
                    session.stage = CallStage.COMPLETED
                    notifySuccess(session)
                } else {
                    session.stage = CallStage.FAILED
                    notifyFailure(session, "通话提前结束")
                }
                return@launch
            }

            session.stage = CallStage.DTMF_DONE

            if (config.autoHangup) {
                if (config.hangupDelayMs > 0) {
                    delay(config.hangupDelayMs)
                }
                if (call.details?.state == Call.STATE_ACTIVE) {
                    runCatching {
                        call.disconnect()
                        session.stage = CallStage.COMPLETED
                        LogRepository.append(
                            this@AutoDtmfInCallService,
                            LogLevel.INFO,
                            "已自动挂断 ($rawNumber)"
                        )
                        notifySuccess(session)
                    }.onFailure { err ->
                        session.stage = CallStage.FAILED
                        LogRepository.append(
                            this@AutoDtmfInCallService,
                            LogLevel.ERROR,
                            "自动挂断失败: ${err.message}"
                        )
                        notifyFailure(session, "挂断失败")
                    }
                }
            } else {
                session.stage = CallStage.COMPLETED
                notifySuccess(session)
            }
        }
    }

    private fun finalizeSessionOnDisconnect(session: CallSession) {
        when (session.stage) {
            CallStage.DTMF_DONE -> {
                session.stage = CallStage.COMPLETED
                notifySuccess(session)
            }

            CallStage.ANSWERED, CallStage.SENDING_DTMF -> {
                session.stage = CallStage.FAILED
                notifyFailure(session, "通话提前结束")
            }

            CallStage.RINGING, CallStage.COMPLETED, CallStage.FAILED -> Unit
        }
    }

    private fun notifyOngoingOnce(session: CallSession) {
        if (session.ongoingNotified) return
        session.ongoingNotified = true
        notifyStage(
            session = session,
            title = "正在自动应答",
            content = session.displayNumber,
            ongoing = true
        )
    }

    private fun notifySuccess(session: CallSession) {
        notifyStage(
            session = session,
            title = "已自动应答",
            content = "${session.displayNumber} · 已按 ${session.sentDigits}",
            ongoing = false
        )
    }

    private fun notifyFailure(session: CallSession, reason: String) {
        notifyStage(
            session = session,
            title = "自动应答失败",
            content = "${session.displayNumber} · $reason",
            ongoing = false
        )
    }

    private fun notifyStage(
        session: CallSession,
        title: String,
        content: String,
        ongoing: Boolean
    ) {
        CallNotificationHelper.updateStage(
            context = this,
            notificationId = session.notificationId,
            title = title,
            content = content,
            ongoing = ongoing
        )
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        callSessions[call]?.let { finalizeSessionOnDisconnect(it) }
        cleanupCall(call)
    }

    private fun applyMuteIfNeeded(session: CallSession) {
        if (!session.config.muteOnAnswer) return
        val audioManager = getSystemService(AudioManager::class.java)
        if (!session.audioMutedApplied) {
            session.audioMutedApplied = true
            @Suppress("DEPRECATION")
            session.previousMicMuted = callAudioState?.isMuted ?: audioManager?.isMicrophoneMute ?: false
            session.previousVoiceVolume = runCatching {
                audioManager?.getStreamVolume(AudioManager.STREAM_VOICE_CALL)
            }.getOrNull()
        }
        runCatching { setMuted(true) }
        if (audioManager != null) {
            runCatching {
                val minVol = audioManager.getStreamMinVolume(AudioManager.STREAM_VOICE_CALL)
                val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_VOICE_CALL)
                if (currentVol > minVol) {
                    audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, minVol, 0)
                }
            }
        }
    }

    private fun restoreAudioIfNeeded(session: CallSession) {
        if (!session.audioMutedApplied) return
        session.audioMutedApplied = false
        val hasOtherMutedSession = callSessions.values.any { it !== session && it.audioMutedApplied }
        if (hasOtherMutedSession) return

        runCatching { setMuted(session.previousMicMuted ?: false) }
        val prevVol = session.previousVoiceVolume
        if (prevVol != null) {
            runCatching {
                getSystemService(AudioManager::class.java)
                    ?.setStreamVolume(AudioManager.STREAM_VOICE_CALL, prevVol, 0)
            }
        }
    }

    private fun cleanupCall(call: Call) {
        activeJobs.remove(call)?.cancel()
        callCallbacks.remove(call)?.let { cb ->
            runCatching { call.unregisterCallback(cb) }
        }
        callSessions.remove(call)?.let { restoreAudioIfNeeded(it) }
    }

    override fun onDestroy() {
        super.onDestroy()
        callSessions.values.forEach {
            finalizeSessionOnDisconnect(it)
            restoreAudioIfNeeded(it)
        }
        callSessions.clear()
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        callCallbacks.forEach { (call, cb) ->
            runCatching { call.unregisterCallback(cb) }
        }
        callCallbacks.clear()
        serviceScope.cancel()
    }
}
