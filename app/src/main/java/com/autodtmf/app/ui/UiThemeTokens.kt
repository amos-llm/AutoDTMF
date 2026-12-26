package com.autodtmf.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.autodtmf.app.data.AutoDtmfConfig
import java.util.Locale

internal data class SemanticColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val error: Color,
    val errorContainer: Color
)

@Composable
internal fun rememberSemanticColors(): SemanticColors {
    val isDark = isSystemInDarkTheme()
    return remember(isDark) {
        if (isDark) {
            SemanticColors(
                success = Color(0xFF81C784),
                successContainer = Color(0xFF1B3B21),
                warning = Color(0xFFFFB74D),
                warningContainer = Color(0xFF3E2A11),
                error = Color(0xFFE57373),
                errorContainer = Color(0xFF421C1C)
            )
        } else {
            SemanticColors(
                success = Color(0xFF2E7D32),
                successContainer = Color(0xFFE8F5E9),
                warning = Color(0xFFE65100),
                warningContainer = Color(0xFFFFF3E0),
                error = Color(0xFFC62828),
                errorContainer = Color(0xFFFFEBEE)
            )
        }
    }
}

internal fun formatSeconds(ms: Long): String {
    return if (ms % 1000L == 0L) {
        "${ms / 1000L}s"
    } else {
        String.format(Locale.getDefault(), "%.1fs", ms / 1000.0)
    }
}

internal fun buildCompactRuleSubtitle(config: AutoDtmfConfig): String {
    val prefixPart = config.numberPrefixes.ifBlank { "未设置前缀" }
    val answerPart = buildString {
        if (config.answerDelayMs == 0L) append("立即") else append("${formatSeconds(config.answerDelayMs)} ")
        if (config.muteOnAnswer) append("静音")
        append("接听")
    }
    val dtmfPart = "${formatSeconds(config.dtmfDelayMs)} 按「${config.dtmfDigits}」"
    val hangupPart = if (config.autoHangup) " · ${formatSeconds(config.hangupDelayMs)} 挂断" else ""
    return "$prefixPart · $answerPart · $dtmfPart$hangupPart"
}
