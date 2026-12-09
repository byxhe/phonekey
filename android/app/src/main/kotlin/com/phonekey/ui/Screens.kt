package com.phonekey.ui

import android.bluetooth.BluetoothDevice
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.phonekey.core.InputMode
import com.phonekey.core.keyboard.KeyDef
import com.phonekey.core.keyboard.KeyLayout
import com.phonekey.hid.HidStatus
import com.phonekey.hid.PointerSink
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.phonekey.ui.skin.Skin
import com.phonekey.ui.widget.KeyboardView
import com.phonekey.ui.widget.TrackpadDriver
import com.phonekey.ui.widget.TrackpadView

class ScreenActions(
    val start: () -> Unit,
    val stop: () -> Unit,
    val discoverable: () -> Unit,
    val connect: (BluetoothDevice) -> Unit,
    val disconnect: () -> Unit,
    val bondedDevices: () -> List<BluetoothDevice>,
)

/** What every key and trackpad view needs, rebuilt whenever one of these changes. */
class KeyContext(
    val session: KeyboardSession,
    val feedback: KeyFeedback,
    val mouse: PointerSink,
    val skin: Skin,
    /** Show Mac modifiers (⌃ ⌥ ⌘) in Mac order. */
    val mac: Boolean,
    val capsOn: Boolean,
    val sensitivity: Float,
)

@Composable
fun Keys(
    layout: KeyLayout,
    ctx: KeyContext,
    modifier: Modifier,
    keyGapDp: Float = 2.5f,
    fnOn: Boolean = false,
    onAppKey: (KeyDef) -> Unit = {},
    onSwipe: (Int) -> Unit = {},
) {
    val keys = remember(layout, ctx.mac) { if (ctx.mac) layout.forMac() else layout }
    AndroidView(
        factory = { context -> KeyboardView(context) },
        update = { view ->
            view.listener = object : KeyboardView.Listener {
                override fun onKeyDown(key: KeyDef) = ctx.session.keyDown(key)

                override fun onKeyUp(key: KeyDef) {
                    ctx.session.keyUp(key)
                    if (key.code == 0) onAppKey(key)
                }

                override fun onSwipe(direction: Int) = onSwipe(direction)
            }
            view.feedback = ctx.feedback
            view.layout = keys
            view.skin = ctx.skin
            view.koreanLabels = ctx.session.receiverMode == InputMode.KOREAN
            view.activeModifiers = ctx.session.activeModifiers
            view.capsOn = ctx.capsOn
            view.fnOn = fnOn
            view.keyGapDp = keyGapDp
        },
        modifier = modifier,
    )
}

@Composable
fun Trackpad(ctx: KeyContext, modifier: Modifier, onSwipe: (Int) -> Unit = {}) {
    AndroidView(
        factory = { context -> TrackpadView(context).also { it.showButtons = false } },
        update = { view ->
            view.mouse = ctx.mouse
            view.feedback = ctx.feedback
            view.skin = ctx.skin
            view.sensitivity = ctx.sensitivity
            view.onSwipe = onSwipe
        },
        modifier = modifier,
    )
}

/**
 * A see-through trackpad over the keys. Compose rather than a View: a View only gets a touch
 * whose gesture started inside it, and this one is used by a second finger while the first holds
 * the 🖱 button elsewhere on the screen.
 */
