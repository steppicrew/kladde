package de.steppicrew.kladde.diary

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.steppicrew.kladde.model.DataPoint
import de.steppicrew.kladde.model.Tracker
import de.steppicrew.kladde.model.TrackerRole
import de.steppicrew.kladde.model.TrackerType
import de.steppicrew.kladde.model.WELLBEING_FIT
import java.time.LocalDate

/**
 * A choice field's input: its options, and for "Gesundheit" while it isn't fit, what one has
 * ("Erkältung"), kept as the day value's note. Picking closes the panel, except on "Gesundheit"
 * when the name is asked next.
 */
@Composable
internal fun ChoiceInput(
    tracker: Tracker,
    point: DataPoint?,
    dayKey: String,
    closeOnPick: Boolean,
    onClose: () -> Unit,
    onChange: (FieldValue?) -> Unit,
) {
    val health = tracker.role == TrackerRole.WELLBEING
    Options(tracker, point?.subType) { option ->
        if (option != null) {
            onChange(FieldValue.Choice(option))
        } else if (!closeOnPick) {
            onChange(null)
        }
        val asksName = health && option != null && option != WELLBEING_FIT
        if (closeOnPick && !asksName) onClose()
    }
    val ill = point?.subType?.takeIf { health && it != WELLBEING_FIT } ?: return
    TypedField(
        "$dayKey/${tracker.id}/name",
        point.note.orEmpty(),
        KeyboardType.Text,
        null,
        label = stringResource(R.string.diary_illness_name),
        placeholder = stringResource(R.string.diary_illness_name_hint),
        onDone = onClose.takeIf { closeOnPick },
        autoFocus = false,
    ) { text -> onChange(FieldValue.Named(ill, text.trim().takeIf { it.isNotEmpty() })) }
}

/**
 * The emoji and value text of a field's own tile. A rating or the sky is its symbol. An option named
 * with an emoji first ("🤧 Angeschlagen") shows it large, like the sky; with a name of the day's own
 * ("Erkältung") that name stands beside it, the emoji telling the rest.
 */
@Composable
internal fun singleTile(
    tracker: Tracker,
    point: DataPoint?,
): Pair<String?, String?> {
    val shown = point?.takeIf { it.hasValue() }?.let { valueText(tracker, it) }
    val pictured = tracker.type == TrackerType.SCALE || tracker.role == TrackerRole.WEATHER_SKY
    if (pictured || shown == null) return shown.takeIf { pictured } to shown.takeUnless { pictured }
    val (emoji, words) = splitEmoji(shown)
    val named = point.note?.takeIf { tracker.type == TrackerType.CHOICE && emoji != null }
    return emoji to (named ?: words)
}

/**
 * Saves a value of the day page's [date] through [io]; for "Gesundheit" with the illness's name
 * ([withIllnessName]), against [current] (the day's values by tracker) and the day before.
 */
@Composable
internal fun rememberDayValueSetter(
    stores: DiaryStores,
    date: LocalDate,
    current: Map<String, DataPoint>,
    io: (() -> Unit) -> Unit,
): (Tracker, FieldValue?) -> Unit {
    val dayBefore by remember(date) { stores.points.observeDay(date.minusDays(1)) }.collectAsStateWithLifecycle(emptyList())
    return { tracker, given ->
        val value = withIllnessName(tracker, given, current[tracker.id], dayBefore.firstOrNull { it.trackerId == tracker.id })
        io { stores.points.setDayValue(dayPoint(tracker, date, value), value == null) }
    }
}

/**
 * For "Gesundheit", what a pick saves: still ill, the day's name stays, or the day before's is taken
 * over while that day wasn't fit either; fit has no name. Other fields' values are left as they are.
 */
internal fun withIllnessName(
    tracker: Tracker,
    value: FieldValue?,
    current: DataPoint?,
    dayBefore: DataPoint?,
): FieldValue? {
    if (tracker.role != TrackerRole.WELLBEING || value !is FieldValue.Choice || value.option == WELLBEING_FIT) return value
    val name = current?.note ?: dayBefore?.takeIf { it.subType != null && it.subType != WELLBEING_FIT }?.note
    return FieldValue.Named(value.option, name)
}
