package de.steppicrew.kladde

import android.util.Log
import de.steppicrew.adx.AdxOrigin
import de.steppicrew.adx.AdxStreamDecision
import de.steppicrew.adx.AdxStreamProposal
import de.steppicrew.adx.AdxUpsert
import de.steppicrew.adx.receiver.AdxConsent
import de.steppicrew.adx.receiver.AdxConsentState
import de.steppicrew.adx.receiver.AdxStreamGrant
import de.steppicrew.kladde.adx.KladdeAdxStore
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Debug only: plays a beer counter sending today's beers into Kladde, to see the backfill
 * safeguard on a phone without the real Beer Counter. `adx:live` sends three beers live under
 * random ids, as Beer Counter does; `adx:backfill` sends them again from its "history" under the
 * ids it would derive after losing them, plus one more it never sent live. Afterwards the day
 * page shows four beers, not seven. The sender is a made-up package, apart from the real one.
 */
internal object DemoBackfill {
    private const val TAG = "Kladde"
    private const val SENDER = "de.steppicrew.beercounter.demo"
    private const val STREAM = "drinks.beer"
    private const val SUB = "pils"
    private val LIVE = listOf(LocalTime.of(19, 0), LocalTime.of(20, 30), LocalTime.of(21, 45))
    private val EARLIER = LocalTime.of(18, 15)

    /** Runs `adx:live` or `adx:backfill`; false for any other [cmd]. */
    fun run(
        app: KladdeApp,
        cmd: String,
    ): Boolean {
        if (cmd != "adx:live" && cmd != "adx:backfill") return false
        Thread { sendFor(app, cmd) }.start()
        return true
    }

    private fun sendFor(
        app: KladdeApp,
        cmd: String,
    ) {
        val ops =
            if (cmd == "adx:live") {
                LIVE.map { time ->
                    op(
                        java.util.UUID
                            .randomUUID()
                            .toString(),
                        time,
                    )
                }
            } else {
                (LIVE + EARLIER).map { time -> op("$SUB@${at(time).toEpochMilli()}", time).copy(origin = AdxOrigin.BACKFILL) }
            }
        send(app, ops)
    }

    private fun at(time: LocalTime) =
        LocalDate
            .now()
            .atTime(time)
            .atZone(ZoneId.systemDefault())
            .toInstant()

    private fun op(
        id: String,
        time: LocalTime,
    ) = AdxUpsert(STREAM, id, 1, at(time), ZoneId.systemDefault(), value = 1.0, sub = SUB)

    private fun send(
        app: KladdeApp,
        ops: List<AdxUpsert>,
    ) {
        val proposal = AdxStreamProposal(STREAM, "Bier", "counter", "count")
        val grant = AdxStreamGrant(proposal, AdxStreamDecision.ACCEPTED)
        val consent = AdxConsent(SENDER, "demo", "Beer Counter (Demo)", AdxConsentState.APPROVED, mapOf(STREAM to grant))
        val store = KladdeAdxStore(app.vault, app.trackerRepository, app.dataPointRepository, app.subTypeLabelRepository)
        // As the receiver does: an op whose rev isn't newer than what is stored is left alone.
        val sent = ops.filter { (store.currentRev(consent, grant, it.id) ?: 0) < it.rev }
        sent.forEach { store.upsert(consent, grant, it) }
        val today = kotlinx.coroutines.runBlocking { app.dataPointRepository.observeBetween(LocalDate.now(), LocalDate.now()).first() }
        Log.i(TAG, "adx demo: ${sent.size} of ${ops.size} sent, beers today ${today.count { it.source?.packageName == SENDER }}")
    }
}
