package com.autodtmf.app.service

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
        var sentDigits: String = ""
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
                            LogRepository.append(
                                this@AutoDtmfInCallService,
                                LogLevel.INFO,
                                "通话已接通 ($rawNumber)，等待 ${config.dtmfDelayMs}ms 后发送按键"
                            )
                            val waitText = if (config.dtmfDelayMs > 0) {
                                "${CallNotificationHelper.formatDelay(config.dtmfDelayMs)} 后发送按键「${config.dtmfDigits}」"
                            } else {
                                "准备发送按键「${config.dtmfDigits}」"
                            }
                            notifyStage(
                                session = session,
                                title = "AutoDTMF · 等待发送按键",
                                content = "已接通 ${session.displayNumber}，$waitText",
                                ongoing = true
                            )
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
            notifyStage(
                session = session,
                title = "AutoDTMF · 等待发送按键",
                content = "已接通 ${session.displayNumber}，准备发送按键「${config.dtmfDigits}」",
                ongoing = true
            )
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
                    LogRepository.append(
                        this@AutoDtmfInCallService,
                        LogLevel.SUCCESS,
                        "已调用自动接听 ($rawNumber)"
                    )
                    notifyStage(
                        session = session,
                        title = "AutoDTMF · 已自动接听",
                        content = "已接听 ${session.displayNumber}，等待接通后发送按键「${config.dtmfDigits}」",
                        ongoing = true
                    )
                }.onFailure { err ->
                    session.stage = CallStage.FAILED
                    LogRepository.append(
                        this@AutoDtmfInCallService,
                        LogLevel.ERROR,
                        "自动接听失败: ${err.message}"
                    )
                    notifyStage(
                        session = session,
                        title = "AutoDTMF · 自动接听失败",
                        content = "${session.displayNumber} · ${err.message ?: "未知错误"}",
                        ongoing = false
                    )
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
                notifyStage(
                    session = session,
                    title = "AutoDTMF · 处理已中止",
                    content = "${session.displayNumber} · 发键前通话已结束",
                    ongoing = false
                )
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
                notifyStage(
                    session = session,
                    title = "AutoDTMF · 跳过发键",
                    content = "${session.displayNumber} · 未配置有效 DTMF 按键",
                    ongoing = false
                )
                return@launch
            }

            session.stage = CallStage.SENDING_DTMF
            notifyStage(
                session = session,
                title = "AutoDTMF · 正在发送按键",
                content = "正在向 ${session.displayNumber} 发送按键「$validDigits」…",
                ongoing = true
            )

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
                notifyStage(
                    session = session,
                    title = "AutoDTMF · 发送按键失败",
                    content = "${session.displayNumber} · 按键「$validDigits」发送失败",
                    ongoing = false
                )
                return@launch
            }

            if (call.details?.state != Call.STATE_ACTIVE) {
                if (session.sentDigits.length == validDigits.length) {
                    session.stage = CallStage.COMPLETED
                    notifyStage(
                        session = session,
                        title = "AutoDTMF · 已自动处理",
                        content = "${session.displayNumber} · 已发送按键「${session.sentDigits}」，通话已结束",
                        ongoing = false
                    )
                } else {
                    session.stage = CallStage.FAILED
                    notifyStage(
                        session = session,
                        title = "AutoDTMF · 处理已中止",
                        content = "${session.displayNumber} · 已发送「${session.sentDigits}」，通话提前结束",
                        ongoing = false
                    )
                }
                return@launch
            }

            session.stage = CallStage.DTMF_DONE

            if (config.autoHangup) {
                val hangupWaitText = if (config.hangupDelayMs > 0) {
                    "${CallNotificationHelper.formatDelay(config.hangupDelayMs)} 后自动挂断"
                } else {
                    "即将自动挂断"
                }
                notifyStage(
                    session = session,
                    title = "AutoDTMF · 按键已发送",
                    content = "已向 ${session.displayNumber} 发送「${session.sentDigits}」，$hangupWaitText",
                    ongoing = true
                )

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
                        notifyStage(
                            session = session,
                            title = "AutoDTMF · 已自动处理",
                            content = "${session.displayNumber} · 已发送按键「${session.sentDigits}」并自动挂断",
                            ongoing = false
                        )
                    }.onFailure { err ->
                        session.stage = CallStage.FAILED
                        LogRepository.append(
                            this@AutoDtmfInCallService,
                            LogLevel.ERROR,
                            "自动挂断失败: ${err.message}"
                        )
                        notifyStage(
                            session = session,
                            title = "AutoDTMF · 自动挂断失败",
                            content = "${session.displayNumber} · 已发送按键「${session.sentDigits}」，挂断失败: ${err.message}",
                            ongoing = false
                        )
                    }
                }
            } else {
                session.stage = CallStage.COMPLETED
                notifyStage(
                    session = session,
                    title = "AutoDTMF · 按键已发送",
                    content = "${session.displayNumber} · 已发送按键「${session.sentDigits}」（保持通话）",
                    ongoing = false
                )
            }
        }
    }

    private fun finalizeSessionOnDisconnect(session: CallSession) {
        when (session.stage) {
            CallStage.DTMF_DONE -> {
                session.stage = CallStage.COMPLETED
                notifyStage(
                    session = session,
                    title = "AutoDTMF · 已自动处理",
                    content = "${session.displayNumber} · 已发送按键「${session.sentDigits}」，通话已结束",
                    ongoing = false
                )
            }

            CallStage.ANSWERED, CallStage.SENDING_DTMF -> {
                session.stage = CallStage.FAILED
                val partial = if (session.sentDigits.isNotEmpty()) {
                    "已发送「${session.sentDigits}」，"
                } else {
                    ""
                }
                notifyStage(
                    session = session,
                    title = "AutoDTMF · 处理已中止",
                    content = "${session.displayNumber} · ${partial}发键完成前通话已结束",
                    ongoing = false
                )
            }

            CallStage.RINGING, CallStage.COMPLETED, CallStage.FAILED -> Unit
        }
    }

    private fun notifyStage(
        session: CallSession,
        title: String,
        content: String,
        ongoing: Boolean
    ) {
        if (!session.config.showNotification) return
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

    private fun cleanupCall(call: Call) {
        activeJobs.remove(call)?.cancel()
        callCallbacks.remove(call)?.let { cb ->
            runCatching { call.unregisterCallback(cb) }
        }
        callSessions.remove(call)
    }

    override fun onDestroy() {
        super.onDestroy()
        callSessions.values.forEach { finalizeSessionOnDisconnect(it) }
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
