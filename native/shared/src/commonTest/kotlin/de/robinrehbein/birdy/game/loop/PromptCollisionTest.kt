package de.robinrehbein.birdy.game.loop

import de.robinrehbein.birdy.game.UiCommand
import de.robinrehbein.birdy.game.UiEffect
import de.robinrehbein.birdy.platform.ReminderPermission
import de.robinrehbein.birdy.platform.ReminderPlan
import de.robinrehbein.birdy.platform.Reminders
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The notification prompt and the review prompt never open at the same game over. */
class PromptCollisionTest {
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

    private fun finish(h: LoopHarness, score: Int): List<UiEffect> {
        h.state.score = score
        h.sim.showGameOver()
        h.frames(0.5)
        return generateSequence { h.game.pollEffect() }.toList()
    }

    @Test
    fun notificationPromptWaitsWhenTheReviewIsDueAtTheThirdRun() {
        val reminders = CountingReminders(ReminderPermission.Denied)
        val h = LoopHarness(progressJson = """{"best":5,"runs":1,"tutorialDone":true}""", reminders = reminders)
        h.startRun()
        assertFalse(UiEffect.RequestReview in finish(h, 10))
        h.post(UiCommand.Restart)
        // Third run and second new record at once.
        assertTrue(UiEffect.RequestReview in finish(h, 20))
        assertEquals(0, reminders.prompts)
        h.post(UiCommand.Restart)
        assertFalse(UiEffect.RequestReview in finish(h, 3))
        assertEquals(1, reminders.prompts, "asked at the next game over")
    }
}
