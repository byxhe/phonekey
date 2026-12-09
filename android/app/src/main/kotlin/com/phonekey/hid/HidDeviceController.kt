package com.phonekey.hid

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import com.phonekey.core.hid.MouseReport
import com.phonekey.core.hid.ReportDescriptor
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

sealed interface HidStatus {
    data object Stopped : HidStatus
    data class Unavailable(val reason: String) : HidStatus
    data object Registering : HidStatus

    /** Android allows one HID Device app at a time, and another one (BLEK, Cordless, …) holds it. */
    data object Blocked : HidStatus

    /** Registered and waiting for a receiver to connect. */
    data object Ready : HidStatus
    data class Connecting(val name: String) : HidStatus
    data class Connected(val name: String) : HidStatus
}

/**
 * Registers this phone as a Bluetooth HID keyboard + mouse and sends reports to the connected receiver.
 * Callers must hold BLUETOOTH_CONNECT (Android 12+) before calling [start].
 */
@SuppressLint("MissingPermission")
class HidDeviceController(private val context: Context) {
    private val _status = MutableStateFlow<HidStatus>(HidStatus.Stopped)
    val status: StateFlow<HidStatus> = _status

    private val _leds = MutableStateFlow(0)

    /** Keyboard LEDs the receiver set (bit 0 Num Lock, 1 Caps Lock, 2 Scroll Lock). */
    val leds: StateFlow<Int> = _leds

    private val adapter: BluetoothAdapter? = context.getSystemService(BluetoothManager::class.java)?.adapter
    private val executor = Executors.newSingleThreadExecutor()

    @Volatile private var hid: BluetoothHidDevice? = null
    @Volatile private var host: BluetoothDevice? = null
    private var registered = false

    fun start() {
        val adapter = adapter
        when {
            adapter == null -> _status.value = HidStatus.Unavailable("이 기기에는 블루투스가 없습니다")
            !adapter.isEnabled -> _status.value = HidStatus.Unavailable("블루투스를 켜 주세요")
            hid != null -> register()
            else -> {
                _status.value = HidStatus.Registering
                if (!adapter.getProfileProxy(context, profileListener, BluetoothProfile.HID_DEVICE)) {
                    _status.value = HidStatus.Unavailable("이 기기는 블루투스 키보드 모드(HID Device)를 지원하지 않습니다")
                }
            }
        }
    }

    /** Unregisters so other HID apps can use Bluetooth HID again. */
    fun stop() {
        val hid = hid ?: return
        host?.let { hid.disconnect(it) }
        if (registered) hid.unregisterApp()
        registered = false
        host = null
        adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hid)
        this.hid = null
        _status.value = HidStatus.Stopped
    }

    fun bondedDevices(): List<BluetoothDevice> = adapter?.bondedDevices?.toList().orEmpty()

    fun connect(device: BluetoothDevice) {
        hid?.connect(device)
    }

    fun disconnect() {
        host?.let { hid?.disconnect(it) }
    }

    fun sendReport(id: Int, data: ByteArray): Boolean {
        val hid = hid ?: return false
        val host = host ?: return false
        return hid.sendReport(host, id, data)
    }

    private fun register() {
        if (registered) return
        val sdp = BluetoothHidDeviceAppSdpSettings(
            "Tokdak Keyboard",
            "Tokdak (톡닥): keyboard and trackpad",
            "Tokdak",
            BluetoothHidDevice.SUBCLASS1_COMBO,
            ReportDescriptor.BYTES,
        )
        _status.value = HidStatus.Registering
        val ok = hid?.registerApp(sdp, null, null, executor, callback) ?: false
        if (!ok) _status.value = HidStatus.Blocked
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            hid = proxy as BluetoothHidDevice
            register()
        }

        override fun onServiceDisconnected(profile: Int) {
            hid = null
            host = null
            registered = false
            _status.value = HidStatus.Stopped
        }
    }

    private val callback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            this@HidDeviceController.registered = registered
            if (registered) {
                _status.value = HidStatus.Ready
                // A receiver we were connected to before can be reconnected right away.
                if (pluggedDevice != null && host == null) hid?.connect(pluggedDevice)
            } else {
                // Also happens when the system unregisters us for leaving the foreground.
                host = null
                _status.value = HidStatus.Stopped
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
            val name = device.name ?: device.address
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    host = device
                    _status.value = HidStatus.Connected(name)
                }
                BluetoothProfile.STATE_CONNECTING -> _status.value = HidStatus.Connecting(name)
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (host == device) host = null
                    if (registered) _status.value = HidStatus.Ready
                }
            }
        }

        override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
            val size = when (id.toInt()) {
                ReportDescriptor.MOUSE_ID -> MOUSE_REPORT_SIZE
                ReportDescriptor.TOUCH_ID -> TOUCH_REPORT_SIZE
                else -> KEYBOARD_REPORT_SIZE
            }
            hid?.replyReport(device, type, id, ByteArray(size))
        }

        override fun onSetReport(device: BluetoothDevice, type: Byte, id: Byte, data: ByteArray) {
            if (type == BluetoothHidDevice.REPORT_TYPE_OUTPUT) readLeds(id, data)
            hid?.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS)
        }

        override fun onInterruptData(device: BluetoothDevice, reportId: Byte, data: ByteArray) {
            readLeds(reportId, data)
        }

        private fun readLeds(id: Byte, data: ByteArray) {
            if (id.toInt() == ReportDescriptor.KEYBOARD_ID && data.isNotEmpty()) _leds.value = data[0].toInt()
        }
    }

    private companion object {
        const val KEYBOARD_REPORT_SIZE = 8
        const val MOUSE_REPORT_SIZE = MouseReport.SIZE

        /** The touch screen report is declared but never sent; hosts may still ask for it. */
        const val TOUCH_REPORT_SIZE = 5
    }
}
