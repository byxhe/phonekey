package com.phonekey.ui

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.phonekey.PhoneKeyApp
import com.phonekey.hid.HidForegroundService
import com.phonekey.hid.HidStatus
import com.phonekey.ui.skin.Skins

class MainActivity : ComponentActivity() {
    private val app get() = application as PhoneKeyApp
    private lateinit var session: KeyboardSession
    private lateinit var settings: Settings

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { startHid() }
    private val discoverableLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = KeyboardSession(app)
        settings = Settings(this)
        // A keyboard shouldn't go dark while it's in use.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Draw into the camera cutout's strip in landscape; the side rail lives there.
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        setContent { Root() }
    }

    private enum class AppScreen { SETTINGS, KEYBOARD, MOUSE, REMOTE }

    /** Set while the remote is up: the volume keys go to it (true = down = next). */
    private var volumeKeys: ((Boolean) -> Unit)? = null

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val handler = volumeKeys
        if (handler == null || !isVolumeKey(keyCode)) return super.onKeyDown(keyCode, event)
        if (event.repeatCount == 0) handler(keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
        return true
    }

    // Consumed too, so the phone's own volume doesn't change.
    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        if (volumeKeys != null && isVolumeKey(keyCode)) true else super.onKeyUp(keyCode, event)

    private fun isVolumeKey(keyCode: Int) = keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP

    @Composable
    private fun Root() {
        val status by app.hid.status.collectAsStateWithLifecycle()
        val leds by app.hid.leds.collectAsStateWithLifecycle()
        val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        var screen by remember { mutableStateOf(if (status is HidStatus.Connected) AppScreen.KEYBOARD else AppScreen.SETTINGS) }

        // Settings that live outside Compose.
        LaunchedEffect(settings.hostOs, settings.haptics, settings.keySound, settings.skin, settings.naturalScroll) {
            app.sender.mac = settings.hostOs == HostOs.MAC
            app.feedback.haptics = settings.haptics
            app.feedback.sound = settings.keySound
            app.feedback.mechanical = settings.skin == Skins.MECHANICAL
            app.mouse.naturalScroll = settings.naturalScroll
        }
        Immersive(landscape && screen == AppScreen.KEYBOARD)
        PortraitOnly(screen == AppScreen.MOUSE)

        val ctx = KeyContext(
            session, app.feedback, app.mouse, settings.skin,
            mac = settings.hostOs == HostOs.MAC,
            capsOn = leds and CAPS_LOCK_LED != 0,
            sensitivity = settings.sensitivity,
        )
        val actions = remember {
            ScreenActions(
                start = ::requestStart,
                stop = ::stopHid,
                discoverable = ::makeDiscoverable,
                connect = { app.hid.connect(it) },
                disconnect = { app.hid.disconnect() },
                bondedDevices = { app.hid.bondedDevices() },
            )
        }
        when (screen) {
            AppScreen.SETTINGS -> {
                BackHandler { screen = AppScreen.KEYBOARD }
                SettingsScreen(
                    session, settings, status, actions,
                    onKeyboard = { screen = AppScreen.KEYBOARD },
                    onMouse = { screen = AppScreen.MOUSE },
                    onRemote = { screen = AppScreen.REMOTE },
                )
            }
            AppScreen.REMOTE -> {
                BackHandler { screen = AppScreen.SETTINGS }
                RemoteScreen(ctx, status, app.mouse, onVolumeKeys = { volumeKeys = it }, onExit = { screen = AppScreen.SETTINGS })
            }
            AppScreen.MOUSE -> {
                BackHandler { screen = AppScreen.SETTINGS }
                MouseScreen(ctx, settings, status, onExit = { screen = AppScreen.SETTINGS })
            }
            AppScreen.KEYBOARD -> if (landscape) {
                LandscapeScreen(ctx, settings, status, onSettings = { screen = AppScreen.SETTINGS })
            } else {
                PortraitScreen(ctx, settings, status, onSettings = { screen = AppScreen.SETTINGS })
            }
        }
    }

    /** The mouse is held in portrait whichever way the phone tilts. */
    @SuppressLint("SourceLockedOrientationActivity")
    @Composable
    private fun PortraitOnly(on: Boolean) {
        DisposableEffect(on) {
            if (on) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            onDispose { requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
        }
    }

    /** Landscape uses the whole screen for keys: hide the status and navigation bars. */
    @Composable
    private fun Immersive(on: Boolean) {
        DisposableEffect(on) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (on) {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            }
            onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
        }
    }

    private fun requestStart() {
        val missing = requiredPermissions().filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) startHid() else permissionLauncher.launch(missing.toTypedArray())
    }

    private fun startHid() {
        if (Build.VERSION.SDK_INT >= 31 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            session.notice = "블루투스 권한(근처 기기)을 허용해야 키보드로 쓸 수 있습니다"
            return
        }
        session.notice = null
        ContextCompat.startForegroundService(this, Intent(this, HidForegroundService::class.java))
        app.hid.start()
    }

    private fun stopHid() {
        app.hid.stop()
        stopService(Intent(this, HidForegroundService::class.java))
    }

    private fun makeDiscoverable() {
        discoverableLauncher.launch(
            Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120),
        )
    }

    private fun requiredPermissions(): List<String> = buildList {
        if (Build.VERSION.SDK_INT >= 31) {
            add(Manifest.permission.BLUETOOTH_CONNECT)
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
        }
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }

    private companion object {
        const val CAPS_LOCK_LED = 0x02
    }
}
