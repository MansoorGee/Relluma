package com.mmstudio.relluma.data

import android.content.Context

enum class ViewMode(val columns: Int, val label: String) {
    LIST(1, "List"),
    GRID3(3, "Grid · 3 columns"),
    GRID4(4, "Grid · 4 columns"),
}

enum class SortMode(val label: String) {
    NEWEST("Newest first"),
    OLDEST("Oldest first"),
    AZ("Title A → Z"),
    ZA("Title Z → A"),
    TAG("By tag"),
}

enum class AppTheme(val label: String) {
    GOLD("Gold"),
    EMERALD("Emerald"),
    OCEAN("Ocean"),
    SUNSET("Sunset"),
    LAVENDER("Lavender"),
    ROSE("Rose"),
    DYNAMIC("Wallpaper colours"),
}

enum class ThemeMode(val label: String) {
    SYSTEM("Follow phone"),
    LIGHT("Light"),
    DARK("Dark"),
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

    var captureEnabled: Boolean
        get() = sp.getBoolean("capture_enabled", true)
        set(v) = sp.edit().putBoolean("capture_enabled", v).apply()

    /** Comma separated chat names to capture from. Blank = all chats. */
    var captureChats: String
        get() = sp.getString("capture_chats", "") ?: ""
        set(v) = sp.edit().putString("capture_chats", v).apply()
}
