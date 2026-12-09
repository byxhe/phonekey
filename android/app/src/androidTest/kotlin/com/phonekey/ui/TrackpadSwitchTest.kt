package com.phonekey.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.center
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.phonekey.PhoneKeyApp
import com.phonekey.hid.HidStatus
import com.phonekey.hid.PointerSink
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The landscape 🖱 switch: hold it and use the keys as a trackpad with another finger; slide to lock. */
@RunWith(AndroidJUnit4::class)
class TrackpadSwitchTest {
    @get:Rule
    val compose = createComposeRule()

    private class Recorder : PointerSink {
        var moved = 0f
        override fun move(dx: Float, dy: Float) { moved += kotlin.math.abs(dx) + kotlin.math.abs(dy) }
        override fun scroll(dxDp: Float, dyDp: Float) = Unit
        override fun press(button: Int) = Unit
        override fun release(button: Int) = Unit
        override fun click(button: Int) = Unit
    }

    private val recorder = Recorder()
    private var switch = Offset.Zero
    private var keys = Offset.Zero

    @Before
    fun setUp() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as PhoneKeyApp
        val settings = Settings(app)
        val ctx = KeyContext(KeyboardSession(app), app.feedback, recorder, settings.skin, mac = false, capsOn = false, sensitivity = 1f)
        compose.setContent { LandscapeScreen(ctx, settings, HidStatus.Stopped, onSettings = {}) }
        val bounds = compose.onNodeWithTag("trackpadSwitch").fetchSemanticsNode().boundsInRoot
        switch = bounds.center
        val root = compose.onRoot().fetchSemanticsNode().size
        keys = Offset(root.width * 0.5f, root.height * 0.5f)
    }

    private fun overlayShown() = compose.onAllNodesWithTagCount("trackpadOverlay") > 0

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTagCount(tag: String) =
        onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().size

    @Test
    fun holdingTheSwitchLetsAnotherFingerUseTheTrackpad() {
        compose.onRoot().performTouchInput { down(0, switch) }
        compose.waitForIdle()
        assertTrue("overlay while held", overlayShown())
        compose.onRoot().performTouchInput {
            down(1, keys)
            repeat(10) { moveBy(1, Offset(20f, 0f)) }
            up(1)
        }
        compose.waitForIdle()
        assertTrue("moved ${recorder.moved}", recorder.moved > 0f)
        compose.onRoot().performTouchInput { up(0) }
        compose.waitForIdle()
        assertTrue("overlay gone after release", !overlayShown())
    }

    @Test
    fun slideUpLocksAndTapUnlocks() {
        compose.onRoot().performTouchInput {
            down(0, switch)
            repeat(10) { moveBy(0, Offset(0f, -30f)) }
            up(0)
        }
        compose.waitForIdle()
        assertTrue("locked", overlayShown())
        compose.onRoot().performTouchInput { down(0, switch); up(0) }
        compose.waitForIdle()
        assertTrue("unlocked", !overlayShown())
    }

    @Test
    fun slidingBackDownDoesNotLock() {
        compose.onRoot().performTouchInput {
            down(0, switch)
            repeat(10) { moveBy(0, Offset(0f, -30f)) }
            repeat(10) { moveBy(0, Offset(0f, 30f)) }
            up(0)
        }
        compose.waitForIdle()
        assertTrue("back to keys", !overlayShown())
    }
}
