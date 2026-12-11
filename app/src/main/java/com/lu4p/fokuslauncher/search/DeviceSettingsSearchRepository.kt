package com.lu4p.fokuslauncher.search

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class DeviceSettingItem(
    val id: String,
    val title: String,
    val keywords: String,
    val action: String,
)

@Singleton
class DeviceSettingsSearchRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val catalog: List<DeviceSettingItem> = buildList {
        add(DeviceSettingItem("wifi", "Wi-Fi", "wifi wireless internet network", Settings.ACTION_WIFI_SETTINGS))
        add(DeviceSettingItem("bluetooth", "Bluetooth", "bluetooth pair devices", Settings.ACTION_BLUETOOTH_SETTINGS))
        add(DeviceSettingItem("network", "Network & Internet", "network internet mobile data sim", Settings.ACTION_WIRELESS_SETTINGS))
        add(DeviceSettingItem("airplane", "Airplane Mode", "airplane flight mode", Settings.ACTION_AIRPLANE_MODE_SETTINGS))
        add(DeviceSettingItem("display", "Display & Brightness", "display screen brightness theme dark", Settings.ACTION_DISPLAY_SETTINGS))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(DeviceSettingItem("night", "Night Light / Eye Comfort", "night light blue filter", Settings.ACTION_NIGHT_DISPLAY_SETTINGS))
        }
        add(DeviceSettingItem("sound", "Sound & Vibration", "sound volume ringtone vibration audio", Settings.ACTION_SOUND_SETTINGS))
        add(DeviceSettingItem("dnd", "Do Not Disturb", "do not disturb dnd zen", "android.settings.ZEN_MODE_SETTINGS"))
        add(DeviceSettingItem("notifications", "Notifications", "notifications alerts", Settings.ACTION_APP_NOTIFICATION_SETTINGS))
        add(DeviceSettingItem("apps", "Apps", "apps applications manage", Settings.ACTION_APPLICATION_SETTINGS))
        add(DeviceSettingItem("default_apps", "Default Apps", "default apps launcher browser", Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
        add(DeviceSettingItem("battery", "Battery", "battery power saver usage", Intent.ACTION_POWER_USAGE_SUMMARY))
        add(DeviceSettingItem("storage", "Storage", "storage space memory disk", Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
        add(DeviceSettingItem("location", "Location", "location gps", Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        add(DeviceSettingItem("security", "Security", "security lock fingerprint face", Settings.ACTION_SECURITY_SETTINGS))
        add(DeviceSettingItem("privacy", "Privacy", "privacy permissions", Settings.ACTION_PRIVACY_SETTINGS))
        add(DeviceSettingItem("accessibility", "Accessibility", "accessibility talkback font", Settings.ACTION_ACCESSIBILITY_SETTINGS))
        add(DeviceSettingItem("date", "Date & Time", "date time timezone clock", Settings.ACTION_DATE_SETTINGS))
        add(DeviceSettingItem("language", "Language", "language locale", Settings.ACTION_LOCALE_SETTINGS))
        add(DeviceSettingItem("keyboard", "Keyboard & Input", "keyboard input typing", Settings.ACTION_INPUT_METHOD_SETTINGS))
        add(DeviceSettingItem("vpn", "VPN", "vpn network", Settings.ACTION_VPN_SETTINGS))
        add(DeviceSettingItem("nfc", "NFC", "nfc tap pay", Settings.ACTION_NFC_SETTINGS))
        add(DeviceSettingItem("cast", "Cast", "cast screen mirror", Settings.ACTION_CAST_SETTINGS))
        add(DeviceSettingItem("developer", "Developer Options", "developer usb debugging adb", Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
        add(DeviceSettingItem("about", "About Phone", "about phone device version android", Settings.ACTION_DEVICE_INFO_SETTINGS))
        add(DeviceSettingItem("system_settings", "System Settings", "settings android", Settings.ACTION_SETTINGS))
    }

    fun search(query: String, limit: Int = 5): List<DeviceSettingItem> {
        val trimmed = query.trim().lowercase()
        if (trimmed.length < 2) return emptyList()
        return catalog
            .filter { item ->
                item.title.lowercase().contains(trimmed) ||
                    item.keywords.contains(trimmed)
            }
            .sortedBy { item ->
                if (item.title.lowercase().startsWith(trimmed)) 0 else 1
            }
            .take(limit)
    }

    fun openSetting(item: DeviceSettingItem): Boolean {
        val intent =
            Intent(item.action).apply {
                if (item.action == Settings.ACTION_APP_NOTIFICATION_SETTINGS) {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                true
            }.getOrDefault(false)
        }
    }
}
