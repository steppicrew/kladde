package de.steppicrew.kladde.diary

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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

/** A choice field's input: its options as chips; picking one closes a panel of only this field. */
@Composable
internal fun ChoiceInput(
    tracker: Tracker,
    point: DataPoint?,
    closeOnPick: Boolean,
    onClose: () -> Unit,
    onChange: (FieldValue?) -> Unit,
) {
    Options(tracker, point?.subType) { option ->
        if (option != null) {
            onChange(FieldValue.Choice(option))
        } else if (!closeOnPick) {
            onChange(null)
        }
        if (closeOnPick) onClose()
    }
}

/**
 * The open "Gesundheit" tile: how one is, and while it isn't fit, what kind of illness and what it is
 * ("Erkältung"), the name kept as the state's note. Fit closes the panel.
 */
@Composable
internal fun HealthPanel(
    fields: List<Tracker>,
    values: Map<String, DataPoint>,
    dayKey: String,
    onChange: (Tracker, FieldValue?) -> Unit,
    onClose: () -> Unit,
) {
    val state = fields.first { it.role == TrackerRole.WELLBEING }
    val kind = fields.firstOrNull { it.role == TrackerRole.ILLNESS_KIND }
    val point = values[state.id]
    Text(isolated(state.name), style = MaterialTheme.typography.titleSmall)
    Options(state, point?.subType) { option ->
        onChange(state, option?.let(FieldValue::Choice))
        if (option == WELLBEING_FIT || option == null) onClose()
    }
    val ill = point?.subType?.takeIf { it != WELLBEING_FIT } ?: return
    kind?.let {
        Text(isolated(it.name), style = MaterialTheme.typography.titleSmall)
        Options(it, values[it.id]?.subType) { option -> onChange(it, option?.let(FieldValue::Choice)) }
    }
    TypedField(
        "$dayKey/${state.id}/name",
        point.note.orEmpty(),
        KeyboardType.Text,
        null,
        label = stringResource(R.string.diary_illness_name),
        placeholder = stringResource(R.string.diary_illness_name_hint),
        onDone = onClose,
        autoFocus = false,
    ) { text -> onChange(state, FieldValue.Named(ill, text.trim().takeIf { it.isNotEmpty() })) }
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
 * Saves a value of the day page's [date] through [io]. For "Gesundheit" the illness's name comes along
 * ([withIllnessName]) and its kind follows ([kindAfter]), against [current] (the day's values by
 * tracker) and the day before.
 */
@Composable
internal fun rememberDayValueSetter(
    stores: DiaryStores,
    date: LocalDate,
    current: Map<String, DataPoint>,
    fields: List<Tracker>,
    io: (() -> Unit) -> Unit,
): (Tracker, FieldValue?) -> Unit {
    val dayBefore by remember(date) { stores.points.observeDay(date.minusDays(1)) }.collectAsStateWithLifecycle(emptyList())
    val save = { tracker: Tracker, value: FieldValue? -> io { stores.points.setDayValue(dayPoint(tracker, date, value), value == null) } }
    return { tracker, given ->
        val before = { t: Tracker -> dayBefore.firstOrNull { it.trackerId == t.id } }
        save(tracker, withIllnessName(tracker, given, current[tracker.id], before(tracker)))
        val kind = fields.firstOrNull { it.role == TrackerRole.ILLNESS_KIND }
        if (kind != null && tracker.role == TrackerRole.WELLBEING) {
            kindAfter(given, current[kind.id], before(tracker), before(kind))?.let { save(kind, it.value) }
        }
    }
}

/** What the illness's kind becomes: [value], null to clear it. */
internal data class KindChange(
    val value: FieldValue?,
)

/**
 * The illness's kind after "Gesundheit" was set to [state]: cleared on fit (or no state), taken over
 * from the day before while still ill and none is set yet; null when it stays as it is.
 */
internal fun kindAfter(
    state: FieldValue?,
    kind: DataPoint?,
    stateBefore: DataPoint?,
    kindBefore: DataPoint?,
): KindChange? {
    val option = (state as? FieldValue.Choice)?.option ?: (state as? FieldValue.Named)?.option
    return when {
        option == null || option == WELLBEING_FIT -> KindChange(null).takeIf { kind != null }
        kind?.subType != null -> null
        else ->
            kindBefore
                ?.subType
                ?.takeIf { stateBefore?.subType != null && stateBefore.subType != WELLBEING_FIT }
                ?.let { KindChange(FieldValue.Choice(it)) }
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
