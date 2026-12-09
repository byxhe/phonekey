package com.phonekey.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.phonekey.ui.skin.Skin
import com.phonekey.ui.skin.Skins

enum class LandscapeLayout(val label: String, val shortLabel: String) {
    SPLIT_FULL("분할 풀키보드", "분할풀"),
    SPLIT_PHONE("분할 폰키보드", "분할폰"),
    FULL("풀키보드", "풀"),
    PHONE("폰키보드", "폰"),
}

/** Where the landscape trackpad sits; a three-finger swipe steps through these in order. */
enum class TrackpadPlacement(val label: String) {
    RIGHT("오른쪽"),
    CENTER("가운데(키보드 분할)"),
    NONE("없음"),
}

enum class HostOs(val label: String) {
    WINDOWS("Windows·Android"),
    MAC("Mac"),
}

/** App preferences. Nothing typed is ever stored. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var skin: Skin by mutableStateOf(Skins.byId(prefs.getString("skin", null)))
        private set
    var landscapeLayout by mutableStateOf(enumPref("landscape", LandscapeLayout.SPLIT_FULL))
        private set
    var trackpadPlacement by mutableStateOf(enumPref("trackpadPlacement", TrackpadPlacement.RIGHT))
        private set
    var hostOs by mutableStateOf(enumPref("hostOs", HostOs.WINDOWS))
        private set
    var numberRow by mutableStateOf(prefs.getBoolean("numberRow", false))
        private set
    var haptics by mutableStateOf(prefs.getBoolean("haptics", true))
        private set
    var keySound by mutableStateOf(prefs.getBoolean("keySound", true))
        private set
    var sensitivity by mutableFloatStateOf(prefs.getFloat("sensitivity", 1f))
        private set
    var gyroSensitivity by mutableFloatStateOf(prefs.getFloat("gyroSensitivity", 1f))
        private set
    var naturalScroll by mutableStateOf(prefs.getBoolean("naturalScroll", true))
        private set

    private inline fun <reified E : Enum<E>> enumPref(key: String, default: E): E =
        prefs.getString(key, null)?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default

    private fun put(key: String, value: Any) {
        prefs.edit().apply {
            when (value) {
                is Boolean -> putBoolean(key, value)
                is Float -> putFloat(key, value)
                else -> putString(key, value.toString())
            }
        }.apply()
    }

    fun updateSkin(value: Skin) {
        skin = value
        put("skin", value.id)
    }

    fun updateLandscapeLayout(value: LandscapeLayout) {
        landscapeLayout = value
        put("landscape", value.name)
    }

    fun nextLandscapeLayout() = updateLandscapeLayout(LandscapeLayout.entries[(landscapeLayout.ordinal + 1) % LandscapeLayout.entries.size])

    fun updateTrackpadPlacement(value: TrackpadPlacement) {
        trackpadPlacement = value
        put("trackpadPlacement", value.name)
    }

    fun updateHostOs(value: HostOs) {
        hostOs = value
        put("hostOs", value.name)
    }

    fun updateNumberRow(value: Boolean) {
        numberRow = value
        put("numberRow", value)
    }

    fun updateHaptics(value: Boolean) {
        haptics = value
        put("haptics", value)
    }

    fun updateKeySound(value: Boolean) {
        keySound = value
        put("keySound", value)
    }

    fun updateSensitivity(value: Float) {
        sensitivity = value
        put("sensitivity", value)
    }

    fun updateGyroSensitivity(value: Float) {
        gyroSensitivity = value
        put("gyroSensitivity", value)
    }

    fun updateNaturalScroll(value: Boolean) {
        naturalScroll = value
        put("naturalScroll", value)
    }
}
