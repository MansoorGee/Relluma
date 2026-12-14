package com.mmstudio.relluma.data

import android.content.Context
import com.mmstudio.relluma.i18n.AppLanguage
import com.mmstudio.relluma.i18n.tr

enum class ViewMode(val columns: Int, private val en: String) {
    LIST(1, "List"),
    GRID3(3, "Grid · 3 columns"),
    GRID4(4, "Grid · 4 columns");

    val label: String get() = tr(en)
}

enum class SortMode(private val en: String) {
    NEWEST("Newest first"),
    OLDEST("Oldest first"),
    AZ("Title A → Z"),
    ZA("Title Z → A"),
    TAG("By tag");

    val label: String get() = tr(en)
}

enum class AppTheme(private val en: String) {
    GOLD("Gold"),
    EMERALD("Emerald"),
    OCEAN("Ocean"),
    SUNSET("Sunset"),
    LAVENDER("Lavender"),
    ROSE("Rose"),
    DYNAMIC("Wallpaper colours");

    val label: String get() = tr(en)
}

enum class ThemeMode(private val en: String) {
    SYSTEM("Follow phone"),
    LIGHT("Light"),
    DARK("Dark");

    val label: String get() = tr(en)
}

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("relluma_prefs", Context.MODE_PRIVATE)

    var viewMode: ViewMode
        get() = runCatching { ViewMode.valueOf(sp.getString("view_mode", null)!!) }.getOrDefault(ViewMode.LIST)
        set(v) = sp.edit().putString("view_mode", v.name).apply()

    var sortMode: SortMode
        get() = runCatching { SortMode.valueOf(sp.getString("sort_mode", null)!!) }.getOrDefault(SortMode.NEWEST)
        set(v) = sp.edit().putString("sort_mode", v.name).apply()

    var theme: AppTheme
        get() = runCatching { AppTheme.valueOf(sp.getString("theme", null)!!) }.getOrDefault(AppTheme.GOLD)
        set(v) = sp.edit().putString("theme", v.name).apply()

    var themeMode: ThemeMode
        get() = runCatching { ThemeMode.valueOf(sp.getString("theme_mode", null)!!) }.getOrDefault(ThemeMode.SYSTEM)
        set(v) = sp.edit().putString("theme_mode", v.name).apply()

    var tagsGrid: Boolean
        get() = sp.getBoolean("tags_grid", true)
        set(v) = sp.edit().putBoolean("tags_grid", v).apply()

    var tagsByCount: Boolean
        get() = sp.getBoolean("tags_by_count", true)
        set(v) = sp.edit().putBoolean("tags_by_count", v).apply()

    // ---- automatic backup ----
    var autoBackupEnabled: Boolean
        get() = sp.getBoolean("auto_backup", false)
        set(v) = sp.edit().putBoolean("auto_backup", v).apply()

    /** Folder (document tree URI) picked by the user. */
    var autoBackupFolder: String?
        get() = sp.getString("auto_backup_folder", null)
        set(v) = sp.edit().putString("auto_backup_folder", v).apply()

    /** 1 = daily, 7 = weekly. */
    var autoBackupDays: Int
        get() = sp.getInt("auto_backup_days", 7)
        set(v) = sp.edit().putInt("auto_backup_days", v).apply()

    var lastAutoBackupAt: Long
        get() = sp.getLong("auto_backup_last", 0L)
        set(v) = sp.edit().putLong("auto_backup_last", v).apply()

    var lastAutoBackupError: String?
        get() = sp.getString("auto_backup_error", null)
        set(v) = sp.edit().putString("auto_backup_error", v).apply()

    var language: AppLanguage
        get() = runCatching { AppLanguage.valueOf(sp.getString("language", null)!!) }.getOrDefault(AppLanguage.SYSTEM)
        set(v) = sp.edit().putString("language", v.name).apply()

    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(v) = sp.edit().putBoolean("onboarded", v).apply()

    var captureEnabled: Boolean
        get() = sp.getBoolean("capture_enabled", true)
        set(v) = sp.edit().putBoolean("capture_enabled", v).apply()

    /** Comma separated chat names to capture from. Blank = all chats. */
    var captureChats: String
        get() = sp.getString("capture_chats", "") ?: ""
        set(v) = sp.edit().putString("capture_chats", v).apply()
}
