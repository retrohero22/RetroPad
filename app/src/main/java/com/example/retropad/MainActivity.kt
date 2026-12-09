package com.example.retropad

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.retropad.ui.HomeScreen
import com.example.retropad.ui.MappingScreen
import com.example.retropad.ui.SettingsScreen
import com.example.retropad.ui.theme.RetroPadTheme

class MainActivity : AppCompatActivity() {

    private val dimHandler = Handler(Looper.getMainLooper())
    private val dimRunnable = Runnable { applyScreenDim(true) }
    private val dimSettingsListener = { onDimSettingsChanged() }
    private var screenDimmed by mutableStateOf(false)
    private var swallowTouches = false
    private var decorBackground: android.graphics.drawable.Drawable? = null
    private var decorBackgroundSaved = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        StickProcessor.load(this)
        ButtonMap.load(this)
        ScreenDim.load(this)

        if (!hasBluetoothPermissions()) {
            ConnectionStatus.update(
                LinkState.Unavailable,
                unavailableReason = UnavailableReason.Permission,
            )
            requestPermissions(
                arrayOf(
                    android.Manifest.permission.BLUETOOTH_CONNECT,
                    android.Manifest.permission.BLUETOOTH_ADVERTISE,
                ),
                REQUEST_BLUETOOTH,
            )
        } else {
            startHidService()
        }

        setContent {
            RetroPadTheme {
                var screen by rememberSaveable { mutableStateOf(SCREEN_HOME) }
                val status by ConnectionStatus.snapshot.collectAsState()

                BackHandler(enabled = screen != SCREEN_HOME && !screenDimmed) {
                    screen = if (screen == SCREEN_MAPPING) SCREEN_SETTINGS else SCREEN_HOME
                }
                BackHandler(enabled = screenDimmed) {
                    wakeScreen()
                }

                Box(Modifier.fillMaxSize()) {
                    when (screen) {
                        SCREEN_MAPPING -> MappingScreen(onBack = { screen = SCREEN_SETTINGS })
                        SCREEN_SETTINGS -> SettingsScreen(
                            onBack = { screen = SCREEN_HOME },
                            onOpenMapping = { screen = SCREEN_MAPPING },
                        )
                        else -> HomeScreen(
                            status = status,
                            onPair = { requestDiscoverable() },
                            onDisconnect = { disconnectHost() },
                            onOpenSettings = { screen = SCREEN_SETTINGS },
                        )
                    }
                    if (screenDimmed) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Color.Black),
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        ScreenDim.listener = dimSettingsListener
        if (screenDimmed) applyScreenDim(false)
        scheduleDim()
    }

    override fun onPause() {
        ControllerInput.clear()
        GamepadBridge.submit(ControllerInput.snapshot())
        super.onPause()
    }

    override fun onStop() {
        dimHandler.removeCallbacks(dimRunnable)
        if (ScreenDim.listener === dimSettingsListener) {
            ScreenDim.listener = null
        }
        if (screenDimmed) applyScreenDim(false)
        super.onStop()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        if (swallowTouches) {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                swallowTouches = false
            }
            return true
        }
        if (screenDimmed && (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN)) {
            swallowTouches = true
            wakeScreen()
            return true
        }
        if (
            action == MotionEvent.ACTION_DOWN ||
            action == MotionEvent.ACTION_MOVE ||
            action == MotionEvent.ACTION_POINTER_DOWN
        ) {
            scheduleDim()
        }
        return super.dispatchTouchEvent(event)
    }

