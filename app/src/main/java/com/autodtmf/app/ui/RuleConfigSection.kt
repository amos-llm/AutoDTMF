package com.autodtmf.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "自动接听与 DTMF 规则",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (validation.hasUnsavedChanges) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (validation.hasFormError) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer
                        }
                    ) {
                        Text(
                            text = if (validation.hasFormError) "输入有误" else "未保存",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = if (validation.hasFormError) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Visual Execution Flow Pipeline
            ExecutionFlowPreview(
                draftConfig = validation.draftConfig,
                hasFormError = validation.hasFormError
            )

            OutlinedTextField(
                value = values.prefixesText,
                onValueChange = { onValuesChange(values.copy(prefixesText = it)) },
                label = { Text("来电号码前缀（逗号分隔）") },
                isError = validation.prefixesError != null,
                supportingText = {
                    Text(validation.prefixesError ?: "自动兼容 +86 / 0 前缀与横杠空格，如 0213834")
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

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
                                ?: validation.parsedAnswerDelay?.let { "= ${formatSeconds(it)}" }.orEmpty()
                        )
                    },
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
                    label = { Text("发键延迟") },
                    suffix = { Text("ms") },
                    isError = validation.dtmfDelayError != null,
                    supportingText = {
                        Text(
                            validation.dtmfDelayError
                                ?: validation.parsedDtmfDelay?.let { "= ${formatSeconds(it)}" }.orEmpty()
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            val digitsHasNext = values.autoHangup || advancedTimingExpanded
            OutlinedTextField(
                value = values.digitsText,
                onValueChange = { input ->
                    val filtered = input.uppercase().filter {
                        it in '0'..'9' || it == '*' || it == '#' || it in 'A'..'D'
                    }
                    onValuesChange(values.copy(digitsText = filtered))
                },
                label = { Text("发送按键") },
                isError = validation.digitsError != null,
                supportingText = {
                    Text(validation.digitsError ?: "支持 0-9、*、#、A-D，单键如 1，多键如 11")
                },
                keyboardOptions = KeyboardOptions(
                    imeAction = if (digitsHasNext) ImeAction.Next else ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) },
                    onDone = { focusManager.clearFocus() }
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("发完按键后自动挂断", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "按键发送完成并等待指定时间后挂断通话",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = values.autoHangup,
                    onCheckedChange = { onValuesChange(values.copy(autoHangup = it)) }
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

            // Collapsible Advanced Timing Section
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (validation.hasAdvancedTimingError) {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { advancedTimingExpanded = !advancedTimingExpanded }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (validation.hasAdvancedTimingError) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(
                                text = "高级时序设置",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (validation.hasAdvancedTimingError) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            if (!advancedTimingExpanded) {
                                Text(
                                    text = if (validation.hasAdvancedTimingError) {
                                        "· 参数有误"
                                    } else {
                                        "· ${validation.draftConfig.toneDurationMs}ms / ${validation.draftConfig.interDigitPauseMs}ms"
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
                                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExecutionFlowPreview(
    draftConfig: AutoDtmfConfig,
    hasFormError: Boolean
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (hasFormError) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        if (hasFormError) {
            Text(
                text = "存在未填写或越界的参数，请修正下方标红项",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            )
        } else {
            val steps = listOf(
                "匹配 ${draftConfig.numberPrefixes.ifBlank { "—" }}",
                "${formatSeconds(draftConfig.answerDelayMs)} 接听",
                "${formatSeconds(draftConfig.dtmfDelayMs)} 按「${draftConfig.dtmfDigits}」",
                if (draftConfig.autoHangup) {
                    "${formatSeconds(draftConfig.hangupDelayMs)} 挂断"
                } else {
                    "不自动挂断"
                }
            )

            FlowRow(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                steps.forEachIndexed { index, step ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                    ) {
                        Text(
                            text = step,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (index < steps.lastIndex) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier
                                .size(14.dp)
                                .align(Alignment.CenterVertically),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.6f)
                        )
                    }
                }
            }
        }
    }
}