@Composable
fun TrackpadOverlay(ctx: KeyContext, hint: String, onSwipe: (Int) -> Unit, modifier: Modifier) {
    val view = LocalView.current
    val driver = remember { TrackpadDriver() }
    driver.mouse = ctx.mouse
    driver.feedback = ctx.feedback
    driver.view = view
    driver.sensitivity = ctx.sensitivity
    driver.onSwipe = onSwipe
    val skin = ctx.skin
    Box(
        modifier
            .testTag("trackpadOverlay")
            .clip(RoundedCornerShape(16.dp))
            .background(Color(skin.padFace).copy(alpha = 0.35f))
            .border(2.5.dp, Color(skin.accent), RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                coroutineScope {
                    launch {
                        while (true) {
                            delay(TrackpadDriver.TICK_MS)
                            if (driver.isTouched) driver.tick(SystemClock.uptimeMillis())
                        }
                    }
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            for (change in event.changes) {
                                val id = change.id.value.toInt()
                                val x = change.position.x / density
                                val y = change.position.y / density
                                when {
                                    change.changedToDownIgnoreConsumed() -> driver.down(id, x, y, change.uptimeMillis)
                                    change.changedToUpIgnoreConsumed() -> driver.up(id, change.uptimeMillis)
                                    change.pressed -> driver.move(id, x, y, change.uptimeMillis)
                                }
                                change.consume()
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("트랙패드 모드", color = Color(skin.onBackground), fontSize = 18.sp)
            Text(hint, color = Color(skin.padText), fontSize = 12.sp)
        }
    }
}

@Composable
fun ModeBadge(mode: InputMode, skin: Skin, onClick: () -> Unit) {
    Text(
        if (mode == InputMode.KOREAN) "한" else "A",
        color = Color(skin.specialText),
        fontSize = 14.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(skin.specialFace))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
fun StatusDot(status: HidStatus, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(10.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(if (status is HidStatus.Connected) CONNECTED else DISCONNECTED),
    )
}

private val CONNECTED = Color(0xFF2EB67D)
private val DISCONNECTED = Color(0xFFE5484D)

@Composable
fun SkinSwatch(skin: Skin, selected: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        Box(
            Modifier
                .size(width = 64.dp, height = 44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(skin.background))
                .border(if (selected) 3.dp else 1.dp, if (selected) Color(skin.accent) else Color.Gray, RoundedCornerShape(8.dp))
                .padding(6.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.align(Alignment.Center)) {
                listOf(skin.keyFace, skin.modFace, skin.specialFace).forEach {
                    Box(
                        Modifier
                            .size(14.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(it)),
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(skin.name, fontSize = 12.sp)
    }
}

@Composable
fun ConnectionCard(status: HidStatus, actions: ScreenActions) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(statusText(status), style = MaterialTheme.typography.titleMedium)
            when (status) {
                HidStatus.Stopped, is HidStatus.Unavailable -> Button(onClick = actions.start) { Text("키보드 모드 시작") }
                HidStatus.Blocked -> {
                    Text("다른 블루투스 키보드 앱(BLEK, Cordless 등)이 사용 중입니다. 그 앱을 종료하거나 설정에서 강제 중지한 뒤, 또는 블루투스를 껐다 켠 뒤 다시 시도하세요.")
                    Button(onClick = actions.start) { Text("다시 시도") }
                }
                HidStatus.Registering, is HidStatus.Connecting -> Unit
                HidStatus.Ready -> {
                    Text("처음이라면: 이 폰을 검색 가능하게 한 뒤, 수신 기기의 설정 > 블루투스에서 이 폰을 찾아 페어링하세요.")
                    OutlinedButton(onClick = actions.discoverable) { Text("2분간 검색 허용") }
                    val devices = remember { actions.bondedDevices() }
                    if (devices.isNotEmpty()) Text("페어링된 기기에 연결", style = MaterialTheme.typography.labelLarge)
                    devices.forEach { device ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            @Suppress("MissingPermission")
                            Text(device.name ?: device.address, Modifier.weight(1f))
                            TextButton(onClick = { actions.connect(device) }) { Text("연결") }
                        }
                    }
                }
                is HidStatus.Connected -> OutlinedButton(onClick = actions.disconnect) { Text("연결 끊기") }
            }
            if (status !is HidStatus.Stopped && status !is HidStatus.Unavailable) {
                TextButton(onClick = actions.stop) { Text("키보드 모드 끄기") }
            }
        }
    }
}

fun statusText(status: HidStatus): String = when (status) {
    HidStatus.Stopped -> "꺼짐"
    is HidStatus.Unavailable -> status.reason
    HidStatus.Registering -> "블루투스 키보드로 등록 중…"
    HidStatus.Blocked -> "다른 앱이 블루투스 키보드 기능을 쓰고 있음"
    HidStatus.Ready -> "연결 대기 중"
    is HidStatus.Connecting -> "${status.name}에 연결 중…"
    is HidStatus.Connected -> "${status.name}에 연결됨"
}

