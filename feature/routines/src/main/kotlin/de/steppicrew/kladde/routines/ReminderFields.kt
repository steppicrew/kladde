package de.steppicrew.kladde.routines

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.steppicrew.kladde.model.RoutineReminder
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** How long before its time a reminder can come, in minutes. */
private val OFFSETS = listOf(0, 5, 15, 30, 60)

/** How many days before its day a reminder can come. */
private val DAYS_BEFORE = listOf(0, 1, 2, 3, 7)

/** Where a reminder at a clock time starts, e.g. for a routine without a time. */
private val DEFAULT_CLOCK: LocalTime = LocalTime.of(9, 0)

/**
 * "Erinnern" and its reminders, each some days before at its time, a few minutes before, or at a
 * clock time ([RoutineReminder]). Without a time on any card only clock times can remind, so the
 * others aren't shown. While any is on, the permission to post notifications is asked for, once per form.
 */
@Composable
internal fun ReminderFields(
    reminders: List<RoutineReminder>,
    hasTime: Boolean,
    onChange: (List<RoutineReminder>) -> Unit,
) {
    val shown = reminders.filter { hasTime || !it.isRelative }
    AskForNotifications(shown.isNotEmpty())
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SwitchRow(R.string.routines_remind, R.string.routines_remind_hint, shown.isNotEmpty()) { on ->
            onChange(if (on) listOf(if (hasTime) RoutineReminder() else RoutineReminder(at = DEFAULT_CLOCK)) else emptyList())
        }
        if (shown.isNotEmpty()) {
            for ((index, reminder) in shown.withIndex()) {
                ReminderRow(
                    reminder,
                    hasTime,
                    onChange = { changed -> onChange(shown.toMutableList().also { it[index] = changed }) },
                    onRemove = { onChange(shown.filterIndexed { i, _ -> i != index }) },
                )
            }
            TextButton(onClick = {
                val last = shown.last()
                onChange(shown + last.copy(daysBefore = last.daysBefore + 1))
            }) { Text(stringResource(R.string.routines_remind_add)) }
            SoundRow()
        }
    }
}

/** One reminder: which day ("2 Tage vorher") and when that day ("Um 09:00"), and a cross to remove it. */
@Composable
private fun ReminderRow(
    reminder: RoutineReminder,
    hasTime: Boolean,
    onChange: (RoutineReminder) -> Unit,
    onRemove: () -> Unit,
) {
    var pickTime by rememberSaveable { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Menu(daysText(reminder.daysBefore), (DAYS_BEFORE + reminder.daysBefore).distinct().sorted(), { daysText(it) }) {
            onChange(reminder.copy(daysBefore = it))
        }
        // null in the list: "Andere Uhrzeit …", picked in a dialog.
        val times: List<Int?> = (if (hasTime) OFFSETS else emptyList()) + listOf(null)
        val otherTime = stringResource(R.string.routines_remind_other_time)
        Menu(timeText(reminder), times, { minutes -> minutes?.let { offsetText(it) } ?: otherTime }) {
            if (it == null) pickTime = true else onChange(reminder.copy(at = null, minutesBefore = it))
        }
        val remove = stringResource(R.string.routines_remind_remove)
        IconButton(onClick = onRemove, Modifier.semantics { contentDescription = remove }) { Text("✕") }
    }
    if (pickTime) {
        TimeDialog(
            reminder.at ?: DEFAULT_CLOCK,
            onPick = {
                pickTime = false
                onChange(reminder.copy(at = it, minutesBefore = 0))
            },
            onDismiss = { pickTime = false },
        )
    }
}

/** A button showing [label] that opens a menu of [options]. */
@Composable
private fun <T> Menu(
    label: String,
    options: List<T>,
    optionText: @Composable (T) -> String,
    onPick: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) { Text(label) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (option in options) {
                DropdownMenuItem(text = { Text(optionText(option)) }, onClick = {
                    open = false
                    onPick(option)
                })
            }
        }
    }
}

@Composable
private fun daysText(days: Int): String =
    if (days == 0) {
        stringResource(R.string.routines_remind_on_day)
    } else {
        pluralStringResource(R.plurals.routines_remind_days_before, days, days)
    }

@Composable
private fun timeText(reminder: RoutineReminder): String =
    reminder.at?.let { stringResource(R.string.routines_remind_clock, it.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))) }
        ?: offsetText(reminder.minutesBefore)

@Composable
private fun offsetText(minutes: Int): String =
    if (minutes == 0) {
        stringResource(R.string.routines_remind_at_time)
    } else {
        pluralStringResource(R.plurals.routines_remind_minutes_before, minutes, minutes)
    }

/** Asks for the notification permission (Android 13 on) when [wanted] and not granted yet. */
@Composable
private fun AskForNotifications(wanted: Boolean) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { asked = true }
    LaunchedEffect(wanted, asked) {
        val granted = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (wanted && !asked && !granted) {
            asked = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/** "Ton: …" for all reminders, picked with Android's sound picker. */
@Composable
private fun SoundRow() {
    val context = LocalContext.current
    val sound = remember { ReminderSound(context) }
    var title by remember { mutableStateOf(sound.title()) }
    val pick =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                sound.set(result.data?.pickedSound())
                title = sound.title()
            }
        }
    val pickerTitle = stringResource(R.string.routines_remind_sound)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(pickerTitle, style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = {
            val intent =
                Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, sound.uri)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, pickerTitle)
            pick.launch(intent)
        }) { Text(title ?: stringResource(R.string.routines_remind_silent)) }
    }
    Text(stringResource(R.string.routines_remind_sound_hint), style = MaterialTheme.typography.bodySmall)
}

private fun Intent.pickedSound(): Uri? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
    } else {
        @Suppress("DEPRECATION")
        getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
    }
