package eu.clearhabits.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import eu.clearhabits.app.R
import eu.clearhabits.app.ui.theme.clearColors
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** The time as the device writes it, with 12 or 24 hours. */
fun timeText(context: Context, time: LocalTime): String {
    val locale = context.resources.locale
    val skeleton = if (DateFormat.is24HourFormat(context)) "Hm" else "hm"
    return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(time)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClockDialog(@StringRes title: Int, start: LocalTime, onConfirm: (LocalTime) -> Unit, onClose: () -> Unit) {
    val state = rememberTimePickerState(
        initialHour = start.hour,
        initialMinute = start.minute,
        is24Hour = DateFormat.is24HourFormat(LocalContext.current),
    )
    val density = LocalDensity.current
    val height = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
    // The clock face fits neither into a low window, such as a phone held sideways, nor large text.
    val typed = height < 560.dp || density.fontScale > 1.3f
    TimePickerDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(title), Modifier.padding(bottom = 16.dp)) },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(LocalTime.of(state.hour, state.minute))
                    onClose()
                },
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } },
    ) {
        // Wide enough for the buttons below the narrow fields of typed input.
        Column(Modifier.widthIn(min = 280.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (typed) TimeInput(state) else TimePicker(state)
        }
    }
}

/** Asks before something is lost. */
@Composable
fun Question(
    title: String,
    confirm: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    text: String? = null,
    cancel: String = stringResource(R.string.cancel),
    confirmColor: Color = clearColors.error,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = text?.let { { Text(it) } },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm, color = confirmColor) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(cancel) } },
    )
}

/**
 * Gives what to call when something that notifies is switched on: it asks for the permission where
 * the system wants that and it is missing. [onAnswered] follows only when it was asked for.
 */
@Composable
fun rememberNotificationQuestion(onAnswered: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val question = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onAnswered() }
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            question.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
