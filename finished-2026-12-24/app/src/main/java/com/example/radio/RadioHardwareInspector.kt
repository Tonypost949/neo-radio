package com.example.radio

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import com.example.data.AudioRouteMode
import com.example.data.RadioHardwareStatus

/**
 * Inspects real device FM hardware capabilities, wired headset antenna state,
 * Bluetooth/Loudspeaker audio routing (wired-cable-as-antenna workaround),
 * and USB-OTG RTL2832U SDR dongles. Never fakes an FM tuner when hardware is absent.
 */
class RadioHardwareInspector(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager

    fun inspectHardware(): RadioHardwareStatus {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val inputs = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)

        val wiredConnected = outputs.any {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        val btConnected = outputs.any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
        }
        val fmTunerInput = inputs.any { it.type == AudioDeviceInfo.TYPE_FM_TUNER }

        // Check for vendor FM service packages / system features honestly
        val pm = context.packageManager
        val knownFmPackages = listOf(
            "com.caf.fmradio",
            "com.android.fmradio",
            "com.sec.android.app.fm",
            "com.motorola.fmplayer",
            "com.miui.fm"
        )
        val detectedVendorFm = knownFmPackages.firstOrNull { pkg ->
            runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
        }

        val fmDetected = fmTunerInput || detectedVendorFm != null
        val fmDetails = when {
            fmTunerInput -> "Android TYPE_FM_TUNER input detected! Plug a wired 3.5mm cable as antenna."
            detectedVendorFm != null -> "Vendor FM package ($detectedVendorFm) found on device; direct public Android SDK tuning is OEM-restricted. Use External FM In, rtl_tcp, or USB RTL-SDR for full in-app DSP/EQ."
            else -> "No enabled built-in FM tuner HAL detected on this device (most modern phones disable or omit FM chips). Use rtl_tcp Wi-Fi SDR, USB-OTG RTL-SDR, External FM input, or labeled Internet Streams."
        }

        val rtlUsb = findRtlSdrUsbDevice()
        return RadioHardwareStatus(
            fmChipDetected = fmDetected,
            fmChipDetails = fmDetails,
            wiredHeadsetConnected = wiredConnected,
            bluetoothOutConnected = btConnected,
            usbRtlSdrDetected = rtlUsb != null,
            usbRtlSdrDeviceName = rtlUsb?.let {
                "${it.productName ?: "RTL2832U SDR"} (VID:${"%04X".format(it.vendorId)} PID:${"%04X".format(it.productId)})"
            }
        )
    }

    /**
     * Workaround (a): Keep wired cable/headphones plugged in strictly as the FM antenna
     * while routing playback audio to the phone loudspeaker or Bluetooth speaker/headphones
     * where the Android audio HAL permits split output routing.
     */
    fun applyAudioRoute(mode: AudioRouteMode): String {
        return try {
            when (mode) {
                AudioRouteMode.DEFAULT -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        audioManager.clearCommunicationDevice()
                    }
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = false
                    "Audio route: Automatic / Wired"
                }
                AudioRouteMode.SPEAKER -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val speaker = audioManager.availableCommunicationDevices
                            .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                        if (speaker != null) {
                            audioManager.setCommunicationDevice(speaker)
                        }
                    }
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = true
                    "Audio route requested: Loudspeaker (wired cable stays as antenna if device HAL allows split routing)"
                }
                AudioRouteMode.BLUETOOTH -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val bt = audioManager.availableCommunicationDevices.firstOrNull {
                            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                        }
                        if (bt != null) {
                            audioManager.setCommunicationDevice(bt)
                            "Audio route: Bluetooth Output active"
                        } else {
                            "Bluetooth A2DP active via system media route (connect a BT speaker/headset in Android Settings)"
                        }
                    } else {
                        @Suppress("DEPRECATION")
                        audioManager.isSpeakerphoneOn = false
                        "Audio route: Bluetooth media output (pair BT speaker in system settings)"
                    }
                }
            }
        } catch (e: Exception) {
            "Audio routing note: ${e.message ?: "Device HAL controls media route"}"
        }
    }

    fun findRtlSdrUsbDevice(): UsbDevice? {
        val list = usbManager?.deviceList?.values ?: return null
        return list.firstOrNull { dev ->
            RTL_SDR_VID_PIDS.any { (vid, pid) -> dev.vendorId == vid && dev.productId == pid }
        }
    }

    fun requestUsbPermissionForRtlSdr(): String {
        val mgr = usbManager ?: return "USB Host service not supported on this device."
        val dev = findRtlSdrUsbDevice()
            ?: return "No RTL2832U USB-OTG SDR dongle detected. Connect an RTL-SDR dongle via USB-OTG adapter and tap Scan USB again."
        if (mgr.hasPermission(dev)) {
            return "USB permission ALREADY GRANTED for ${dev.productName ?: "RTL2832U"}. Start your Android RTL-SDR driver bridge (port 1234) and tap 'Connect Local USB Bridge (127.0.0.1:1234)'."
        }
        val pi = PendingIntent.getBroadcast(
            context,
            0,
            Intent(ACTION_USB_PERMISSION).setPackage(context.packageName),
            PendingIntent.FLAG_IMMUTABLE
        )
        mgr.requestPermission(dev, pi)
        return "Requested Android USB permission for ${dev.productName ?: "RTL2832U"}."
    }

    companion object {
        const val ACTION_USB_PERMISSION = "com.example.neoradio.USB_SDR_PERMISSION"

        // Standard Realtek RTL2832U / R820T / R820T2 / E4000 USB-SDR VID:PID table
        private val RTL_SDR_VID_PIDS = listOf(
            0x0BDA to 0x2838, // Generic RTL2832U OEM / Blog V3/V4
            0x0BDA to 0x2832, // Generic RTL2832U
            0x0CCD to 0x00D7, // TerraTec NOXON DAB Stick
            0x1F4D to 0xB803, // Sweex / GTek
            0x1B80 to 0xD3A4, // Twintech UT-40
            0x1D19 to 0x1101  // Dexatek DK DVB-T Dongle
        )
    }
}
