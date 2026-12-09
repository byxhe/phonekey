package com.phonekey.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phonekey.core.remote.ShortsRemote
import com.phonekey.hid.HidStatus
import com.phonekey.hid.MouseSender

/**
 * A remote for short videos (Reels, Shorts, TikTok) on the receiver: tap for the next video,
 * double-tap for the previous one, or use this phone's volume keys (down = next, up = previous).
 * Each is a mouse swipe on the receiver from its pointer, which the user places once with the
 * keyboard screen's trackpad; see [ShortsRemote].
 */
@Composable
fun RemoteScreen(
    ctx: KeyContext,
    status: HidStatus,
    mouse: MouseSender,
    onVolumeKeys: ((((Boolean) -> Unit)?) -> Unit),
    onExit: () -> Unit,
) {
    val skin = ctx.skin
    val view = LocalView.current
    var last by remember { mutableStateOf<Boolean?>(null) }
    var count by remember { mutableIntStateOf(0) }
    val flash = remember { Animatable(0f) }

    val go: (Boolean) -> Unit = { next ->
        mouse.script(ShortsRemote.swipe(next))
        ctx.feedback.button(view)
        last = next
        count++
    }
    // The volume keys work only while this screen is up.
    DisposableEffect(Unit) {
        onVolumeKeys(go)
        onDispose { onVolumeKeys(null) }
    }
    LaunchedEffect(count) {
        if (count == 0) return@LaunchedEffect
        flash.snapTo(1f)
        flash.animateTo(0f)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(skin.background))
            .safeDrawingPadding()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusDot(status)
            Text("숏츠 리모컨", color = Color(skin.onBackground), fontSize = 16.sp, modifier = Modifier.weight(1f))
            Button(onClick = onExit) { Text("나가기") }
        }
        // The whole pad is the button.
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(skin.padFace))
                .border(1.dp, Color(skin.padEdge), RoundedCornerShape(24.dp))
                .pointerInput(go) { detectTapGestures(onTap = { go(true) }, onDoubleTap = { go(false) }) },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    when (last) {
                        true -> "▲ 다음"
                        false -> "▼ 이전"
                        null -> "▲"
                    },
                    color = Color(skin.accent), fontSize = 44.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.alpha(if (last == null) 0.35f else 0.35f + 0.65f * flash.value),
                )
                Text(
                    "탭: 다음 영상 · 두 번 탭: 이전 영상\n볼륨 ▼ 다음 · 볼륨 ▲ 이전",
                    color = Color(skin.padText), fontSize = 14.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }

        Text(
            "넘기기는 수신폰 커서 자리에서 시작하고, 넘긴 뒤 커서는 그 자리로 돌아옵니다. 처음 한 번 키보드 화면의 트랙패드로 커서를 영상 가운데에 놓아 두세요.",
            color = Color(skin.padText), fontSize = 12.sp,
        )
    }
}

