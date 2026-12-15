package de.steppicrew.kladde.model

import java.time.Instant
import java.time.LocalDate

/**
 * One day of the entries list: the day page ([diary] and the [fields]' values), then what else
 * happened, by time: entries of other trackers ([events], repeats counted) and routines ticked off
 * or skipped ([routines]).
 */
data class DayEntries(
    val date: LocalDate,
    val diary: DiaryDay?,
    /** The day page's values, in the order of the fields. */
    val fields: List<DataPoint>,
    val events: List<EventGroup>,
    /** By when they were done; skipped ones (no time of their own) last. */
    val routines: List<RoutineCompletion>,
)

/** One line of a day's entries from other trackers: entries of one kind, or an amount tracker's total. */
sealed interface DayEvent {
    val trackerId: String
    val first: Instant
    val last: Instant
}

/**
 * The entries of one tracker and sub-type on one day, such as three beers: one line in the list
 * instead of three. [points] are in time order.
 */
data class EventGroup(
    override val trackerId: String,
    val subType: String?,
    val points: List<DataPoint>,
) : DayEvent {
    override val first: Instant get() = points.first().at
    override val last: Instant get() = points.last().at

    /** The sum of the values. */
    val sum: Double get() = points.sumOf { it.value ?: 0.0 }
}

/**
 * Everything an amount tracker got on one day, summed up in its [unit] (all drunk: 2600 ml), with the
 * kinds it is made of ([parts], by time) for whoever wants to see them.
 */
data class EventTotal(
    override val trackerId: String,
    val unit: String,
    val total: Double,
    val parts: List<EventGroup>,
) : DayEvent {
    override val first: Instant get() = parts.minOf { it.first }
    override val last: Instant get() = parts.maxOf { it.last }
}

/**
 * These lines with each amount tracker's ([isAmount], e.g. millilitres drunk) folded into one
 * [EventTotal], where the first of its lines was. A tracker whose entries lack a value or mix units
 * keeps its lines, as there is no one sum to show.
 */
fun List<EventGroup>.totalled(isAmount: (trackerId: String) -> Boolean): List<DayEvent> {
    val byTracker = groupBy { it.trackerId }
    val summed =
        byTracker
            .filter { (trackerId, groups) ->
                val points = groups.flatMap { it.points }
                isAmount(trackerId) && points.all { it.value != null } && points.map { it.unit }.distinct().singleOrNull() != null
            }.keys
    val shown = HashSet<String>()
    return mapNotNull { group ->
        when {
            group.trackerId !in summed -> group
            !shown.add(group.trackerId) -> null
            else -> {
                val parts = byTracker.getValue(group.trackerId)
                EventTotal(
                    group.trackerId,
                    parts
                        .first()
                        .points
                        .first()
                        .unit!!,
                    parts.sumOf { it.sum },
                    parts,
                )
            }
        }
    }
}

/**
 * Sorts [points], [diaryDays] and [completions] into the [days], latest first;
 * days with nothing are left out. A day page value belongs to its [DataPoint.day], any other entry
 * to the local day it happened on (in the zone it was recorded in), and a routine to the day of
 * its occurrence. [fieldOrder] are the day page's tracker ids in their order; values of trackers
 * not in it go last.
 */
fun entriesByDay(
    days: ClosedRange<LocalDate>,
    points: List<DataPoint>,
    diaryDays: List<DiaryDay>,
    completions: List<RoutineCompletion>,
    fieldOrder: List<String>,
): List<DayEntries> {
    val inRange = { day: LocalDate -> day in days }
    val (dayValues, events) = points.partition { it.day != null }
    val fieldsByDay = dayValues.filter { inRange(it.day!!) }.groupBy { it.day!! }
    val eventsByDay = events.groupBy { it.at.atZone(it.zone).toLocalDate() }.filterKeys(inRange)
    val diaryByDay = diaryDays.filter { inRange(it.date) && (it.text.isNotBlank() || it.isCompleted) }.associateBy { it.date }
    val routinesByDay = completions.filter { inRange(it.date) }.groupBy { it.date }
    val position = fieldOrder.withIndex().associate { it.value to it.index }
    return (fieldsByDay.keys + eventsByDay.keys + diaryByDay.keys + routinesByDay.keys)
        .sortedDescending()
        .map { date ->
            DayEntries(
                date = date,
                diary = diaryByDay[date],
                fields = fieldsByDay[date].orEmpty().sortedBy { position[it.trackerId] ?: Int.MAX_VALUE },
                events =
                    eventsByDay[date]
                        .orEmpty()
                        .sortedBy { it.at }
                        .groupBy { it.trackerId to it.subType }
                        .map { (key, group) -> EventGroup(key.first, key.second, group) }
                        .sortedBy { it.first },
                routines =
                    routinesByDay[date].orEmpty().sortedWith(
                        compareBy<RoutineCompletion> { it.status != CompletionStatus.DONE }.thenBy { it.doneAt },
                    ),
            )
        }
}
