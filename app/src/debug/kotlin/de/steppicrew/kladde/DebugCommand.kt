package de.steppicrew.kladde

import android.content.Context
import android.content.Intent
import android.util.Log
import de.steppicrew.kladde.model.Ids
import de.steppicrew.kladde.model.SubTypeLabel
import de.steppicrew.kladde.model.SubTypeLabelStatus
import de.steppicrew.kladde.model.TrackerRole
import de.steppicrew.kladde.model.WELLBEING_STATES
import de.steppicrew.kladde.vault.AppVault
import kotlinx.coroutines.flow.first
import java.time.Instant
import de.steppicrew.kladde.diary.R as DiaryR

/**
 * Debug builds only: `adb shell am start -n de.steppicrew.kladde.debug/de.steppicrew.kladde.MainActivity -e cmd <cmd>`.
 * Commands: lock (drops the vault key, as a lost device slot would), gate (asks for the gate again),
 * status, tab:entries, tab:routines, sleep:demo (a made-up night into Health Connect), sleep:show
 * (logs recent nights from Health Connect and their rating), demo:de / demo:en (made-up data for
 * screenshots, only into an empty app), view:list / view:week / view:month (the routines view, read
 * when the screen opens: start with -S), vault:demo (a vault with a made-up passphrase, only where
 * there is none yet: for the screenshot emulator; logs "vault:demo: done"), health:reset (the
 * "Gesundheit" field's name, options and their order back to the defaults; its days stay). Logs
 * under tag "Kladde" without any user content. Returns the tab to show, if the command named one.
 */
object DebugCommand {
    private const val TAG = "Kladde"

    fun handle(
        app: KladdeApp,
        intent: Intent?,
    ): MainTab? {
        val cmd = intent?.getStringExtra("cmd") ?: return null
        intent.removeExtra("cmd")
        val tab = MainTab.entries.firstOrNull { cmd == "tab:${it.name.lowercase()}" }
        when (cmd) {
            "lock" -> app.vault.lock()
            "gate" -> app.gate.close()
            "status" ->
                // Counts only: no names leave the app.
                kotlinx.coroutines.runBlocking {
                    val routines = app.routineRepository.observeAll().first()
                    Log.i(
                        TAG,
                        "status: ${routines.size} routines, ${routines.count {
                            it.inCalendar
                        }} in the calendar, calendar allowed ${app.calendarMirror.isAllowed}",
                    )
                }
            "demo:de", "demo:en" -> DemoData.fill(app, german = cmd == "demo:de")
            "vault:demo" -> demoVault(app)
            "sleep:demo" -> DemoSleep.write(app)
            "sleep:show" -> DemoSleep.show(app)
            "health:reset" -> Thread { resetHealth(app) }.start()
            "view:list", "view:week", "view:month" ->
                app
                    .getSharedPreferences("routines", Context.MODE_PRIVATE)
                    .edit()
                    .putString("view", cmd.removePrefix("view:").uppercase())
                    .commit()
            else -> other(app, cmd, tab)
        }
        Log.i(TAG, "cmd $cmd: vault ${app.vault.state.value}, gate ${if (app.gate.passed) "passed" else "closed"}")
        return tab
    }

    /** A tab, the beer counter demo ([DemoBackfill]), or a cmd nobody knows. */
    private fun other(
        app: KladdeApp,
        cmd: String,
        tab: MainTab?,
    ) {
        if (tab == null && !DemoBackfill.run(app, cmd)) Log.w(TAG, "unknown cmd $cmd")
    }

    /**
     * "Gesundheit" as a new one would be: name, options in their order, and the options' names in
     * the phone's language. Its values keep their option keys, so every day stays as it was.
     */
    private fun resetHealth(app: KladdeApp) {
        val tracker = app.trackerRepository.all().firstOrNull { it.role == TrackerRole.WELLBEING }
        if (tracker == null) {
            Log.i(TAG, "health:reset: no such field")
            return
        }
        val names = app.resources.getStringArray(DiaryR.array.diary_wellbeing_states)
        app.trackerRepository.save(tracker.copy(name = app.getString(DiaryR.string.diary_wellbeing), subTypes = WELLBEING_STATES))
        WELLBEING_STATES.zip(names).forEach { (key, name) ->
            val label = app.subTypeLabelRepository.findByKey(tracker.id, key)
            if (label == null) {
                app.subTypeLabelRepository.recordIfNew(
                    SubTypeLabel(Ids.newId(), tracker.id, key, SubTypeLabelStatus.SPECIFIED, Instant.now(), displayName = name),
                )
            } else {
                app.subTypeLabelRepository.update(label.copy(displayName = name, status = SubTypeLabelStatus.SPECIFIED))
            }
        }
        Log.i(TAG, "health:reset: done")
    }

    /**
     * A vault for the screenshot emulator, so the app gets past "Encrypt your data". Never on a
     * phone with a vault: [AppVault.State.NONE] only. The recovery key is thrown away.
     */
    private fun demoVault(app: KladdeApp) {
        if (app.vault.state.value != AppVault.State.NONE) {
            Log.w(TAG, "vault:demo: refused, there is a vault")
            return
        }
        Thread {
            kotlinx.coroutines.runBlocking { app.vault.create(DEMO_PASSPHRASE.toCharArray()) }
            app.gate.pass()
            Log.i(TAG, "vault:demo: done")
        }.start()
    }

    private const val DEMO_PASSPHRASE = "demo passphrase for screenshots"
}
