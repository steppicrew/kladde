package de.steppicrew.kladde.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** An occurrence as an event in the phone's calendar ([Routine.inCalendar]). */
data class CalendarEvent(
    /** The routine and the day it was planned for: a moved occurrence keeps its event. */
    val key: String,
    val title: String,
    /** The day it takes place. */
    val date: LocalDate,
    /** When it starts, for a routine with a time; null for an all-day event on [date]. */
    val start: Instant?,
    /** The zone its time belongs to: the routine's own, or the device's for floating time. */
    val zone: ZoneId,
    /** For a series: from [date] on it repeats as this says; null for one day. */
    val repeat: CalendarRepeat? = null,
)

/**
 * How a series repeats: by [rrule] up to [last], both included, leaving out the [skipped] days the
 * rule has but that don't take place there (cancelled, paused, blocked, skipped, moved away).
 */
data class CalendarRepeat(
    val rrule: String,
    val last: LocalDate,
    val skipped: List<LocalDate>,
)

/**
 * Occurrences that don't take place get no event, skipped ones included (owner, 2026-12-10: skipping
 * today's means it won't happen); done, open and missed ones keep theirs.
 */
private val NOT_IN_CALENDAR =
    setOf(OccurrenceStatus.CANCELLED, OccurrenceStatus.PAUSED, OccurrenceStatus.BLOCKED, OccurrenceStatus.SKIPPED)

/**
 * The calendar events of the routines copied into the calendar, for the days from [from] to
 * [until] (both included), for someone in [here]. A floating routine's events are written in
 * [here], so they have to be written again when the device's zone changes.
 *
 * The days a schedule has, on their planned day and time, become one repeating event per schedule
 * (as a Google calendar has it), so apps reading the calendar see one recurring event, not one per
 * day: an alarm clock then sets one alarm for the next day (owner, 2026-12-12). Moved and extra days
 * are events of their own, and so is a schedule RRULE can't say (a yearly span across months).
 */
fun RoutinePlan.calendarEvents(
    from: LocalDate,
    until: LocalDate,
    today: LocalDate,
    here: ZoneId,
): List<CalendarEvent> {
    if (routines.none { it.inCalendar }) return emptyList()
    val days = ArrayList<Pair<Occurrence, CalendarEvent>>()
    var date = from
    while (!date.isAfter(until)) {
        for (occurrence in day(date, today)) {
            val routine = occurrence.routine
            if (!routine.inCalendar || occurrence.status in NOT_IN_CALENDAR) continue
            val zone = routine.timeZone ?: here
            days +=
                occurrence to
                CalendarEvent(
                    "${routine.id}/${occurrence.originalDate}",
                    routine.calendarName,
                    date,
                    occurrence.time?.let { date.atTime(it).atZone(zone).toInstant() },
                    zone,
                )
        }
        date = date.plusDays(1)
    }
    return days
        .groupBy { it.first.routine.id }
        .values
        .flatMap { series(it) }
        .sortedWith(compareBy({ it.date }, { it.key }))
}

/**
 * One routine's days as events: those on their planned day and time under one schedule as one
 * series, if there are two or more and RRULE can say the schedule; the rest one by one.
 */
private fun series(days: List<Pair<Occurrence, CalendarEvent>>): List<CalendarEvent> {
    val routine = days.first().first.routine
    val (regular, own) = days.partition { (occurrence, _) -> !occurrence.isMoved && !occurrence.isExtra }
    val bySchedule = regular.groupBy { (occurrence, _) -> routine.schedules.last { !it.validFrom.isAfter(occurrence.date) } }
    return own.map { it.second } +
        bySchedule.flatMap { (schedule, inSchedule) ->
            val rrule = schedule.recurrence.toRrule()
            if (inSchedule.size < 2 || rrule.isEmpty() || "X-" in rrule) {
                inSchedule.map { it.second }
            } else {
                val first = inSchedule.first().second
                val dates = inSchedule.mapTo(HashSet()) { it.second.date }
                val last = inSchedule.last().second.date
                val skipped =
                    generateSequence(first.date) { it.plusDays(1) }
                        .takeWhile { !it.isAfter(last) }
                        .filter { schedule.matches(it) && it !in dates }
                        .toList()
                listOf(first.copy(key = "${routine.id}/from/${schedule.validFrom}", repeat = CalendarRepeat(rrule, last, skipped)))
            }
        }
}
