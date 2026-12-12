package de.steppicrew.kladde.model

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A reminder due [at] for [occurrence]. */
data class Reminder(
    val occurrence: Occurrence,
    val at: Instant,
)

/** About a year and a day: far enough for a yearly routine's next occurrence. */
private const val HORIZON_DAYS = 367L

/** Occurrences that are still to come: open ones, and events that just happen. */
private val REMINDED = setOf(OccurrenceStatus.OPEN, OccurrenceStatus.HAPPENS)

/**
 * The next reminder of each routine that has one, due after [after], for someone in [here]. A
 * floating routine's time is wall-clock time in [here], a zone-bound one's in its own zone; a
 * reminder at a clock time ([RoutineReminder.at]) is always wall-clock time in [here]. Only open
 * occurrences and events remind, so one done early, skipped, cancelled, paused or blocked doesn't;
 * a time that has passed (e.g. after flying east) gets no late reminder.
 */
fun RoutinePlan.nextReminders(
    after: Instant,
    here: ZoneId,
): List<Reminder> {
    val wanted = routines.filter { it.canRemind() }.associateBy { it.id }
    if (wanted.isEmpty()) return emptyList()
    val found = HashMap<String, Reminder>()
    val today = after.atZone(here).toLocalDate()
    // A reminder comes up to this many days before its occurrence's day, and a day more for a zone-bound one.
    val reach = wanted.values.maxOf { routine -> routine.reminders.maxOf { it.daysBefore } } + 1L
    // From yesterday: a zone-bound routine's day can lie behind the day here.
    var date = today.minusDays(1)
    val last = today.plusDays(HORIZON_DAYS + reach)
    while (!date.isAfter(last) && !(found.size == wanted.size && found.values.all { it.day(here).isBefore(date.minusDays(reach)) })) {
        for (occurrence in day(date, today).filter { it.routine.id in wanted && it.status in REMINDED }) {
            val id = occurrence.routine.id
            val next = occurrence.remindersAt(here).filter { it.isAfter(after) }.minOrNull()
            if (next != null && found[id]?.at?.isAfter(next) != false) found[id] = Reminder(occurrence, next)
        }
        date = date.plusDays(1)
    }
    return found.values.sortedBy { it.at }
}

private fun Reminder.day(here: ZoneId): LocalDate = at.atZone(here).toLocalDate()

/** Has a reminder that can come: one at a clock time, or one before its time and a time on some schedule. */
fun Routine.canRemind(): Boolean = reminders.any { !it.isRelative } || (reminders.isNotEmpty() && schedules.any { it.time != null })

/** When this occurrence's reminders are due, by time; none for a routine without reminders. */
fun Occurrence.remindersAt(here: ZoneId): List<Instant> =
    routine.reminders
        .mapNotNull { reminderAt(it, here) }
        .distinct()
        .sorted()

/** When [reminder] is due for this occurrence, or null for one before its time when it has none. */
fun Occurrence.reminderAt(
    reminder: RoutineReminder,
    here: ZoneId,
): Instant? {
    val day = date.minusDays(reminder.daysBefore.toLong())
    val at = reminder.at
    val time = time
    return when {
        at != null -> day.atTime(at).atZone(here).toInstant()
        time == null -> null
        else ->
            day
                .atTime(time)
                .atZone(routine.timeZone ?: here)
                .toInstant()
                .minus(Duration.ofMinutes(reminder.minutesBefore.toLong()))
    }
}

/** The occurrence of [routineId] that was planned for [originalDate], wherever it was moved, or null. */
fun RoutinePlan.occurrenceOf(
    routineId: String,
    originalDate: LocalDate,
    date: LocalDate,
    today: LocalDate,
): Occurrence? = day(date, today).firstOrNull { it.routine.id == routineId && it.originalDate == originalDate }
