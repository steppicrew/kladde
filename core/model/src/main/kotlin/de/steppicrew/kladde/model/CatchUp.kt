package de.steppicrew.kladde.model

import java.time.LocalDate

/** How far back days not done of a routine with [Routine.catchUp] are still listed as overdue. */
const val OVERDUE_DAYS = 60

/**
 * The days before [today] of routines that can be caught up ([Routine.catchUp]) that are neither
 * done nor skipped, oldest first, at most [days] back. Skipping one closes it; it can still be done
 * later from the routines tab. Paused, blocked and cancelled days were never due, so they aren't open.
 */
fun RoutinePlan.overdue(
    today: LocalDate,
    days: Int = OVERDUE_DAYS,
): List<Occurrence> {
    if (routines.none { it.catchUp }) return emptyList()
    return (days downTo 1).flatMap { back ->
        day(today.minusDays(back.toLong()), today).filter { it.routine.catchUp && it.status == OccurrenceStatus.MISSED }
    }
}
