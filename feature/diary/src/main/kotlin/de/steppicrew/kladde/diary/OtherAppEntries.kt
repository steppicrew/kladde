package de.steppicrew.kladde.diary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.steppicrew.kladde.model.TrackerType
import de.steppicrew.kladde.model.entriesByDay
import de.steppicrew.kladde.model.totalled
import java.time.LocalDate

/**
 * "Aus anderen Apps" at the bottom of the day page: the day's entries sent by other apps (beers from
 * Beer Counter), one line per kind as on the day cards ("19:10–22:40  Bier Pils ×3"), an amount tracker
 * as its total ("Getrunken 2,6 l", the drinks on tap). The first
 * [FOLDED] lines show, the rest behind "N weitere anzeigen". Nothing while there are none.
 */
@Composable
internal fun OtherAppEntries(
    stores: DiaryStores,
    date: LocalDate,
) {
    val points by remember(date) { stores.points.observeBetween(date, date) }.collectAsStateWithLifecycle(emptyList())
    val trackers by remember { stores.trackers.observeAll() }.collectAsStateWithLifecycle(emptyList())
    val byId = trackers.associateBy { it.id }
    val groups =
        remember(points, date, byId) {
            val sent = points.filter { it.day == null && it.source != null }
            entriesByDay(date..date, sent, emptyList(), emptyList(), emptyList())
                .firstOrNull()
                ?.events
                .orEmpty()
                .totalled { byId[it]?.type == TrackerType.NUMBER }
        }
    if (groups.isEmpty()) return
    var unfolded by rememberSaveable(date) { mutableStateOf(false) }
    val names = LocalOptionNames.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.diary_other_apps), style = MaterialTheme.typography.titleSmall)
        for (group in if (unfolded) groups else groups.take(FOLDED)) DayEventLine(group, byId[group.trackerId], names)
        val hidden = groups.size - FOLDED
        if (hidden > 0) {
            TextButton(onClick = { unfolded = !unfolded }) {
                Text(
                    if (unfolded) {
                        stringResource(R.string.diary_other_apps_less)
                    } else {
                        pluralStringResource(R.plurals.diary_other_apps_more, hidden, hidden)
                    },
                )
            }
        }
    }
}

/** How many lines show before the rest is folded away. */
private const val FOLDED = 2