    private fun hasBluetoothPermissions(): Boolean {
        return checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(android.Manifest.permission.BLUETOOTH_ADVERTISE) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestDiscoverable() {
        if (!hasBluetoothPermissions()) {
            requestPermissions(
                arrayOf(
                    android.Manifest.permission.BLUETOOTH_CONNECT,
                    android.Manifest.permission.BLUETOOTH_ADVERTISE,
                ),
                REQUEST_BLUETOOTH,
            )
            return
        }
        val discoverableIntent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
        discoverableIntent.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
        sendHidCommand(HidGamepadService.ACTION_RESUME)
        try {
            startActivity(discoverableIntent)
        } catch (_: SecurityException) {
            ConnectionStatus.update(
                LinkState.Unavailable,
                unavailableReason = UnavailableReason.Permission,
            )
        }
    }

    private fun startHidService() {
        startForegroundService(Intent(this, HidGamepadService::class.java))
    }

    private fun disconnectHost() {
        sendHidCommand(HidGamepadService.ACTION_DISCONNECT)
    }

    private fun sendHidCommand(action: String) {
        startForegroundService(Intent(this, HidGamepadService::class.java).setAction(action))
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_BLUETOOTH) return
        if (grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            ConnectionStatus.update(LinkState.Starting)
            startHidService()
        } else {
            ConnectionStatus.update(
                LinkState.Unavailable,
                unavailableReason = UnavailableReason.Permission,
            )
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (screenDimmed && event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP) wakeScreen()
            return true
        }
        val bit = Pad.buttonBit(event.keyCode) ?: return super.dispatchKeyEvent(event)
        if (event.repeatCount > 0) return true
        ControllerInput.setKey(bit, event.action == KeyEvent.ACTION_DOWN)
        publishControls()
        return true
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (!isGamepadSource(event.source) || event.action != MotionEvent.ACTION_MOVE) {
            return super.onGenericMotionEvent(event)
        }
        val (rx, ry) = pickRightStick(
            event.getAxisValue(MotionEvent.AXIS_Z),
            event.getAxisValue(MotionEvent.AXIS_RZ),
            event.getAxisValue(MotionEvent.AXIS_RX),
            event.getAxisValue(MotionEvent.AXIS_RY),
        )
        ControllerInput.updateAxes(
            lx = event.getAxisValue(MotionEvent.AXIS_X),
            ly = event.getAxisValue(MotionEvent.AXIS_Y),
            rx = rx,
            ry = ry,
            leftTrigger = triggerAxis(
                event.getAxisValue(MotionEvent.AXIS_BRAKE),
                event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
            ),
            rightTrigger = triggerAxis(
                event.getAxisValue(MotionEvent.AXIS_GAS),
                event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
            ),
            hatButtons = Pad.hatBits(
                event.getAxisValue(MotionEvent.AXIS_HAT_X),
                event.getAxisValue(MotionEvent.AXIS_HAT_Y),
            ),
        )
        publishControls()
        return true
    }

    private fun onDimSettingsChanged() {
        if (!ScreenDim.enabled) {
            dimHandler.removeCallbacks(dimRunnable)
            if (screenDimmed) applyScreenDim(false)
            return
        }
        if (!screenDimmed) scheduleDim()
    }

    private fun scheduleDim() {
        dimHandler.removeCallbacks(dimRunnable)
        if (!ScreenDim.enabled || screenDimmed) return
        dimHandler.postDelayed(dimRunnable, ScreenDim.seconds * 1000L)
    }

    private fun wakeScreen() {
        applyScreenDim(false)
        scheduleDim()
    }

    private fun applyScreenDim(dimmed: Boolean) {
        screenDimmed = dimmed
        val attrs = window.attributes
        attrs.screenBrightness = if (dimmed) {
            0f
        } else {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        window.attributes = attrs
        if (dimmed) {
            if (!decorBackgroundSaved) {
                decorBackground = window.decorView.background
                decorBackgroundSaved = true
            }
            window.decorView.setBackgroundColor(android.graphics.Color.BLACK)
        } else if (decorBackgroundSaved) {
            window.decorView.background = decorBackground
            decorBackgroundSaved = false
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        if (dimmed) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun publishControls() {
        val snapshot = ControllerInput.snapshot()
        StickProcessor.noteRaw(snapshot.lx, snapshot.ly, snapshot.rx, snapshot.ry)
        GamepadBridge.submit(snapshot)
    }

    private fun isGamepadSource(source: Int): Boolean {
        return (source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
    }

    companion object {
        private const val REQUEST_BLUETOOTH = 100
        private const val SCREEN_HOME = "home"
        private const val SCREEN_SETTINGS = "settings"
        private const val SCREEN_MAPPING = "mapping"
    }
}
