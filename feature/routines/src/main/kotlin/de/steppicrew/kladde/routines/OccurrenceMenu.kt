package de.steppicrew.kladde.routines

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import de.steppicrew.kladde.model.Occurrence
import de.steppicrew.kladde.model.OccurrenceStatus
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * What can be done with one occurrence: move or cancel just this one, bring it back, add the
 * routine on another day too, or change the routine. An extra one is moved or removed instead.
 */
@Composable
internal fun OccurrenceMenu(
    occurrence: Occurrence,
    /** The new day and, for a timed routine, a new time (null: its usual one). */
    onMove: (LocalDate, LocalTime?) -> Unit,
    onCancel: () -> Unit,
    onRestore: () -> Unit,
    onAddExtra: (LocalDate) -> Unit,
    onRemoveExtra: () -> Unit,
    onEdit: () -> Unit,
    /** The comment on this occurrence, or null to remove it. */
    onNote: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var commenting by remember { mutableStateOf(false) }
    // Which date is being picked for: a move, an extra day, or none.
    var picking by remember { mutableStateOf<((LocalDate) -> Unit)?>(null) }
    // A timed routine's move asks for the time after the day.
    var movingTo by remember { mutableStateOf<LocalDate?>(null) }
    val time = occurrence.time

    fun then(action: () -> Unit): () -> Unit =
        {
            action()
            onDismiss()
        }
    val move = { date: LocalDate ->
        if (time != null && !occurrence.isExtra) movingTo = date else then { onMove(date, null) }()
    }
    val moving = movingTo
    val pick = picking
    when {
        commenting -> NoteDialog(occurrence.note, onSave = { then { onNote(it) }() }, onDismiss = onDismiss)
        moving != null ->
            TimeDialog(
                initial = time ?: LocalTime.NOON,
                onPick = { then { onMove(moving, it.takeIf { picked -> picked != occurrence.plannedTime }) }() },
                onDismiss = onDismiss,
            )
        pick != null -> DateDialog(initial = occurrence.date, onPick = pick, onDismiss = onDismiss)
        else ->
            AlertDialog(
                onDismissRequest = onDismiss,
                title = {
                    val day = occurrence.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
                    Text("${occurrence.routine.title}, $day")
                },
                text = {
                    MenuChoices(
                        occurrence,
                        onComment = { commenting = true },
                        onMove = { picking = move },
                        onCancel = then(onCancel),
                        onRestore = then(onRestore),
                        onRemoveExtra = then(onRemoveExtra),
                        onAddExtra = { picking = { date -> then { onAddExtra(date) }() } },
                        onEdit = then(onEdit),
                    )
                },
                confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.routines_close)) } },
            )
    }
}

/** The menu's choices, those that apply to [occurrence]. */
@Composable
private fun MenuChoices(
    occurrence: Occurrence,
    onComment: () -> Unit,
    onMove: () -> Unit,
    onCancel: () -> Unit,
    onRestore: () -> Unit,
    onRemoveExtra: () -> Unit,
    onAddExtra: () -> Unit,
    onEdit: () -> Unit,
) {
    val changed = occurrence.isMoved || occurrence.status == OccurrenceStatus.CANCELLED
    Column {
        TextButton(onClick = onComment) {
            Text(stringResource(if (occurrence.note == null) R.string.routines_note_add else R.string.routines_note_change))
        }
        TextButton(onClick = onMove) { Text(stringResource(R.string.routines_move)) }
        if (occurrence.isExtra) {
            DeleteButton(
                stringResource(R.string.routines_remove_extra),
                stringResource(R.string.routines_remove_extra_question),
                onRemoveExtra,
            )
        } else {
            if (occurrence.status != OccurrenceStatus.CANCELLED) {
                TextButton(onClick = onCancel) { Text(stringResource(R.string.routines_cancel_once)) }
            }
            if (changed) TextButton(onClick = onRestore) { Text(stringResource(R.string.routines_restore)) }
        }
        TextButton(onClick = onAddExtra) { Text(stringResource(R.string.routines_add_extra)) }
        TextButton(onClick = onEdit) { Text(stringResource(R.string.routines_edit)) }
    }
}

/** A comment on one occurrence: written, changed, or removed; most occurrences never get one. */
@Composable
private fun NoteDialog(
    stored: String?,
    onSave: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(stored.orEmpty()) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.routines_note)) },
        text = {
            OutlinedTextField(
                text,
                { text = it },
                Modifier.fillMaxWidth().focusRequester(focus),
                placeholder = { Text(stringResource(R.string.routines_note_hint)) },
            )
        },
        confirmButton = { TextButton(onClick = { onSave(text.trim().ifEmpty { null }) }) { Text(stringResource(R.string.routines_save)) } },
        dismissButton = {
            if (stored != null) {
                TextButton(onClick = { onSave(null) }) { Text(stringResource(R.string.routines_note_remove)) }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.routines_cancel)) }
            }
        },
    )
}
