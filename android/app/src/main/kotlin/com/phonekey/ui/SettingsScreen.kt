package com.phonekey.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.phonekey.R
import androidx.compose.ui.unit.dp
import com.phonekey.core.InputMode
import com.phonekey.hid.HidStatus
import com.phonekey.ui.skin.Skins

@Composable
fun SettingsScreen(
    session: KeyboardSession,
    settings: Settings,
    status: HidStatus,
    actions: ScreenActions,
    onKeyboard: () -> Unit,
    onMouse: () -> Unit,
    onRemote: () -> Unit,
) {
    MaterialTheme(colorScheme = if (settings.skin.dark) darkColorScheme() else lightColorScheme()) {
        Surface(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                KeycapLogo(stringResource(R.string.app_name))
                // The three ways to use the phone, the same size side by side.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModeButton("키보드", primary = true, onClick = onKeyboard, modifier = Modifier.weight(1f))
                    ModeButton("마우스", primary = false, onClick = onMouse, modifier = Modifier.weight(1f))
                    ModeButton("리모컨", primary = false, onClick = onRemote, modifier = Modifier.weight(1f))
                }
                ConnectionCard(status, actions)
                session.notice?.let { Text(it, color = MaterialTheme.colorScheme.error) }

                Section("수신 기기") {
                    Choices(HostOs.entries, settings.hostOs, { it.label }, settings::updateHostOs)
                    Hint("Mac을 고르면 ⌃ ⌥ ⌘ 배열로 바뀌고, 한/영 키는 Mac의 입력 소스 전환(Ctrl+Space)을 보냅니다.")
                    Text("수신기의 현재 입력 언어", style = MaterialTheme.typography.titleSmall)
                    Choices(listOf(InputMode.KOREAN, InputMode.ENGLISH), session.receiverMode, { if (it == InputMode.KOREAN) "한글" else "English" }, session::selectReceiverMode)
                    Hint("키 표시를 수신기에 맞추는 용도입니다(키는 보내지 않습니다). 키보드 화면의 한/A 표시를 눌러도 됩니다.")
                }

                Section("수신 기기의 화면 키보드") {
                    Hint(
                        "블루투스 키보드가 연결된 동안 수신 기기에 화면 키보드를 띄울지는 수신 기기가 정합니다(실물 키보드도 같습니다). 수신 기기에서 바꾸세요.\n" +
                            "• Galaxy: 설정 > 일반 > 물리 키보드 > 화면 키보드 표시\n" +
                            "• 다른 Android: 설정 > 시스템 > 키보드 > 물리 키보드 > 화면 키보드 사용\n" +
                            "메뉴 이름은 기기마다 조금 다를 수 있으니, 설정 검색에서 '물리 키보드'를 찾아보세요.",
                    )
                }

                Section("스킨") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Skins.all.forEach { skin -> SkinSwatch(skin, selected = skin == settings.skin, onClick = { settings.updateSkin(skin) }) }
                    }
                }

                Section("키 반응") {
                    Toggle("키 소리", "무음·진동 모드에서는 나지 않습니다. 기계식 스킨은 기계식 스위치 소리입니다.", settings.keySound, settings::updateKeySound)
                    Toggle("햅틱", null, settings.haptics, settings::updateHaptics)
                }

                Section("세로 모드 키보드") {
                    Toggle("숫자 줄", "키보드 맨 위에 1~0 줄을 둡니다.", settings.numberRow, settings::updateNumberRow)
                    Hint("스페이스바를 누른 채 좌우로 밀면 커서가 움직입니다.")
                }

                Section("가로 모드 키보드") {
                    Choices(LandscapeLayout.entries, settings.landscapeLayout, { it.label }, settings::updateLandscapeLayout)
                    Text("트랙패드 기본 위치", style = MaterialTheme.typography.titleSmall)
                    Choices(TrackpadPlacement.entries, settings.trackpadPlacement, { it.label }, settings::updateTrackpadPlacement)
                    Hint(
                        "가로 화면에서 세 손가락으로 옆으로 쓸면 트랙패드가 오른쪽 → 가운데(키보드 분할) → 없음 순서로 바뀝니다. " +
                            "가장자리의 🖱 버튼을 누르고 있는 동안은 키보드 전체가 트랙패드가 되고, 길게 눌렀다 떼면 트랙패드로 고정됩니다. " +
                            "⌨ 버튼은 키보드 종류, Fn 버튼은 F1~F12·PgUp 같은 기능 키를 엽니다.",
                    )
                }

                Section("트랙패드") {
                    Text("속도 ${"%.1f".format(settings.sensitivity)}×")
                    Slider(value = settings.sensitivity, onValueChange = settings::updateSensitivity, valueRange = 0.3f..3f)
                    Toggle("자연스러운 스크롤", "손가락을 올리면 내용도 위로(폰·Mac 방식)", settings.naturalScroll, settings::updateNaturalScroll)
                }

                Section("마우스 모드") {
                    Hint("폰을 화면이 위로, 윗부분이 앞으로 가게 쥐고 손목을 좌우로 돌리거나 앞쪽을 들었다 내려서 움직입니다.")
                    Text("감도 ${"%.1f".format(settings.gyroSensitivity)}×")
                    Slider(value = settings.gyroSensitivity, onValueChange = settings::updateGyroSensitivity, valueRange = 0.3f..3f)
                }

                Section("테스트") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { session.sendTest("a") }) { Text("a") }
                        OutlinedButton(onClick = { session.sendTest("한글 ") }) { Text("한글") }
                        OutlinedButton(onClick = { session.sendTest("안녕하세요 ") }) { Text("안녕하세요") }
                    }
                    Hint("보낸 키: ${session.sentLog}")
                    Hint("입력한 내용은 저장하거나 인터넷으로 보내지 않습니다.")
                }
            }
        }
    }
}

@Composable
private fun ModeButton(label: String, primary: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val content: @Composable () -> Unit = { Text(label, maxLines = 1) }
    if (primary) {
        Button(onClick = onClick, modifier = modifier, contentPadding = PaddingValues(horizontal = 4.dp)) { content() }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier, contentPadding = PaddingValues(horizontal = 4.dp)) { content() }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    HorizontalDivider()
    Text(title, style = MaterialTheme.typography.titleMedium)
    content()
}

@Composable
private fun Hint(text: String) = Text(text, style = MaterialTheme.typography.bodySmall)

@Composable
private fun Toggle(title: String, detail: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (detail != null) Hint(detail)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> Choices(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        options.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { option ->
                    FilterChip(selected = option == selected, onClick = { onSelect(option) }, label = { Text(label(option)) })
                }
            }
        }
    }
}
