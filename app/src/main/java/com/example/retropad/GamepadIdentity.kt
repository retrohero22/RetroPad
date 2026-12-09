package com.example.retropad

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.content.Context
import android.util.Log
import java.lang.reflect.Method

/**
 * The Pocket's adapter normally advertises the phone device class. macOS then pairs it as a
 * phone, which fights the HID gamepad connection. While RetroPad is running, the adapter name
 * and class are a gamepad. The previous name and class are put back when the service stops.
 *
 * [GAMEPAD_CLASS] matches [BluetoothClass.Device.PERIPHERAL_GAMEPAD]: major class Peripheral,
 * minor class Gamepad, and no telephony service bit.
 */
internal object GamepadIdentity {
    const val GAMEPAD_CLASS = 0x0508
    const val LIMITED_DISCOVERABLE = 0x2000
    const val NAME = "RetroPad"

    private const val PREFS = "retroidpad"
    private const val KEY_NAME = "originalBtName"
    private const val KEY_CLASS = "originalBtClass"
    private const val KEY_HAS_CLASS = "hasOriginalBtClass"
    private const val TAG = "RetroPad"

    @Volatile
    private var hiddenApisAllowed = false

    fun classOfDevice(discoverable: Boolean): Int {
        return if (discoverable) GAMEPAD_CLASS or LIMITED_DISCOVERABLE else GAMEPAD_CLASS
    }

    fun isPhone(classOfDevice: Int): Boolean {
        val major = (classOfDevice ushr 8) and 0x1F
        return major == 0x02
    }

    fun apply(context: Context, adapter: BluetoothAdapter, discoverable: Boolean) {
        allowBluetoothHiddenApis()
        rememberOriginal(context, adapter)
        setAdapterName(adapter, NAME)
        setAdapterClass(adapter, classOfDevice(discoverable))
    }

    fun restore(context: Context, adapter: BluetoothAdapter) {
        allowBluetoothHiddenApis()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val originalName = prefs.getString(KEY_NAME, null)
        if (!originalName.isNullOrEmpty()) {
            setAdapterName(adapter, originalName)
        }
        if (prefs.getBoolean(KEY_HAS_CLASS, false)) {
            setAdapterClass(adapter, prefs.getInt(KEY_CLASS, 0))
        }
    }

    private fun rememberOriginal(context: Context, adapter: BluetoothAdapter) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        var changed = false
        if (!prefs.contains(KEY_NAME)) {
            val name = readName(adapter)
            if (name != null) {
                editor.putString(KEY_NAME, name)
                changed = true
            }
        }
        if (!prefs.getBoolean(KEY_HAS_CLASS, false)) {
            val classOfDevice = readClass(adapter)
            if (classOfDevice != null && !isGamepad(classOfDevice)) {
                editor.putInt(KEY_CLASS, classOfDevice)
                editor.putBoolean(KEY_HAS_CLASS, true)
                changed = true
            }
        }
        if (changed) editor.commit()
    }

    private fun isGamepad(classOfDevice: Int): Boolean {
        return (classOfDevice and 0x1FFC) == GAMEPAD_CLASS
    }

    private fun readName(adapter: BluetoothAdapter): String? {
        return try {
            adapter.name
        } catch (_: SecurityException) {
            null
        }
    }

    private fun setAdapterName(adapter: BluetoothAdapter, name: String) {
        try {
            if (adapter.name == name) return
            if (!adapter.setName(name)) {
                Log.w(TAG, "Bluetooth stack rejected the name $name")
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Could not set the Bluetooth name", e)
        }
    }

    private fun readClass(adapter: BluetoothAdapter): Int? {
        return try {
            val getter = BluetoothAdapter::class.java.getDeclaredMethod("getBluetoothClass")
            getter.isAccessible = true
            val bluetoothClass = getter.invoke(adapter) as? BluetoothClass ?: return null
            try {
                val raw = BluetoothClass::class.java.getDeclaredMethod("getClassOfDevice")
                raw.isAccessible = true
                raw.invoke(bluetoothClass) as? Int
            } catch (_: Throwable) {
                val field = BluetoothClass::class.java.getDeclaredField("mClass")
                field.isAccessible = true
                field.getInt(bluetoothClass)
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Could not read the Bluetooth class", e)
            null
        }
    }

    private fun setAdapterClass(adapter: BluetoothAdapter, classOfDevice: Int) {
        try {
            val constructor = BluetoothClass::class.java.getDeclaredConstructor(
                Int::class.javaPrimitiveType,
            )
            constructor.isAccessible = true
            val bluetoothClass = constructor.newInstance(classOfDevice)
            val setter = BluetoothAdapter::class.java.getDeclaredMethod(
                "setBluetoothClass",
                BluetoothClass::class.java,
            )
            setter.isAccessible = true
            val applied = setter.invoke(adapter, bluetoothClass) as? Boolean ?: false
            if (!applied) {
                Log.w(TAG, "Bluetooth stack rejected class ${classOfDevice.toString(16)}")
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Could not set the Bluetooth class to a gamepad", e)
        }
    }

    private fun allowBluetoothHiddenApis() {
        if (hiddenApisAllowed) return
        try {
            val forName = Class::class.java.getDeclaredMethod("forName", String::class.java)
            val getDeclaredMethod = Class::class.java.getDeclaredMethod(
                "getDeclaredMethod",
                String::class.java,
                emptyArray<Class<*>>().javaClass,
            )
            val vmRuntime = forName.invoke(null, "dalvik.system.VMRuntime") as Class<*>
            val getRuntime = getDeclaredMethod.invoke(vmRuntime, "getRuntime", null) as Method
            val setExemptions = getDeclaredMethod.invoke(
                vmRuntime,
                "setHiddenApiExemptions",
                arrayOf(emptyArray<String>().javaClass),
            ) as Method
            val runtime = getRuntime.invoke(null)
            setExemptions.invoke(runtime, arrayOf(arrayOf("Landroid/bluetooth/")))
            hiddenApisAllowed = true
        } catch (e: Throwable) {
            Log.w(TAG, "Hidden Bluetooth APIs stay blocked", e)
        }
    }
}
