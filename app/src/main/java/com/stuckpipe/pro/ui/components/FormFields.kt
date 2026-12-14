package com.stuckpipe.pro.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.stuckpipe.pro.core.theme.FormulaPalette
import com.stuckpipe.pro.core.units.UnitConverter
import com.stuckpipe.pro.domain.model.SafetyStatus
import kotlin.math.abs

/**
 * Normalizes Arabic-Indic (٠١٢٣٤٥٦٧٨٩), Extended Arabic-Indic (۰۱۲۳۴۵۶۷۸۹),
 * and Arabic decimal/comma separators to standard ASCII numbers before parsing.
 */
fun String.normalizeNumericInput(): String {
    val sb = StringBuilder(this.length)
    var hasDot = false
    for ((idx, ch) in this.trim().withIndex()) {
        when (ch) {
            in '0'..'9' -> sb.append(ch)
            in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
            in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
            '.', '٫', '،', ',' -> if (!hasDot) {
                sb.append('.')
                hasDot = true
            }
            '-', '−', '–' -> if (idx == 0 && sb.isEmpty()) sb.append('-')
            else -> { /* ignore non-numeric symbols */ }
        }
    }
    return sb.toString()
}

fun String.parseLocalizedDoubleOrNull(): Double? {
    val normalized = normalizeNumericInput()
    if (normalized.isEmpty() || normalized == "." || normalized == "-" || normalized == "-.") return null
    return normalized.toDoubleOrNull()
}

@Composable
fun SectionCard(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            content()
        }
    }
}

/**
 * Production-grade, Backspace-safe, RTL-safe numeric input field:
 * - Always renders the numeric editor in LTR so Backspace and decimal points never jump in Arabic RTL mode
 * - Filters non-numeric characters cleanly and normalizes Arabic (٠-٩) & Persian (۰-۹) digits
 * - Allows completely clearing the field with Backspace (text = "") without snapping back or corrupting state
 * - Tracks `lastEmittedValue` so external changes (Preset Chips, Undo/Redo, +/- Steppers, Well Switch, US/SI toggle)
 *   ALWAYS sync immediately even if the field still holds focus, while the user's own typing/backspacing NEVER fights the cursor!
 * - Clamping/validation happens cleanly on Done/Blur if minValue/maxValue are provided.
 */
@Composable
fun NumericField(
    label: String,
    value: Double,
    unit: String = "",
    decimals: Int = 2,
    minValue: Double? = null,
    maxValue: Double? = null,
    modifier: Modifier = Modifier,
    onValueCommitted: (Double) -> Unit
) {
    val focusManager = LocalFocusManager.current
    var text by remember { mutableStateOf(UnitConverter.fmt(value, decimals)) }
    var isFocused by remember { mutableStateOf(false) }
    var lastEmittedValue by remember { mutableDoubleStateOf(value) }

    // Sync external value updates (Undo/Redo, Preset Chips, +/- Steppers, Well Switch, Unit Switch)
    LaunchedEffect(value, decimals) {
        val isExternalUpdate = abs(value - lastEmittedValue) > 1e-4
        if (isExternalUpdate || !isFocused) {
            val formatted = UnitConverter.fmt(value, decimals)
            val currentParsed = text.parseLocalizedDoubleOrNull()
            if (isExternalUpdate || currentParsed == null || abs(currentParsed - value) > 1e-4) {
                text = formatted
                lastEmittedValue = value
            }
        }
    }

    fun commitText(rawText: String, clampAndFormat: Boolean) {
        val parsed = rawText.parseLocalizedDoubleOrNull()
        if (parsed != null && !parsed.isNaN() && !parsed.isInfinite()) {
            val finalVal = if (clampAndFormat) {
                var v = parsed
                if (minValue != null) v = maxOf(v, minValue)
                if (maxValue != null) v = minOf(v, maxValue)
                v
            } else {
                // During live typing, only emit when inside optional bounds (prevents clamping half-typed digits like "8" -> "50")
                val inMin = minValue == null || parsed >= minValue
                val inMax = maxValue == null || parsed <= maxValue
                if (!inMin || !inMax) return
                parsed
            }
            if (abs(finalVal - lastEmittedValue) > 1e-6) {
                lastEmittedValue = finalVal
                onValueCommitted(finalVal)
            }
            if (clampAndFormat) {
                text = UnitConverter.fmt(finalVal, decimals)
            }
        } else if (clampAndFormat) {
            // User cleared field completely and left focus -> restore last valid value cleanly
            text = UnitConverter.fmt(value, decimals)
            lastEmittedValue = value
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        OutlinedTextField(
            value = text,
            onValueChange = { raw ->
                val cleaned = raw.normalizeNumericInput()
                text = cleaned
                if (cleaned.isNotEmpty()) {
                    commitText(cleaned, clampAndFormat = false)
                }
            },
            label = { Text(if (unit.isNotBlank()) "$label ($unit)" else label, maxLines = 1) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    commitText(text, clampAndFormat = true)
                    focusManager.clearFocus()
                }
            ),
            modifier = modifier.onFocusChanged { focusState ->
                val nowFocused = focusState.isFocused
                if (isFocused && !nowFocused) {
                    commitText(text, clampAndFormat = true)
                }
                isFocused = nowFocused
            }
        )
    }
}

@Composable
fun KpiTile(
    label: String,
    value: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}

@Composable
fun SafetyStatusBanner(
    status: SafetyStatus,
    title: String,
    detail: String
) {
    val (color, icon) = when (status) {
        SafetyStatus.SAFE -> FormulaPalette.SafeGreen to Icons.Default.CheckCircle
        SafetyStatus.CAUTION -> FormulaPalette.WarningAmber to Icons.Default.Warning
        SafetyStatus.CRITICAL -> FormulaPalette.DangerRed to Icons.Default.Dangerous
    }
    Surface(
        color = color.copy(alpha = 0.13f),
        border = BorderStroke(1.5.dp, color),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = color)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
