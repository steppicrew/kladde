package de.steppicrew.kladde.routines

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.steppicrew.kladde.model.Occurrence
import java.time.LocalDate

/**
 * The days before today of routines that can be caught up and are still open ("3 offen von früheren
 * Tagen"), by day, each ticked off or skipped like any row; "Alle schließen" skips them all after asking.
 * More than [FOLDED] are folded behind "Alle anzeigen", so today's own routines stay in sight.
 */
@Composable
internal fun OverdueTasks(
    overdue: List<Occurrence>,
    today: LocalDate,
    callbacks: RowCallbacks,
    onCloseAll: () -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    var unfolded by rememberSaveable { mutableStateOf(false) }
    val shown = if (unfolded) overdue else overdue.take(FOLDED)
    Card(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                pluralStringResource(R.plurals.routines_overdue_title, overdue.size, overdue.size),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            for ((date, onDay) in shown.groupBy { it.date }) {
                DayHeader(date, today)
                for (occurrence in onDay) {
                    OccurrenceRow(occurrence, rowActions(occurrence, today), callbacks.onAction, callbacks.onDoneAt, callbacks.onOpen)
                }
            }
            Row(Modifier.align(Alignment.End)) {
                if (shown.size < overdue.size) {
                    TextButton(onClick = { unfolded = true }) { Text(stringResource(R.string.routines_overdue_show_all)) }
                }
                TextButton(onClick = { asking = true }) { Text(stringResource(R.string.routines_overdue_close_all)) }
            }
        }
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.routines_overdue_close_title)) },
            text = { Text(stringResource(R.string.routines_overdue_close_text)) },
            confirmButton = {
                TextButton(onClick = {
                    asking = false
                    onCloseAll()
                }) { Text(stringResource(R.string.routines_overdue_close_all)) }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.routines_cancel)) } },
        )
    }
}

/** How many open days show before the rest is folded away. */
private const val FOLDED = 3
