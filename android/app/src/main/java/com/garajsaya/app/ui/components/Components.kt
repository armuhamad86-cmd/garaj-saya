package com.garajsaya.app.ui.components

import com.garajsaya.app.util.t
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Adjust
import androidx.compose.material.icons.rounded.AirportShuttle
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FormatPaint
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TireRepair
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.garajsaya.app.data.DueType
import com.garajsaya.app.data.MaintenanceCategory
import com.garajsaya.app.data.Vehicle
import com.garajsaya.app.data.VehicleType
import com.garajsaya.app.ui.theme.PlateStyle
import com.garajsaya.app.ui.theme.StatusColors
import com.garajsaya.app.ui.theme.accentBrush
import com.garajsaya.app.ui.theme.onAccent
import com.garajsaya.app.ui.theme.accentIsLight
import com.garajsaya.app.util.Dates

fun VehicleType.icon(): ImageVector = when (this) {
    VehicleType.CAR -> Icons.Rounded.DirectionsCar
    VehicleType.SUV -> Icons.Rounded.AirportShuttle
    VehicleType.MOTORCYCLE -> Icons.Rounded.TwoWheeler
    VehicleType.VAN -> Icons.Rounded.LocalShipping
}

fun MaintenanceCategory.icon(): ImageVector = when (this) {
    MaintenanceCategory.SERVICE -> Icons.Rounded.Build
    MaintenanceCategory.OIL -> Icons.Rounded.WaterDrop
    MaintenanceCategory.TYRE -> Icons.Rounded.TireRepair
    MaintenanceCategory.BATTERY -> Icons.Rounded.BatteryChargingFull
    MaintenanceCategory.BRAKE -> Icons.Rounded.Adjust
    MaintenanceCategory.AIRCOND -> Icons.Rounded.AcUnit
    MaintenanceCategory.ENGINE -> Icons.Rounded.Construction
    MaintenanceCategory.BODY -> Icons.Rounded.FormatPaint
    MaintenanceCategory.OTHER -> Icons.Rounded.MoreHoriz
}

fun MaintenanceCategory.color(): Color = when (this) {
    MaintenanceCategory.SERVICE -> Color(0xFF4F46E5)
    MaintenanceCategory.OIL -> Color(0xFF0F172A)
    MaintenanceCategory.TYRE -> Color(0xFF64748B)
    MaintenanceCategory.BATTERY -> Color(0xFF16A34A)
    MaintenanceCategory.BRAKE -> Color(0xFFDC2626)
    MaintenanceCategory.AIRCOND -> Color(0xFF0EA5E9)
    MaintenanceCategory.ENGINE -> Color(0xFFEA580C)
    MaintenanceCategory.BODY -> Color(0xFFDB2777)
    MaintenanceCategory.OTHER -> Color(0xFF8B5CF6)
}

fun DueType.icon(): ImageVector = when (this) {
    DueType.ROAD_TAX -> Icons.Rounded.ReceiptLong
    DueType.INSURANCE -> Icons.Rounded.Shield
    DueType.SERVICE -> Icons.Rounded.Build
    DueType.REMINDER -> Icons.Rounded.NotificationsActive
}

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
    val shape = MaterialTheme.shapes.large
    val border = Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), shape)
    if (onClick != null) Card(onClick = onClick, modifier = modifier.then(border), shape = shape, colors = colors) { content() }
    else Card(modifier = modifier.then(border), shape = shape, colors = colors) { content() }
}

@Composable
fun IconBadge(icon: ImageVector, tint: Color, size: Dp = 44.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size / 3.2f)).background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.5f)) }
}

@Composable
fun VehicleAvatar(v: Vehicle, size: Dp = 48.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size / 3f)).background(accentBrush(v.accent)),
        contentAlignment = Alignment.Center
    ) { Icon(VehicleType.of(v.type).icon(), null, tint = onAccent(v.accent), modifier = Modifier.size(size * 0.55f)) }
}

@Composable
fun Plate(text: String, modifier: Modifier = Modifier, light: Boolean = false) {
    Text(
        text.uppercase(),
        style = PlateStyle,
        color = if (light) Color.Black else Color.White,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (light) Color.White else Color(0xFF111111))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
fun StatusChip(daysLeft: Long?, modifier: Modifier = Modifier) {
    val c = StatusColors.forDays(daysLeft)
    val label = daysLeft?.let { Dates.relative(it) } ?: t("Tiada data", "No data")
    Row(
        modifier
            .clip(CircleShape)
            .background(c.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(c))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = c, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(84.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp)) }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            subtitle, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
fun ListRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        icon()
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

/* ---------- Form fields ---------- */

@Composable
fun FormField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    prefix: String? = null,
    suffix: String? = null,
    isError: Boolean = false,
    leading: ImageVector? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        isError = isError,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        prefix = prefix?.let { { Text(it) } },
        suffix = suffix?.let { { Text(it) } },
        leadingIcon = leading?.let { { Icon(it, null) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(
    label: String,
    value: Long?,
    onChange: (Long?) -> Unit,
    modifier: Modifier = Modifier,
    clearable: Boolean = true,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value?.let { Dates.format(it) } ?: "",
            onValueChange = {},
            label = { Text(label) },
            placeholder = { Text(t("Pilih tarikh", "Pick a date")) },
            enabled = false,
            shape = MaterialTheme.shapes.medium,
            leadingIcon = { Icon(Icons.Rounded.CalendarMonth, null) },
            trailingIcon = if (clearable && value != null) {
                { IconButton(onClick = { onChange(null) }) { Icon(Icons.Rounded.Close, t("Kosongkan", "Clear")) } }
            } else null,
            modifier = Modifier.fillMaxWidth().clickable { open = true },
            colors = OutlinedTextFieldDefaults.colors(
                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                disabledBorderColor = MaterialTheme.colorScheme.outline,
                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        )
    }
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = Dates.toMillis(value ?: Dates.today()))
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(Dates.fromMillis(it)) }
                    open = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(t("Batal", "Cancel")) } }
        ) { DatePicker(state) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> ChipSelector(
    items: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    icon: ((T) -> ImageVector)? = null,
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { item ->
            FilterChip(
                selected = item == selected,
                onClick = { onSelect(item) },
                label = { Text(label(item)) },
                leadingIcon = icon?.let { f -> { Icon(f(item), null, Modifier.size(FilterChipDefaults.IconSize)) } },
                shape = CircleShape,
            )
        }
    }
}

@Composable
fun FieldLabel(text: String) {
    Text(
        text, style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
    )
}
