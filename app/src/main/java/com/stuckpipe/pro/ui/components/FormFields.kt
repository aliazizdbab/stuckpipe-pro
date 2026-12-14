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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.stuckpipe.pro.core.theme.FormulaPalette
import com.stuckpipe.pro.core.units.UnitConverter
import com.stuckpipe.pro.domain.model.SafetyStatus

/**
 * Normalizes Arabic-Indic (٠١٢٣٤٥٦٧٨٩), Extended Arabic-Indic (۰۱۲۳۴۵۶۷۸۹),
 * and Arabic decimal/comma separators to standard ASCII numbers before parsing.
 */
fun String.parseLocalizedDoubleOrNull(): Double? {
    val sb = StringBuilder(this.length)
    for (ch in this.trim()) {
        when (ch) {
            in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
            in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
            '٫', '،', ',' -> sb.append('.')
            '−', '–' -> sb.append('-')
            else -> sb.append(ch)
        }
    }
    return sb.toString().toDoubleOrNull()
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
 * Focus-aware numeric input field:
 * - Never resets the user's text or cursor while typing (fixes deletion/typing lockup)
 * - Supports both English (0-9) and Arabic (٠-٩) keyboards transparently
 * - Syncs external updates (Undo, Redo, +/- steppers, unit toggle, presets) cleanly when unfocused
 */
@Composable
fun NumericField(
    label: String,
    value: Double,
    unit: String = "",
    decimals: Int = 2,
    modifier: Modifier = Modifier,
    onValueCommitted: (Double) -> Unit
) {
    var text by remember { mutableStateOf(UnitConverter.fmt(value, decimals)) }
    var isFocused by remember { mutableStateOf(false) }

    // Sync from external state (Undo/Redo, steppers, preset buttons, unit switch) only when NOT actively editing
    LaunchedEffect(value, decimals, isFocused) {
        if (!isFocused) {
            val formatted = UnitConverter.fmt(value, decimals)
            val parsed = text.parseLocalizedDoubleOrNull()
            if (parsed == null || kotlin.math.abs(parsed - value) > 1e-4 || text != formatted) {
                text = formatted
            }
        }
    }

    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            text = raw
            raw.parseLocalizedDoubleOrNull()?.let { num ->
                if (!num.isNaN() && !num.isInfinite()) {
                    onValueCommitted(num)
                }
            }
        },
        label = { Text(if (unit.isNotBlank()) "$label ($unit)" else label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.onFocusChanged { focusState ->
            val nowFocused = focusState.isFocused
            if (isFocused && !nowFocused) {
                // On blur: format cleanly or revert to current valid value if cleared completely
                val parsed = text.parseLocalizedDoubleOrNull()
                if (parsed != null && !parsed.isNaN() && !parsed.isInfinite()) {
                    onValueCommitted(parsed)
                    text = UnitConverter.fmt(parsed, decimals)
                } else {
                    text = UnitConverter.fmt(value, decimals)
                }
            }
            isFocused = nowFocused
        }
    )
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
