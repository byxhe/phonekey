package com.phonekey.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phonekey.core.keyboard.KeyDef
import com.phonekey.core.keyboard.KeyKind
import com.phonekey.core.keyboard.KeyLayout
import com.phonekey.core.keyboard.KeyLayouts
import com.phonekey.hid.HidStatus

/**
 * Landscape: keys fill the screen, with the app's buttons in a rail along the camera cutout's
 * strip. A three-finger sideways swipe moves the trackpad: right → center (keys split) → none.
 * Holding 🖱 turns the whole keyboard into a trackpad; sliding up from 🖱 keeps it that way
 * until 🖱 is tapped again.
 */
@Composable
fun LandscapeScreen(ctx: KeyContext, settings: Settings, status: HidStatus, onSettings: () -> Unit) {
    val skin = ctx.skin
    var page by remember { mutableIntStateOf(0) }
    var fnOn by remember { mutableStateOf(false) }
    var placement by remember { mutableStateOf(settings.trackpadPlacement) }
    var overlayHeld by remember { mutableStateOf(false) }
    var overlayLocked by remember { mutableStateOf(false) }

    val onSwipe: (Int) -> Unit = { direction ->
        ctx.session.releaseKeys()
        val all = TrackpadPlacement.entries
        placement = all[(placement.ordinal + direction + all.size) % all.size]
    }

    // The rail goes on the side with the camera, in the strip the keys can't use anyway.
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val cutout = WindowInsets.displayCutout
    val leftInset = with(density) { cutout.getLeft(density, direction).toDp() }
    val rightInset = with(density) { cutout.getRight(density, direction).toDp() }
    val railOnRight = rightInset > leftInset
    val railWidth = maxOf(if (railOnRight) rightInset else leftInset, MIN_RAIL_WIDTH)

    val rail: @Composable () -> Unit = {
        SideRail(
            railWidth, ctx, settings, status, fnOn, overlayLocked,
            onSettings = onSettings,
            onLayout = {
                ctx.session.releaseKeys()
                page = 0
                fnOn = false
                settings.nextLandscapeLayout()
            },
            onFn = {
                ctx.session.releaseKeys()
                fnOn = !fnOn
            },
            onTrackpadHold = { held ->
                if (held) ctx.session.releaseKeys()
                overlayHeld = held
            },
            onTrackpadLock = { overlayLocked = it },
        )
    }
    Row(
        Modifier
            .fillMaxSize()
            .background(Color(skin.background)),
    ) {
        if (!railOnRight) rail()
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(6.dp),
        ) {
            val overlay = overlayHeld || overlayLocked
            LandscapeKeys(
                ctx, settings.landscapeLayout, page, fnOn, placement, dimmed = overlay,
                onAppKey = { if (it.kind == KeyKind.PAGE) page = it.page },
                onSwipe = onSwipe,
            )
            if (overlay) {
                TrackpadOverlay(
                    ctx,
                    hint = if (overlayLocked) "고정됨 · 🖱 스위치를 누르면 키보드로" else "🖱을 위로 밀면 고정",
                    onSwipe = onSwipe,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        if (railOnRight) rail()
    }
}

@Composable
private fun LandscapeKeys(
    ctx: KeyContext,
    layout: LandscapeLayout,
    page: Int,
    fnOn: Boolean,
    placement: TrackpadPlacement,
    dimmed: Boolean,
    onAppKey: (KeyDef) -> Unit,
    onSwipe: (Int) -> Unit,
) {
    val full = layout == LandscapeLayout.FULL || layout == LandscapeLayout.SPLIT_FULL
    val splitType = layout == LandscapeLayout.SPLIT_FULL || layout == LandscapeLayout.SPLIT_PHONE
    val single: KeyLayout = when {
        fnOn -> KeyLayouts.FUNCTION
        full -> KeyLayouts.FULL
        page == 1 -> KeyLayouts.PHONE_SYMBOLS
        else -> KeyLayouts.PHONE_LETTERS
    }
    val halves: Pair<KeyLayout, KeyLayout> = when {
        fnOn -> KeyLayouts.SPLIT_FUNCTION
        full -> KeyLayouts.SPLIT_LEFT to KeyLayouts.SPLIT_RIGHT
        page == 1 -> KeyLayouts.SPLIT_PHONE_SYMBOLS
        else -> KeyLayouts.SPLIT_PHONE_LETTERS
    }
    // A trackpad in the center splits any keyboard.
    val split = splitType || placement == TrackpadPlacement.CENTER
    val gap = LANDSCAPE_KEY_GAP_DP
    // Dimmed under the trackpad overlay, so it's clear the keys aren't keys right now.
    Row(
        Modifier
            .fillMaxSize()
            .alpha(if (dimmed) OVERLAY_KEY_ALPHA else 1f),
    ) {
        val units: Float
        if (split) {
            val (left, right) = halves
            Keys(left, ctx, Modifier.weight(left.maxUnits).fillMaxHeight(), gap, onAppKey = onAppKey, onSwipe = onSwipe)
            if (placement == TrackpadPlacement.CENTER) {
                Trackpad(
                    ctx,
                    Modifier
                        .weight(CENTER_TRACKPAD_UNITS)
                        .fillMaxHeight()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    onSwipe = onSwipe,
                )
            } else {
                Spacer(Modifier.weight(SPLIT_GAP_UNITS))
            }
            Keys(right, ctx, Modifier.weight(right.maxUnits).fillMaxHeight(), gap, onAppKey = onAppKey, onSwipe = onSwipe)
            units = left.maxUnits + right.maxUnits + SPLIT_GAP_UNITS
        } else {
            Keys(single, ctx, Modifier.weight(single.maxUnits).fillMaxHeight(), gap, onAppKey = onAppKey, onSwipe = onSwipe)
            units = single.maxUnits
        }
        if (placement == TrackpadPlacement.RIGHT) {
            Trackpad(
                ctx,
                Modifier
                    .weight(units * SIDE_TRACKPAD_SHARE)
                    .fillMaxHeight()
                    .padding(start = 8.dp, top = 4.dp, bottom = 4.dp),
                onSwipe = onSwipe,
            )
        }
    }
}

@Composable
private fun SideRail(
    width: Dp,
    ctx: KeyContext,
    settings: Settings,
    status: HidStatus,
    fnOn: Boolean,
    locked: Boolean,
    onSettings: () -> Unit,
    onLayout: () -> Unit,
    onFn: () -> Unit,
    onTrackpadHold: (Boolean) -> Unit,
    onTrackpadLock: (Boolean) -> Unit,
) {
    val skin = ctx.skin
    // Buttons at both ends: the camera sits in the middle of this edge.
    Column(
        Modifier
            .width(width)
            .fillMaxHeight()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Settings, with the connection light on it.
            RailButton(skin, active = false, onClick = onSettings) {
                Text("⚙", fontSize = 18.sp, color = Color(skin.keyText))
                StatusDot(status, Modifier.padding(top = 3.dp))
            }
            RailButton(skin, active = false, onClick = onLayout) {
                Text("⌨", fontSize = 18.sp, color = Color(skin.keyText))
                Text(settings.landscapeLayout.shortLabel, fontSize = 9.sp, maxLines = 1, color = Color(skin.keyText))
            }
            RailButton(skin, active = fnOn, onClick = onFn) {
                Text("Fn", fontSize = 15.sp, color = Color(if (fnOn) skin.specialText else skin.keyText))
            }
        }
        TrackpadSwitch(ctx, locked, onTrackpadHold, onTrackpadLock)
    }
}

@Composable
private fun RailButton(skin: com.phonekey.ui.skin.Skin, active: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(if (active) skin.accent else skin.modFace))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

/**
 * A toggle switch standing on end. Held: the keys are a trackpad. Slide the knob up and let go
 * there to lock it (the switch turns green); slide back down before letting go to not lock.
 * Tap it while locked to unlock.
 */
@Composable
private fun TrackpadSwitch(ctx: KeyContext, locked: Boolean, onHold: (Boolean) -> Unit, onLock: (Boolean) -> Unit) {
    val view = LocalView.current
    var pressed by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    val position = if (pressed) progress else if (locked) 1f else 0f
    val on = position >= 1f
    val knob by animateFloatAsState(position, label = "knob")
    BoxWithConstraints(
        Modifier
            .testTag("trackpadSwitch")
            .fillMaxWidth()
            .height(SWITCH_HEIGHT)
            .clip(RoundedCornerShape(percent = 50))
            .background(if (on) SWITCH_ON else if (ctx.skin.dark) SWITCH_OFF_DARK else SWITCH_OFF_LIGHT)
            .pointerInput(locked) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    ctx.feedback.button(view)
                    if (locked) {
                        onLock(false)
                        waitForUpOrCancellation()
                        return@awaitEachGesture
                    }
                    pressed = true
                    progress = 0f
                    onHold(true)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val next = ((down.position.y - change.position.y) / (LOCK_SLIDE_DP * density)).coerceIn(0f, 1f)
                        if ((next >= 1f) != (progress >= 1f)) ctx.feedback.tick(view)
                        progress = next
                        change.consume()
                    }
                    val lock = progress >= 1f
                    pressed = false
                    onHold(false)
                    if (lock) onLock(true)
                }
            },
    ) {
        val inset = 4.dp
        val size = maxWidth - inset * 2
        val travel = maxHeight - size - inset * 2
        Box(
            Modifier
                .offset { IntOffset(inset.roundToPx(), (inset + travel * (1 - knob)).roundToPx()) }
                .size(size)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (on) "🔒" else "🖱", fontSize = 16.sp)
        }
    }
}

/** The trackpad's width between the split halves, in key units. */
private const val CENTER_TRACKPAD_UNITS = 5f

/** The gap between the halves of a split keyboard with no trackpad between them. */
private const val SPLIT_GAP_UNITS = 0.6f

/** Beside the keyboard, the trackpad takes this share of the keyboard's width. */
private const val SIDE_TRACKPAD_SHARE = 1 / 3f

private const val LANDSCAPE_KEY_GAP_DP = 4f
private const val OVERLAY_KEY_ALPHA = 0.25f
/** How far up to slide the switch's knob to lock the trackpad. */
private const val LOCK_SLIDE_DP = 48f
private val SWITCH_HEIGHT = 112.dp
private val SWITCH_ON = Color(0xFF34C759)
private val SWITCH_OFF_DARK = Color(0xFF48484A)
private val SWITCH_OFF_LIGHT = Color(0xFFC7C7CC)
private val MIN_RAIL_WIDTH = 52.dp
