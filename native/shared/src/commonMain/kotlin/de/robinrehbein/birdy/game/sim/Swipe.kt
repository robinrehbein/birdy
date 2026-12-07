package de.robinrehbein.birdy.game.sim

import de.robinrehbein.birdy.game.Tuning

/**
 * Swipe & touch disambiguation tracker: armed on pointerdown, consumed by the first qualifying
 * sideways swipe (cancelling any pending touch-down flap), or flushed as a flap on release /
 * timer expiry. Also holds a short horizontal swipe buffer for rapid transitions.
 */
class SwipeState {
    var done = true
    /** Lane at touch start. */
    var lane = 0
    /** Vertical speed before the touch's own tap. */
    var vy = 0.0
    /** True while touch-down flap is waiting to see if the touch becomes a sideways swipe. */
    var flapPending = false
    /** Remaining seconds before a pending touch-down flap commits automatically. */
    var flapDeferTimer = 0.0
    /** Buffered horizontal swipe direction (-1, +1, or 0) awaiting execution. */
    var bufferedDir = 0
    /** Remaining lifetime of [bufferedDir] in seconds. */
    var bufferTimer = 0.0

    fun arm(done: Boolean, lane: Int, vy: Double, deferFlap: Boolean = false) {
        this.done = done
        this.lane = lane
        this.vy = vy
        this.flapPending = deferFlap
        this.flapDeferTimer = if (deferFlap) Tuning.FLAP_DEFER_TIME else 0.0
    }

    fun buffer(dir: Int, duration: Double = Tuning.SWIPE_BUFFER_TIME) {
        if (dir == 0) return
        bufferedDir = dir
        bufferTimer = duration
    }

    fun clear() {
        done = true
        flapPending = false
        flapDeferTimer = 0.0
        bufferedDir = 0
        bufferTimer = 0.0
    }
}
