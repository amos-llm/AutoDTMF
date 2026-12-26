package com.autodtmf.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.autodtmf.app.data.AutoDtmfConfig

internal data class RuleFormValues(
    val prefixesText: String,
    val answerDelayText: String,
    val muteOnAnswer: Boolean,
    val dtmfDelayText: String,
    val digitsText: String,
    val toneDurationText: String,
    val interDigitPauseText: String,
    val autoHangup: Boolean,
    val hangupDelayText: String
)

internal data class RuleFormValidation(
    val prefixesError: String?,
    val answerDelayError: String?,
    val dtmfDelayError: String?,
    val digitsError: String?,
    val toneDurationError: String?,
    val interDigitPauseError: String?,
    val hangupDelayError: String?,
    val parsedAnswerDelay: Long?,
    val parsedDtmfDelay: Long?,
    val parsedHangupDelay: Long?,
    val hasAdvancedTimingError: Boolean,
    val hasFormError: Boolean,
    val hasUnsavedChanges: Boolean,
    val draftConfig: AutoDtmfConfig
)

internal fun validateRuleForm(
    config: AutoDtmfConfig,
    values: RuleFormValues
): RuleFormValidation {
    val trimmedPrefixes = values.prefixesText.trim()
    val parsedAnswerDelay = values.answerDelayText.toLongOrNull()
    val parsedDtmfDelay = values.dtmfDelayText.toLongOrNull()
    val parsedToneDuration = values.toneDurationText.toLongOrNull()
    val parsedInterDigitPause = values.interDigitPauseText.toLongOrNull()
    val parsedHangupDelay = values.hangupDelayText.toLongOrNull()

    val prefixesError = if (trimmedPrefixes.isEmpty()) "请至少填写一个号码前缀" else null
    val answerDelayError = if (parsedAnswerDelay == null) "请输入有效数字" else null
    val dtmfDelayError = if (parsedDtmfDelay == null) "请输入有效数字" else null
    val digitsError = if (values.digitsText.isEmpty()) "请至少填写一个按键" else null
    val toneDurationError = if (parsedToneDuration == null || parsedToneDuration !in 100L..2000L) {
        "范围 100~2000 ms"
    } else {
        null
    }
    val interDigitPauseError = if (parsedInterDigitPause == null) "请输入有效数字" else null
    val hangupDelayError = if (values.autoHangup && parsedHangupDelay == null) "请输入有效数字" else null

    val hasAdvancedTimingError = toneDurationError != null || interDigitPauseError != null
    val hasFormError = prefixesError != null ||
        answerDelayError != null ||
        dtmfDelayError != null ||
        digitsError != null ||
        hangupDelayError != null ||
        hasAdvancedTimingError

    val hasUnsavedChanges = trimmedPrefixes != config.numberPrefixes ||
        values.answerDelayText != config.answerDelayMs.toString() ||
        values.muteOnAnswer != config.muteOnAnswer ||
        values.dtmfDelayText != config.dtmfDelayMs.toString() ||
        values.digitsText != config.dtmfDigits ||
        values.toneDurationText != config.toneDurationMs.toString() ||
        values.interDigitPauseText != config.interDigitPauseMs.toString() ||
        values.autoHangup != config.autoHangup ||
        values.hangupDelayText != config.hangupDelayMs.toString()

    val draftConfig = AutoDtmfConfig(
        enabled = config.enabled,
        numberPrefixes = trimmedPrefixes,
        answerDelayMs = parsedAnswerDelay ?: config.answerDelayMs,
        muteOnAnswer = values.muteOnAnswer,
        dtmfDelayMs = parsedDtmfDelay ?: config.dtmfDelayMs,
        dtmfDigits = values.digitsText.ifBlank { config.dtmfDigits },
        toneDurationMs = (parsedToneDuration ?: config.toneDurationMs).coerceIn(100L, 2000L),
        interDigitPauseMs = parsedInterDigitPause ?: config.interDigitPauseMs,
        autoHangup = values.autoHangup,
        hangupDelayMs = parsedHangupDelay ?: config.hangupDelayMs
    )

    return RuleFormValidation(
        prefixesError = prefixesError,
        answerDelayError = answerDelayError,
        dtmfDelayError = dtmfDelayError,
        digitsError = digitsError,
        toneDurationError = toneDurationError,
        interDigitPauseError = interDigitPauseError,
        hangupDelayError = hangupDelayError,
        parsedAnswerDelay = parsedAnswerDelay,
        parsedDtmfDelay = parsedDtmfDelay,
        parsedHangupDelay = parsedHangupDelay,
        hasAdvancedTimingError = hasAdvancedTimingError,
        hasFormError = hasFormError,
        hasUnsavedChanges = hasUnsavedChanges,
        draftConfig = draftConfig
    )
}

