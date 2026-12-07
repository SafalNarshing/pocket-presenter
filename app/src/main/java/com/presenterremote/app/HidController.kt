package com.presenterremote.app

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.concurrent.Executors

/**
 * Registers the phone as a Bluetooth HID combo device (keyboard + mouse).
 * The laptop sees a normal Bluetooth keyboard, so it needs no software.
 *
 * Report 1: keyboard  [modifiers, reserved, key1..key6]
 * Report 2: mouse     [buttons, dx, dy, wheel]
 */
@SuppressLint("MissingPermission") // permissions are requested in MainActivity before start()
class HidController(private val ctx: Context) {

    enum class State { OFF, STARTING, READY, CONNECTING, CONNECTED }

    var state by mutableStateOf(State.OFF); private set
    var hostName by mutableStateOf<String?>(null); private set
    var error by mutableStateOf<String?>(null); private set

    private val adapter: BluetoothAdapter? =
        ctx.getSystemService(BluetoothManager::class.java)?.adapter
    private var hid: BluetoothHidDevice? = null
    private var host: BluetoothDevice? = null
    private val prefs = ctx.getSharedPreferences("hid", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    // One thread for every report keeps key down/up and mouse moves in order.
    private val sender = Executors.newSingleThreadExecutor()

    val isBluetoothOn get() = adapter?.isEnabled == true
    val isConnected get() = state == State.CONNECTED

    fun start() {
        if (adapter == null) { error = "This phone has no Bluetooth"; return }
        if (state != State.OFF) return
        state = State.STARTING
        // Android unregisters a HID app whenever it leaves the foreground (even for the
        // pairing dialog), so start() is called again on every resume and re-registers
        // on the proxy we already hold.
        hid?.let { register(it); return }
        val ok = adapter.getProfileProxy(ctx, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                val h = proxy as BluetoothHidDevice
                hid = h
                register(h)
            }
            override fun onServiceDisconnected(profile: Int) {
                main.post { hid = null; host = null; state = State.OFF }
            }
        }, BluetoothProfile.HID_DEVICE)
        if (!ok) { state = State.OFF; error = "Bluetooth keyboard mode isn't supported on this phone" }
    }

    private val callbackExecutor = Executors.newSingleThreadExecutor()

    private fun register(h: BluetoothHidDevice) {
        if (!h.registerApp(SDP, null, null, callbackExecutor, callback)) main.post {
            state = State.OFF
            error = "Phone refused to act as a keyboard. Close other remote/keyboard apps and retry."
        }
    }

    fun stop() {
        hid?.let {
            host?.let { d -> it.disconnect(d) }
            it.unregisterApp()
            adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, it)
        }
        hid = null; host = null; state = State.OFF
    }

    fun pairedDevices(): List<BluetoothDevice> =
        adapter?.bondedDevices.orEmpty().sortedByDescending {
            it.bluetoothClass?.majorDeviceClass == android.bluetooth.BluetoothClass.Device.Major.COMPUTER
        }

    fun deviceLabel(d: BluetoothDevice): String = d.name ?: d.address

    fun connect(device: BluetoothDevice) {
        val h = hid ?: return
        host?.takeIf { it != device }?.let { h.disconnect(it) }
        state = State.CONNECTING
        if (!h.connect(device)) state = State.READY
    }

    fun disconnect() { host?.let { hid?.disconnect(it) } }

    private fun savedHost(): BluetoothDevice? =
        prefs.getString("host", null)?.let { addr ->
            adapter?.bondedDevices?.firstOrNull { it.address == addr }
        }

    private val callback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            main.post {
                if (registered) {
                    error = null
                    state = State.READY
                    (pluggedDevice ?: savedHost())?.let { connect(it) }
                } else {
                    host = null; state = State.OFF
                }
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice, newState: Int) {
            main.post {
                when (newState) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        host = device
                        hostName = deviceLabel(device)
                        state = State.CONNECTED
                        prefs.edit().putString("host", device.address).apply()
                    }
                    BluetoothProfile.STATE_CONNECTING -> state = State.CONNECTING
                    BluetoothProfile.STATE_DISCONNECTED -> if (host == null || host == device) {
                        host = null
                        if (hid != null) state = State.READY
                    }
                }
            }
        }

        // Some hosts (notably Windows) poll reports on connect; answer with an idle report.
        override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
            hid?.replyReport(device, type, id, ByteArray(if (id == ID_KEYBOARD) 8 else 4))
        }
    }

    /** Taps one key (with optional modifiers). Returns false when nothing is connected. */
    fun tap(key: Int, modifiers: Int = 0): Boolean {
        val h = hid; val d = host
        if (h == null || d == null) return false
        sender.execute {
            h.sendReport(d, ID_KEYBOARD.toInt(), byteArrayOf(modifiers.toByte(), 0, key.toByte(), 0, 0, 0, 0, 0))
            Thread.sleep(20)
            h.sendReport(d, ID_KEYBOARD.toInt(), ByteArray(8))
        }
        return true
    }

    /** Holds a key down until [release]; used for the laser key so the laptop sees press and release. */
    fun press(key: Int): Boolean {
        val h = hid; val d = host
        if (h == null || d == null) return false
        sender.execute { h.sendReport(d, ID_KEYBOARD.toInt(), byteArrayOf(0, 0, key.toByte(), 0, 0, 0, 0, 0)) }
        return true
    }

    fun release() {
        val h = hid ?: return; val d = host ?: return
        sender.execute { h.sendReport(d, ID_KEYBOARD.toInt(), ByteArray(8)) }
    }

    fun move(dx: Int, dy: Int) {
        val h = hid ?: return; val d = host ?: return
        sender.execute {
            h.sendReport(d, ID_MOUSE.toInt(), byteArrayOf(0, dx.toByte(), dy.toByte(), 0))
        }
    }

    companion object {
        const val ID_KEYBOARD: Byte = 1
        const val ID_MOUSE: Byte = 2

        // USB HID usage IDs
        const val KEY_B = 0x05
        // Laser: held while LASER is pressed; Hyprland swaps the cursor to a red dot.
        // Scroll Lock because it is unused and inside the descriptor's 0x00-0x65 key range
        // (F13 is 0x68, outside it, so Linux silently dropped it).
        const val KEY_LASER = 0x47
        const val KEY_F5 = 0x3E
        const val KEY_RIGHT = 0x4F
        const val KEY_LEFT = 0x50

        private val DESCRIPTOR = intArrayOf(
            // Keyboard
            0x05, 0x01, 0x09, 0x06, 0xA1, 0x01, 0x85, ID_KEYBOARD.toInt(),
            0x05, 0x07, 0x19, 0xE0, 0x29, 0xE7, 0x15, 0x00, 0x25, 0x01,
            0x75, 0x01, 0x95, 0x08, 0x81, 0x02,             // 8 modifier bits
            0x95, 0x01, 0x75, 0x08, 0x81, 0x01,             // reserved byte
            0x95, 0x06, 0x75, 0x08, 0x15, 0x00, 0x25, 0x65,
            0x05, 0x07, 0x19, 0x00, 0x29, 0x65, 0x81, 0x00, // 6 key slots
            0xC0,
            // Mouse
            0x05, 0x01, 0x09, 0x02, 0xA1, 0x01, 0x85, ID_MOUSE.toInt(),
            0x09, 0x01, 0xA1, 0x00,
            0x05, 0x09, 0x19, 0x01, 0x29, 0x03, 0x15, 0x00, 0x25, 0x01,
            0x95, 0x03, 0x75, 0x01, 0x81, 0x02,             // 3 buttons
            0x95, 0x01, 0x75, 0x05, 0x81, 0x01,             // padding
            0x05, 0x01, 0x09, 0x30, 0x09, 0x31, 0x09, 0x38,
            0x15, 0x81, 0x25, 0x7F, 0x75, 0x08, 0x95, 0x03, 0x81, 0x06, // x, y, wheel (relative)
            0xC0, 0xC0,
        ).map { it.toByte() }.toByteArray()

        private val SDP = BluetoothHidDeviceAppSdpSettings(
            "Pocket Presenter", "Slide remote and pointer", "Pocket Presenter",
            BluetoothHidDevice.SUBCLASS1_COMBO, DESCRIPTOR,
        )
    }
}
