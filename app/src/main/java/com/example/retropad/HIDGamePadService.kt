package com.example.retropad

import android.app.*
import android.bluetooth.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import java.util.concurrent.Executors

class HidGamepadService : Service() {

    private var hidDevice: BluetoothHidDevice? = null
    private var hostDevice: BluetoothDevice? = null
    private var appRegistered = false
    private val executor = Executors.newSingleThreadExecutor()
    private val reporter = StickReporter { snapshot ->
        executor.execute { sendReport(snapshot) }
    }
    private var lastReport = ByteArray(0)
    private var discoverable = false
    @Volatile
    private var holdOff = false
    private var identityReceiverRegistered = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private val reapplyIdentity = Runnable { reapplyGamepadIdentity() }

    private val bondReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != BluetoothDevice.ACTION_BOND_STATE_CHANGED) return
            val state = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)
            if (state != BluetoothDevice.BOND_BONDED) return
            val device = intent.bondedDevice() ?: return
            executor.execute {
                if (holdOff || !shouldConnect(device)) return@execute
                try {
                    hidDevice?.connect(device)
                } catch (_: SecurityException) {
                }
            }
        }
    }

    private val identityReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != BluetoothAdapter.ACTION_SCAN_MODE_CHANGED) return
            val mode = intent.getIntExtra(BluetoothAdapter.EXTRA_SCAN_MODE, BluetoothAdapter.ERROR)
            discoverable = mode == BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE
            reapplyGamepadIdentity()
            // Entering discoverable mode rewrites the class back to a phone. Set it again
            // after the stack finishes that update.
            mainHandler.removeCallbacks(reapplyIdentity)
            mainHandler.postDelayed(reapplyIdentity, 400)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT -> {
                setHoldOff(true)
                executor.execute { disconnectHost() }
            }
            ACTION_RESUME -> {
                setHoldOff(false)
                executor.execute { connectKnownHosts() }
            }
        }
        return START_STICKY
    }

    override fun onCreate() {
        super.onCreate()
        StickProcessor.load(this)
        ButtonMap.load(this)
        holdOff = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY_HOLD_OFF, false)
        GamepadBridge.attach(reporter)
        val filter = IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(bondReceiver, filter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(bondReceiver, filter)
        }
        val identityFilter = IntentFilter(BluetoothAdapter.ACTION_SCAN_MODE_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(identityReceiver, identityFilter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(identityReceiver, identityFilter)
        }
        identityReceiverRegistered = true
        startForegroundNotification()
        registerHid()
    }

    private fun registerHid() {
        val bluetoothManager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        val adapter = bluetoothManager.adapter
        if (adapter == null || !adapter.isEnabled) {
            ConnectionStatus.update(
                LinkState.Unavailable,
                unavailableReason = UnavailableReason.BluetoothOff,
            )
            return
        }
        GamepadIdentity.apply(this, adapter, discoverable)
        adapter.getProfileProxy(this, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                hidDevice = proxy as BluetoothHidDevice
                if (checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    ConnectionStatus.update(
                        LinkState.Unavailable,
                        unavailableReason = UnavailableReason.Permission,
                    )
                    return
                }
                val sdp = BluetoothHidDeviceAppSdpSettings(
                    GamepadIdentity.NAME,
                    "Retroid Pocket 5 Gamepad",
                    GamepadIdentity.NAME,
                    HidReport.SUBCLASS,
                    HidReport.descriptor,
                )
                try {
                    hidDevice?.registerApp(sdp, null, null, executor, callback)
                } catch (_: SecurityException) {
                    ConnectionStatus.update(
                        LinkState.Unavailable,
                        unavailableReason = UnavailableReason.Permission,
                    )
                }
            }

            override fun onServiceDisconnected(profile: Int) {
                hidDevice = null
                appRegistered = false
                hostDevice = null
                ConnectionStatus.update(
                    LinkState.Unavailable,
                    unavailableReason = UnavailableReason.NotRegistered,
                )
            }
        }, BluetoothProfile.HID_DEVICE)
    }

    private val callback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            appRegistered = registered
            if (registered) {
                reapplyGamepadIdentity()
                connectKnownHosts()
                publishLink()
            } else {
                hostDevice = null
                ConnectionStatus.update(
                    LinkState.Unavailable,
                    unavailableReason = UnavailableReason.NotRegistered,
                )
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
            if (holdOff &&
                (state == BluetoothProfile.STATE_CONNECTING || state == BluetoothProfile.STATE_CONNECTED)
            ) {
                if (hostDevice == device) hostDevice = null
                try {
                    hidDevice?.disconnect(device)
                } catch (_: SecurityException) {
                }
                ConnectionStatus.update(
                    LinkState.Disconnecting,
                    devices = listOfNotNull(deviceLabel(device)),
                )
                return
            }
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    hostDevice = device
                    rememberHost(device)
                    lastReport = ByteArray(0)
                    ConnectionStatus.update(
                        LinkState.Connected,
                        devices = listOfNotNull(deviceLabel(device)),
                    )
                    sendReport(GamepadBridge.latestSnapshot())
                }
                BluetoothProfile.STATE_CONNECTING -> {
                    ConnectionStatus.update(
                        LinkState.Connecting,
                        devices = listOfNotNull(deviceLabel(device)),
                    )
                }
                BluetoothProfile.STATE_DISCONNECTING -> {
                    ConnectionStatus.update(
                        LinkState.Disconnecting,
                        devices = listOfNotNull(deviceLabel(device)),
                    )
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (hostDevice == device) {
                        hostDevice = null
                    }
                    publishLink()
                }
            }
        }

        override fun onVirtualCableUnplug(device: BluetoothDevice) {
            if (hostDevice == device) {
                hostDevice = null
            }
            publishLink()
        }
    }

    private fun publishLink() {
        val host = hostDevice
        if (host != null) {
            ConnectionStatus.update(
                LinkState.Connected,
                devices = listOfNotNull(deviceLabel(host)),
            )
        } else if (appRegistered) {
            ConnectionStatus.update(LinkState.Ready)
        } else {
            ConnectionStatus.update(
                LinkState.Unavailable,
                unavailableReason = UnavailableReason.NotRegistered,
            )
        }
    }

    private fun deviceLabel(device: BluetoothDevice): String? {
        return try {
            device.name?.takeIf { it.isNotBlank() }
        } catch (_: SecurityException) {
            null
        }
    }

    private fun setHoldOff(enabled: Boolean) {
        holdOff = enabled
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_HOLD_OFF, enabled).apply()
    }

    private fun disconnectHost() {
        val hid = hidDevice ?: return
        val host = hostDevice ?: return
        try {
            hid.disconnect(host)
        } catch (_: SecurityException) {
        }
    }

    private fun connectKnownHosts() {
        if (holdOff) return
        if (checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val hid = hidDevice ?: return
        val adapter = (getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter ?: return
        val bonded = try {
            adapter.bondedDevices
        } catch (_: SecurityException) {
            return
        }
        for (device in bonded) {
            if (!shouldConnect(device)) continue
            try {
                hid.connect(device)
            } catch (_: SecurityException) {
            }
        }
    }

    private fun shouldConnect(device: BluetoothDevice): Boolean {
        if (device.address == lastHostAddress()) return true
        val major = try {
            device.bluetoothClass?.majorDeviceClass
        } catch (_: SecurityException) {
            return false
        }
        return major == null ||
            major == BluetoothClass.Device.Major.COMPUTER ||
            major == BluetoothClass.Device.Major.UNCATEGORIZED
    }

    private fun rememberHost(device: BluetoothDevice) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_HOST, device.address).apply()
    }

    private fun lastHostAddress(): String? {
        return getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_HOST, null)
    }

    private fun sendReport(snapshot: ControllerSnapshot) {
        val report = HidReport.encode(snapshot)
        if (report.contentEquals(lastReport)) return
        val device = hostDevice ?: return
        val hid = hidDevice ?: return
        try {
            if (hid.sendReport(device, HidReport.REPORT_ID, report)) {
                lastReport = report
            }
        } catch (_: SecurityException) {
        }
    }

    private fun startForegroundNotification() {
        val channelId = "retroidpad_hid"
        val channel = NotificationChannel(
            channelId,
            "RetroidPad Gamepad",
            NotificationManager.IMPORTANCE_LOW,
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)

        val notification = Notification.Builder(this, channelId)
            .setContentTitle("RetroidPad active")
            .setContentText("Sending controls to the Mac")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .build()

        startForeground(1, notification)
    }

    private fun reapplyGamepadIdentity() {
        try {
            val adapter = (getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter ?: return
            if (!adapter.isEnabled) return
            GamepadIdentity.apply(this, adapter, discoverable)
        } catch (_: SecurityException) {
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(reapplyIdentity)
        GamepadBridge.detach(reporter)
        unregisterReceiver(bondReceiver)
        if (identityReceiverRegistered) {
            unregisterReceiver(identityReceiver)
        }
        try {
            hidDevice?.unregisterApp()
        } catch (_: SecurityException) {
        }
        val adapter = (getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter
        if (adapter != null) {
            GamepadIdentity.restore(this, adapter)
        }
        executor.shutdown()
        super.onDestroy()
    }

    companion object {
        private const val PREFS = "retroidpad"
        private const val KEY_HOST = "lastHost"
        private const val KEY_HOLD_OFF = "holdOff"
        const val ACTION_DISCONNECT = "com.example.retropad.DISCONNECT"
        const val ACTION_RESUME = "com.example.retropad.RESUME"
    }
}

private fun Intent.bondedDevice(): BluetoothDevice? {
    return if (Build.VERSION.SDK_INT >= 33) {
        getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
    } else {
        @Suppress("DEPRECATION")
        getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
    }
}
