package de.robinrehbein.birdy.game.loop

import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.platform.ReminderPermission
import de.robinrehbein.birdy.platform.ReminderPlan
import de.robinrehbein.birdy.platform.Reminders
import de.robinrehbein.birdy.platform.StorageKeys
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The system permission is read on events only, never per frame, and the toggle still follows it. */
class ReminderPermissionCacheTest {
    private class CountingReminders(var permission: ReminderPermission) : Reminders {
        var reads = 0
        var prompts = 0
        var answer: ((Boolean) -> Unit)? = null
        override val permissionState: ReminderPermission get() { reads++; return permission }
        override fun schedule(plan: ReminderPlan) = Unit
        override fun cancelAll() = Unit
        override fun requestPermission(onResult: (Boolean) -> Unit) {
            prompts++
            answer = onResult
        }
    }

    @Test
    fun framesDoNotQueryTheSystemAndResumeRefreshes() {
        val reminders = CountingReminders(ReminderPermission.Denied)
        val h = LoopHarness(
            reminders = reminders,
            stored = mapOf(StorageKeys.REMINDER_ASKED to "1"),
        )
        assertFalse(h.ui.remindersOn)
        val reads = reminders.reads
        h.frames(1.0)
        assertEquals(reads, reminders.reads)

        // Allowed in the system settings meanwhile.
        reminders.permission = ReminderPermission.Granted
        h.post(UiCommand.AppVisible(false))
        h.post(UiCommand.AppVisible(true))
        assertTrue(h.ui.remindersOn)
        // ... and revoked again.
        h.post(UiCommand.AppVisible(false))
        reminders.permission = ReminderPermission.Denied
        h.post(UiCommand.AppVisible(true))
        assertFalse(h.ui.remindersOn)
    }

    @Test
    fun promptAnswerIsPickedUp() {
        val reminders = CountingReminders(ReminderPermission.Denied)
        val h = LoopHarness(reminders = reminders)
        h.startRun()
        h.sim.showGameOver()
        h.frame()
        assertFalse(h.ui.remindersOn)
        reminders.permission = ReminderPermission.Granted
        assertNotNull(reminders.answer).invoke(true)
        h.frame()
        assertTrue(h.ui.remindersOn)
    }
}
