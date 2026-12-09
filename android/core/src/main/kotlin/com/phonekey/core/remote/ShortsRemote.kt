package com.phonekey.core.remote

import com.phonekey.core.hid.MouseReport

/**
 * A remote for short videos (Reels, Shorts, TikTok) on the receiver: the mouse swipes the video
 * the way a finger would, from wherever the receiver's pointer is. A mouse can't be sent to a
 * screen position, only moved (and receivers accelerate it), so the user places the pointer once;
 * every swipe returns it there. Arrow and page keys move between Instagram's tabs instead, and the
 * receivers tried ignored the wheel and a HID touch screen, so a mouse swipe is the one method.
 */
object ShortsRemote {
    /**
     * Total pointer travel of one swipe, in mouse counts, and the reports it's spread over: long
     * and fast enough for Reels to change video. Kept away from the screen-edge gestures (home,
     * notifications) by starting from the middle of the screen.
     */
    private const val SWIPE_COUNTS = 240
    private const val SWIPE_STEPS = 8

    /**
     * Mouse reports, in order, for a swipe to the next (up) or previous (down) video: the left
     * button held while the pointer moves, then the pointer moved back with the button up at the
     * same speed, so the receiver's acceleration is the same both ways and it ends where it was.
     */
    fun swipe(next: Boolean): List<ByteArray> {
        // Next video: content moves up, so the pointer drags up.
        val step = (if (next) -1 else 1) * SWIPE_COUNTS / SWIPE_STEPS
        return buildList {
            add(MouseReport.of(MouseReport.LEFT))
            repeat(SWIPE_STEPS) { add(MouseReport.of(MouseReport.LEFT, dy = step)) }
            add(MouseReport.of(0))
            repeat(SWIPE_STEPS) { add(MouseReport.of(0, dy = -step)) }
        }
    }
}
