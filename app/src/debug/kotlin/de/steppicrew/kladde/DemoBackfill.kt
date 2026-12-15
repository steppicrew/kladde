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

    /** Runs `adx:live`, `adx:backfill` or `adx:drinks`; false for any other [cmd]. */
    fun run(
        app: KladdeApp,
        cmd: String,
    ): Boolean {
        val job: (() -> Unit) =
            when (cmd) {
                "adx:drinks" -> ({ sendDrinks(app) })
                "adx:live", "adx:backfill" -> ({ sendFor(app, cmd) })
                else -> return false
            }
        Thread(job).start()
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

    /**
     * `adx:drinks`: a made-up drinks app sends today's drinks in ml (as Schlabber does), which the day
     * page shows as one total ("Getrunken 2,6 l") with the drinks on tap.
     */
    @Suppress("MagicNumber") // made-up drinks
    private fun sendDrinks(app: KladdeApp) {
        val drinks =
            listOf(
                Triple(LocalTime.of(7, 30), "latte", 300.0),
                Triple(LocalTime.of(8, 10), "water", 250.0),
                Triple(LocalTime.of(10, 0), "latte", 300.0),
                Triple(LocalTime.of(12, 5), "water", 750.0),
                Triple(LocalTime.of(15, 20), "water", 500.0),
            )
        val stream = "intake.volume"
        val proposal = AdxStreamProposal(stream, "Getrunken", "quantity", "ml")
        val grant = AdxStreamGrant(proposal, AdxStreamDecision.ACCEPTED)
        val sender = "de.steppicrew.drinks.demo"
        val consent = AdxConsent(sender, "demo", "Drinks (Demo)", AdxConsentState.APPROVED, mapOf(stream to grant))
        val store = KladdeAdxStore(app.vault, app.trackerRepository, app.dataPointRepository, app.subTypeLabelRepository)
        drinks.forEach { (time, sub, ml) ->
            store.upsert(
                consent,
                grant,
                AdxUpsert(stream, "$sub@${at(time).toEpochMilli()}", 1, at(time), ZoneId.systemDefault(), value = ml, sub = sub),
            )
        }
        Log.i(TAG, "adx demo: ${drinks.size} drinks sent")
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
