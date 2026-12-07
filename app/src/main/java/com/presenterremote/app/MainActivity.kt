package com.presenterremote.app

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    private lateinit var hid: HidController
    private lateinit var remote: Remote

    private val permissions =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE)
        else emptyArray()

    private val askPermissions =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result.values.all { it }) ensureBluetoothOn()
            else toast("Bluetooth permission is needed to act as a remote")
        }

    private val askEnable =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (hid.isBluetoothOn) hid.start() else toast("Turn on Bluetooth to connect")
        }

    private val askDiscoverable =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        hid = HidController(applicationContext)
        val settings = Settings(this)
        val laser = Laser(this) { dx, dy -> hid.move(dx, dy) }
        remote = Remote(hid, laser, settings, Haptics(this))

        setContent {
            RemoteApp(remote, onMakeDiscoverable = ::makeDiscoverable, onRetry = ::startBluetooth)
        }
        startBluetooth()
    }

    private fun startBluetooth() {
        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) ensureBluetoothOn() else askPermissions.launch(missing.toTypedArray())
    }

    @Suppress("MissingPermission")
    private fun ensureBluetoothOn() {
        if (hid.isBluetoothOn) hid.start()
        else askEnable.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
    }

    /** Lets the laptop find the phone for first-time pairing. */
    private fun makeDiscoverable() {
        askDiscoverable.launch(
            Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120)
        )
    }

    // Volume keys flip slides while connected, so the phone can stay in a pocket or hand.
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (!hid.isConnected) return super.onKeyDown(keyCode, event)
        val swap = remote.settings.swapVolume
        when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_DOWN -> { if (event.repeatCount == 0) { if (swap) remote.back() else remote.next() }; return true }
            KeyEvent.KEYCODE_VOLUME_UP -> { if (event.repeatCount == 0) { if (swap) remote.next() else remote.back() }; return true }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        if (hid.isConnected && (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP)) true
        else super.onKeyUp(keyCode, event)

    override fun onPause() {
        super.onPause()
        remote.laser(false)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) hid.stop()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
