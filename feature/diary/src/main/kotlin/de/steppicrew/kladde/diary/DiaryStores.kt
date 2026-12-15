package de.steppicrew.kladde.diary

import de.steppicrew.kladde.data.DataPointRepository
import de.steppicrew.kladde.data.DiaryRepository
import de.steppicrew.kladde.data.HiddenStreamRepository
import de.steppicrew.kladde.data.SubTypeLabelRepository
import de.steppicrew.kladde.data.TrackerRepository
import de.steppicrew.kladde.model.DataPoint
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate

/** Where the day page reads and writes. */
@Suppress("LongParameterList") // One store each.
class DiaryStores(
    val trackers: TrackerRepository,
    val points: DataPointRepository,
    val diary: DiaryRepository,
    /** The names of choice fields' options ([LocalOptionNames]). */
    val labels: SubTypeLabelRepository,
    /** Called after the user completed [LocalDate]'s page: ticks off the routines linked to it. */
    val onCompleted: suspend (LocalDate) -> Unit = {},
    /** Sleep from Health Connect, if the user allows it. */
    val sleep: HealthConnectSleep? = null,
    /** Streams of other apps the user turned off under "Andere Apps". */
    val hidden: HiddenStreamRepository? = null,
)

/** The data points from [from] to [until], without entries of streams the user turned off. */
internal fun DiaryStores.observeShownBetween(
    from: LocalDate,
    until: LocalDate,
): Flow<List<DataPoint>> =
    combine(points.observeBetween(from, until), hidden?.observe() ?: flowOf(emptySet())) { all, off ->
        if (off.isEmpty()) all else all.filter { p -> p.source?.let { (it.packageName to it.stream) in off } != true }
    }
