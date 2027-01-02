package com.lu4p.fokuslauncher.data.model

import java.util.Base64

/**
 * Represents a launchable shortcut target.
 *
 * Persisted format:
 * - App: "app:<packageName>"
 * - Deep link / intent URI: "intent:<intentUri>"
 * - Launcher shortcut action: "launcher:<base64(packageName)>:<base64(shortcutId)>"
 * - Default phone/dialer: "internal:phone" ([PhoneDial] — uses [android.content.Intent.ACTION_DIAL])
 * - Launcher widget page: "internal:widget_page" ([WidgetPage])
 * - Private Space unlock: "internal:unlock_private_space" ([UnlockPrivateSpace])
 * - Global Search: "internal:global_search" ([GlobalSearch])
 * - RSS Feed: "internal:rss_feed" ([RssFeed])
 * - Launcher Settings: "internal:launcher_settings" ([LauncherSettings])
 * - Quick Settings: "internal:quick_settings" ([QuickSettings])
 *
 * Legacy values without a prefix are treated as app package names.
 */
sealed interface ShortcutTarget {
    data class App(val packageName: String) : ShortcutTarget
    data class DeepLink(val intentUri: String) : ShortcutTarget
    data class LauncherShortcut(val packageName: String, val shortcutId: String) : ShortcutTarget

    /** Opens the default dialer via [android.content.Intent.ACTION_DIAL] (no fixed package). */
    data object PhoneDial : ShortcutTarget

    /** Opens Fokus' in-launcher Android widget page. */
    data object WidgetPage : ShortcutTarget

    /** Requests Android's Private Space authentication flow. */
    data object UnlockPrivateSpace : ShortcutTarget

    /** Opens Mindful Launcher's Global Search screen. */
    data object GlobalSearch : ShortcutTarget

    /** Opens Mindful Launcher's RSS Feed screen. */
    data object RssFeed : ShortcutTarget

    /** Opens Mindful Launcher's Settings screen. */
    data object LauncherSettings : ShortcutTarget

    /** Expands Android's Quick Settings shade. */
    data object QuickSettings : ShortcutTarget

    companion object {
        private const val APP_PREFIX = "app:"
        private const val INTENT_PREFIX = "intent:"
        private const val LAUNCHER_PREFIX = "launcher:"
        private const val INTERNAL_PREFIX = "internal:"
        private const val PHONE_INTERNAL_KEY = "phone"
        private const val WIDGET_PAGE_INTERNAL_KEY = "widget_page"
        private const val UNLOCK_PRIVATE_SPACE_INTERNAL_KEY = "unlock_private_space"
        private const val GLOBAL_SEARCH_INTERNAL_KEY = "global_search"
        private const val RSS_FEED_INTERNAL_KEY = "rss_feed"
        private const val LAUNCHER_SETTINGS_INTERNAL_KEY = "launcher_settings"
        private const val QUICK_SETTINGS_INTERNAL_KEY = "quick_settings"

        /**
         * [FavoriteApp.packageName] for a built-in phone-dial row — not an installed package.
         * See [decode] / favorites migration for legacy dialer package names.
         */
        const val PHONE_FAVORITE_SENTINEL_PACKAGE = "com.lu4p.fokuslauncher.internal.phone"

        fun decode(raw: String): ShortcutTarget? {
            if (raw.isBlank()) return null
            return when {
                raw.startsWith(INTERNAL_PREFIX) ->
                        when (raw.removePrefix(INTERNAL_PREFIX).trim()) {
                            PHONE_INTERNAL_KEY -> PhoneDial
                            WIDGET_PAGE_INTERNAL_KEY -> WidgetPage
                            UNLOCK_PRIVATE_SPACE_INTERNAL_KEY -> UnlockPrivateSpace
                            GLOBAL_SEARCH_INTERNAL_KEY -> GlobalSearch
                            RSS_FEED_INTERNAL_KEY -> RssFeed
                            LAUNCHER_SETTINGS_INTERNAL_KEY -> LauncherSettings
                            QUICK_SETTINGS_INTERNAL_KEY -> QuickSettings
                            else -> null
                        }
                raw.startsWith(APP_PREFIX) -> {
                    val packageName = raw.removePrefix(APP_PREFIX).trim()
                    if (packageName.isBlank()) null else App(packageName)
                }
                raw.startsWith(INTENT_PREFIX) -> {
                    val uri = raw.removePrefix(INTENT_PREFIX).trim()
                    if (uri.isBlank()) null else DeepLink(uri)
                }
                raw.startsWith(LAUNCHER_PREFIX) -> {
                    val payload = raw.removePrefix(LAUNCHER_PREFIX)
                    val parts = payload.split(":", limit = 2)
                    if (parts.size != 2) return null
                    val packageName = decodePart(parts[0]).trim()
                    val shortcutId = decodePart(parts[1]).trim()
                    if (packageName.isBlank() || shortcutId.isBlank()) null
                    else LauncherShortcut(packageName, shortcutId)
                }
                else -> App(raw.trim())
            }
        }

        fun encode(target: ShortcutTarget?): String = when (target) {
            null -> ""
            is App -> APP_PREFIX + target.packageName
            is DeepLink -> INTENT_PREFIX + target.intentUri
            is LauncherShortcut ->
                LAUNCHER_PREFIX + encodePart(target.packageName) + ":" + encodePart(target.shortcutId)
            is PhoneDial -> INTERNAL_PREFIX + PHONE_INTERNAL_KEY
            is WidgetPage -> INTERNAL_PREFIX + WIDGET_PAGE_INTERNAL_KEY
            is UnlockPrivateSpace -> INTERNAL_PREFIX + UNLOCK_PRIVATE_SPACE_INTERNAL_KEY
            is GlobalSearch -> INTERNAL_PREFIX + GLOBAL_SEARCH_INTERNAL_KEY
            is RssFeed -> INTERNAL_PREFIX + RSS_FEED_INTERNAL_KEY
            is LauncherSettings -> INTERNAL_PREFIX + LAUNCHER_SETTINGS_INTERNAL_KEY
            is QuickSettings -> INTERNAL_PREFIX + QUICK_SETTINGS_INTERNAL_KEY
        }

        private fun encodePart(value: String): String =
            Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(Charsets.UTF_8))

        private fun decodePart(value: String): String =
            try {
                String(Base64.getUrlDecoder().decode(value), Charsets.UTF_8)
            } catch (_: IllegalArgumentException) {
                ""
            }
    }
}