@Composable
internal fun RuleConfigCard(
    values: RuleFormValues,
    validation: RuleFormValidation,
    onValuesChange: (RuleFormValues) -> Unit
) {
    val focusManager = LocalFocusManager.current
    var advancedTimingExpanded by remember { mutableStateOf(false) }

    val fieldShape = RoundedCornerShape(14.dp)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
        unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
        focusedContainerColor = MaterialTheme.colorScheme.surface
    )
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Group 1: Matching & Keypress
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader(
                title = "匹配与按键",
                badgeText = when {
                    validation.hasFormError -> "输入有误"
                    validation.hasUnsavedChanges -> "未保存"
                    else -> null
                },
                isErrorBadge = validation.hasFormError
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = values.prefixesText,
                        onValueChange = { onValuesChange(values.copy(prefixesText = it)) },
                        label = { Text("来电号码前缀") },
                        placeholder = { Text("如 0213834，多个用逗号分隔") },
                        isError = validation.prefixesError != null,
                        supportingText = validation.prefixesError?.let { err -> { Text(err) } },
                        shape = fieldShape,
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = values.digitsText,
                        onValueChange = { input ->
                            val filtered = input.uppercase().filter {
                                it in '0'..'9' || it == '*' || it == '#' || it in 'A'..'D'
                            }
                            onValuesChange(values.copy(digitsText = filtered))
                        },
                        label = { Text("自动按键") },
                        placeholder = { Text("支持 0-9、*、#，如 1") },
                        isError = validation.digitsError != null,
                        supportingText = validation.digitsError?.let { err -> { Text(err) } },
                        shape = fieldShape,
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Group 2: Call Behavior
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader(title = "通话行为")

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    SettingSwitchRow(
                        title = "静音接听",
                        subtitle = "接听时静音麦克风并压低音量，结束后恢复",
                        checked = values.muteOnAnswer,
                        onCheckedChange = { onValuesChange(values.copy(muteOnAnswer = it)) }
                    )

                    HorizontalDivider(color = dividerColor)

                    SettingSwitchRow(
                        title = "按键后自动挂断",
                        subtitle = "完成按键并等待设定时间后自动挂断",
                        checked = values.autoHangup,
                        onCheckedChange = { onValuesChange(values.copy(autoHangup = it)) }
                    )
                }
            }
        }

        // Group 3: Timing
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader(title = "时序设置")

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = values.answerDelayText,
                                onValueChange = { input ->
                                    onValuesChange(values.copy(answerDelayText = input.filter(Char::isDigit)))
                                },
                                label = { Text("接听延迟") },
                                suffix = { Text("ms") },
                                isError = validation.answerDelayError != null,
                                supportingText = {
                                    Text(
                                        validation.answerDelayError
                                            ?: validation.parsedAnswerDelay?.let {
                                                if (it == 0L) "立即接听" else "= ${formatSeconds(it)}"
                                            }.orEmpty()
                                    )
                                },
                                shape = fieldShape,
                                colors = fieldColors,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Next) }
                                ),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )

                            OutlinedTextField(
                                value = values.dtmfDelayText,
                                onValueChange = { input ->
                                    onValuesChange(values.copy(dtmfDelayText = input.filter(Char::isDigit)))
                                },
                                label = { Text("按键延迟") },
                                suffix = { Text("ms") },
                                isError = validation.dtmfDelayError != null,
                                supportingText = {
                                    Text(
                                        validation.dtmfDelayError
                                            ?: validation.parsedDtmfDelay?.let { "= ${formatSeconds(it)}" }.orEmpty()
                                    )
                                },
                                shape = fieldShape,
                                colors = fieldColors,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = if (values.autoHangup || advancedTimingExpanded) ImeAction.Next else ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                    onDone = { focusManager.clearFocus() }
                                ),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        AnimatedVisibility(visible = values.autoHangup) {
                            OutlinedTextField(
                                value = values.hangupDelayText,
                                onValueChange = { input ->
                                    onValuesChange(values.copy(hangupDelayText = input.filter(Char::isDigit)))
                                },
                                label = { Text("挂断延迟") },
                                suffix = { Text("ms") },
                                isError = validation.hangupDelayError != null,
                                supportingText = {
                                    Text(
                                        validation.hangupDelayError
                                            ?: validation.parsedHangupDelay?.let { "= ${formatSeconds(it)}" }.orEmpty()
                                    )
                                },
                                shape = fieldShape,
                                colors = fieldColors,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = if (advancedTimingExpanded) ImeAction.Next else ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                    onDone = { focusManager.clearFocus() }
                                ),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    HorizontalDivider(color = dividerColor)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { advancedTimingExpanded = !advancedTimingExpanded }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "高级时序",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = if (validation.hasAdvancedTimingError) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            if (!advancedTimingExpanded) {
                                Text(
                                    text = if (validation.hasAdvancedTimingError) {
                                        "参数有误"
                                    } else {
                                        "时长 ${validation.draftConfig.toneDurationMs}ms · 间隔 ${validation.draftConfig.interDigitPauseMs}ms"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (validation.hasAdvancedTimingError) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    }
                                )
                            }
                        }
                        Icon(
                            imageVector = if (advancedTimingExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(visible = advancedTimingExpanded) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = values.toneDurationText,
                                onValueChange = { input ->
                                    onValuesChange(values.copy(toneDurationText = input.filter(Char::isDigit)))
                                },
                                label = { Text("按键时长") },
                                suffix = { Text("ms") },
                                isError = validation.toneDurationError != null,
                                supportingText = { Text(validation.toneDurationError ?: "建议 300~500") },
                                shape = fieldShape,
                                colors = fieldColors,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Next) }
                                ),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = values.interDigitPauseText,
                                onValueChange = { input ->
                                    onValuesChange(values.copy(interDigitPauseText = input.filter(Char::isDigit)))
                                },
                                label = { Text("多键间隔") },
                                suffix = { Text("ms") },
                                isError = validation.interDigitPauseError != null,
                                supportingText = { Text(validation.interDigitPauseError ?: "多键时生效") },
                                shape = fieldShape,
                                colors = fieldColors,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { focusManager.clearFocus() }
                                ),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    badgeText: String? = null,
    isErrorBadge: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        if (badgeText != null) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isErrorBadge) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.tertiaryContainer
                }
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = if (isErrorBadge) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
