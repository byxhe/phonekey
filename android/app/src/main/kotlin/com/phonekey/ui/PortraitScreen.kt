package com.phonekey.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phonekey.core.keyboard.KeyKind
import com.phonekey.core.keyboard.KeyLayouts
import com.phonekey.hid.HidStatus

/** Portrait: trackpad on top, then the key bar, then PhoneKey's Gboard-shaped keyboard. */
@Composable
fun PortraitScreen(ctx: KeyContext, settings: Settings, status: HidStatus, onSettings: () -> Unit) {
    val skin = ctx.skin
    var fnOn by remember { mutableStateOf(false) }
    var page by remember { mutableIntStateOf(0) }
    val rows = if (settings.numberRow) 5 else 4
    Column(
        Modifier
            .fillMaxSize()
            .background(Color(skin.background))
            .safeDrawingPadding(),
    ) {
        TopBar(ctx, status, onSettings)
        Trackpad(
            ctx,
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
        )
        Spacer(Modifier.height(6.dp))
        Keys(
            if (fnOn) KeyLayouts.SPECIAL_FN else KeyLayouts.SPECIAL, ctx,
            Modifier
                .fillMaxWidth()
                .height(88.dp),
            fnOn = fnOn,
            onAppKey = { if (it.kind == KeyKind.FN_TOGGLE) fnOn = !fnOn },
        )
        Keys(
            when (page) {
                1 -> KeyLayouts.GBOARD_SYMBOLS
                2 -> KeyLayouts.GBOARD_SYMBOLS_2
                else -> if (settings.numberRow) KeyLayouts.GBOARD_LETTERS_NUMBERS else KeyLayouts.GBOARD_LETTERS
            },
            ctx,
            // Same height on every page, so the keys don't jump when switching.
            Modifier
                .fillMaxWidth()
                .height(ROW_HEIGHT * rows)
                .padding(bottom = 4.dp),
            onAppKey = { if (it.kind == KeyKind.PAGE) page = it.page },
        )
    }
}

private val ROW_HEIGHT = 56.dp

@Composable
private fun TopBar(ctx: KeyContext, status: HidStatus, onSettings: () -> Unit) {
    val onBackground = Color(ctx.skin.onBackground)
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StatusDot(status)
        Text(
            statusText(status), color = onBackground, fontSize = 14.sp, maxLines = 1,
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onSettings),
        )
        ctx.session.notice?.let { Text("!", color = Color(0xFFE5484D), fontWeight = FontWeight.Bold) }
        // Tells the app which language the receiver is in, if it got out of step; sends nothing.
        ModeBadge(ctx.session.receiverMode, ctx.skin) { ctx.session.selectReceiverMode(ctx.session.receiverMode.toggled()) }
        Text(
            "⚙", color = onBackground, fontSize = 22.sp,
            modifier = Modifier
                .clickable(onClick = onSettings)
                .padding(2.dp),
        )
    }
}
