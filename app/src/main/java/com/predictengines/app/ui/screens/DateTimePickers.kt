package com.predictengines.app.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.FixtureTimes
import com.predictengines.app.ui.theme.IndigoPrimary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** A date box you can type in, with a button that opens the phone's date picker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateField(value: String, onChange: (String) -> Unit, label: String, isError: Boolean) {
    var open by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value, onValueChange = { onChange(it.filter { c -> c.isDigit() || c == '-' || c == '/' || c == '.' }.take(10)) },
        label = { Text(label) }, singleLine = true, isError = isError, modifier = Modifier.padding(top = 8.dp),
        trailingIcon = { TextButton(onClick = { open = true }) { Text("Pick", color = IndigoPrimary) } }
    )
    if (open) {
        val start = FixtureTimes.parseDate(value)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()
        val st = rememberDatePickerState(initialSelectedDateMillis = start.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    st.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) }
                    open = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } }
        ) { DatePicker(state = st) }
    }
}

/** A time box you can type in, with a button that opens the phone's clock picker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeField(value: String, onChange: (String) -> Unit, label: String, isError: Boolean) {
    var open by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value, onValueChange = { onChange(it.filter { c -> c.isDigit() || c == ':' }.take(5)) },
        label = { Text(label) }, singleLine = true, isError = isError, modifier = Modifier.padding(top = 8.dp),
        trailingIcon = { TextButton(onClick = { open = true }) { Text("Pick", color = IndigoPrimary) } }
    )
    if (open) {
        val parts = value.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 19
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val st = rememberTimePickerState(initialHour = h, initialMinute = m, is24Hour = true)
        AlertDialog(
            onDismissRequest = { open = false },
            text = { TimePicker(state = st) },
            confirmButton = {
                TextButton(onClick = { onChange(String.format(java.util.Locale.US, "%02d:%02d", st.hour, st.minute)); open = false }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } }
        )
    }
}
