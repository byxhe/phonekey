package com.phonekey.ui

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phonekey.core.hid.MouseReport
import com.phonekey.core.mouse.GyroMouse
import com.phonekey.hid.HidStatus
import kotlin.math.abs

/**
 * The phone as a mouse held in the hand: turning the wrist moves the pointer (gyroscope), the
 * front edge has the buttons and a scroll strip, and the rest is a palm rest that does nothing.
 */
@Composable
fun MouseScreen(ctx: KeyContext, settings: Settings, status: HidStatus, onExit: () -> Unit) {
    val skin = ctx.skin
    val context = LocalContext.current
    var paused by remember { mutableStateOf(false) }
    val gyro = remember { GyroMouse() }
    gyro.sensitivity = settings.gyroSensitivity
    val sensorManager = remember { context.getSystemService(SensorManager::class.java) }
    val sensor = remember { sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE) }

    DisposableEffect(paused, sensor) {
        val listener = object : SensorEventListener {
            private var last = 0L

            override fun onSensorChanged(event: SensorEvent) {
                if (last != 0L) {
                    val (dx, dy) = gyro.update(event.values[0], event.values[2], (event.timestamp - last) / 1e9f)
                    if (dx != 0f || dy != 0f) ctx.mouse.move(dx, dy)
                }
                last = event.timestamp
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (!paused && sensor != null) sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sensorManager.unregisterListener(listener) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(skin.background))
            .safeDrawingPadding()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusDot(status)
            Text("에어 마우스", color = Color(skin.onBackground), fontSize = 16.sp, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { paused = !paused }) { Text(if (paused) "다시 움직이기" else "일시정지") }
            Button(onClick = onExit) { Text("나가기") }
        }
        if (sensor == null) Text("이 폰에는 자이로 센서가 없어 커서를 움직일 수 없습니다.", color = Color(0xFFE5484D))

        // The front of the "mouse": where the fingers rest.
        Row(
            Modifier
                .fillMaxWidth()
                .weight(0.45f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MouseButton("왼쪽 클릭", MouseReport.LEFT, ctx, Modifier.weight(1f))
            ScrollWheel(ctx, Modifier.width(72.dp).fillMaxHeight())
            MouseButton("오른쪽 클릭", MouseReport.RIGHT, ctx, Modifier.weight(1f))
        }

        // Touches here do nothing, so the hand can rest on the screen.
        Box(
            Modifier
                .fillMaxWidth()
                .weight(0.55f)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(skin.padFace))
                .border(1.dp, Color(skin.padEdge), RoundedCornerShape(24.dp))
                .pointerInput(Unit) { detectTapGestures { } },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (paused) "일시정지됨\n\n위의 [다시 움직이기]를 누르세요" else
                    "손바닥 받침\n눌러도 아무 동작도 하지 않습니다\n\n화면이 위로, 윗부분이 앞으로 가게 쥐고\n손목을 좌우로 돌리면 좌우로,\n앞을 들었다 내리면 위아래로 움직입니다",
                color = Color(skin.padText), fontSize = 14.sp, textAlign = TextAlign.Center,
            )
        }
    }
}

/** Held down while touched, so a drag works: hold, then turn the wrist. */
@Composable
private fun MouseButton(label: String, button: Int, ctx: KeyContext, modifier: Modifier) {
    val view = LocalView.current
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(if (pressed) ctx.skin.keyPressed else ctx.skin.modFace))
            .pointerInput(button) {
                detectTapGestures(onPress = {
                    pressed = true
                    ctx.mouse.press(button)
                    ctx.feedback.button(view)
                    tryAwaitRelease()
                    ctx.mouse.release(button)
                    pressed = false
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color(ctx.skin.keyText), fontSize = 16.sp)
    }
}

/** Drag up or down to scroll; a tap is a middle click. */
@Composable
private fun ScrollWheel(ctx: KeyContext, modifier: Modifier) {
    val view = LocalView.current
    val skin = ctx.skin
    var offset by remember { mutableStateOf(0f) }
    Box(
        modifier
            .clip(RoundedCornerShape(36.dp))
            .background(Color(skin.keyFace))
            .border(1.dp, Color(skin.padEdge), RoundedCornerShape(36.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var last = down.position
                    var travelled = 0f
                    var steps = 0f
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (travelled < TAP_SLOP_DP * density && change.uptimeMillis - down.uptimeMillis < TAP_MS) {
                                ctx.mouse.click(MouseReport.MIDDLE)
                                ctx.feedback.button(view)
                            }
                            break
                        }
                        val dy = change.position.y - last.y
                        last = change.position
                        travelled += abs(dy)
                        ctx.mouse.scroll(0f, dy / density)
                        offset = (offset + dy) % (RIDGE_DP * density)
                        steps += dy / density
                        if (abs(steps) >= RIDGE_DP) {
                            steps = 0f
                            ctx.feedback.tick(view)
                        }
                        change.consume()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Ridges that roll with the finger, like a wheel.
        Canvas(Modifier.fillMaxSize().padding(vertical = 16.dp, horizontal = 18.dp)) {
            val gap = RIDGE_DP * density
            var y = offset.mod(gap)
            while (y < size.height) {
                drawLine(Color(skin.padEdge), Offset(0f, y), Offset(size.width, y), strokeWidth = 2 * density)
                y += gap
            }
        }
        Text("스크롤", color = Color(skin.keySubText), fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).height(16.dp))
    }
}

private const val TAP_SLOP_DP = 8f
private const val TAP_MS = 250L
private const val RIDGE_DP = 14f
