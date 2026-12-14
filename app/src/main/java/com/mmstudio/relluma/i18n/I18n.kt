package com.mmstudio.relluma.i18n


import android.content.Context
import org.json.JSONObject
import java.util.Locale

/** Languages offered in Settings. */
enum class AppLanguage(val code: String?, val nativeName: String) {
    SYSTEM(null, ""),
    EN("en", "English"),
    AR("ar", "العربية"),
    UR("ur", "اردو"),
}

/**
 * Simple translations: the English text is the key, and assets/i18n/<code>.json
 * holds the translations. Placeholders are {0}, {1}… Anything missing falls back
 * to English, so a new screen never shows blanks.
 */
object I18n {
    private const val TRANSLATED = "ar,ur"

    @Volatile private var table: Map<String, String> = emptyMap()

    /** "en", "ar" or "ur". */
    @Volatile var active: String = "en"
        private set

    val isRtl: Boolean get() = active == "ar" || active == "ur"

    val locale: Locale get() = Locale.forLanguageTag(active)

    fun init(ctx: Context, choice: AppLanguage) {
        val code = choice.code ?: Locale.getDefault().language.takeIf { it in TRANSLATED.split(',') } ?: "en"
        active = code
        table = if (code == "en") emptyMap() else load(ctx, code)
    }

    private fun load(ctx: Context, code: String): Map<String, String> = runCatching {
        val text = ctx.assets.open("i18n/$code.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val o = JSONObject(text)
        val out = HashMap<String, String>(o.length())
        o.keys().forEach { k -> out[k] = o.getString(k) }
        out
    }.getOrDefault(emptyMap())

    fun t(en: String, vararg args: Any?): String {
        var s = table[en] ?: en
        args.forEachIndexed { i, a -> s = s.replace("{$i}", a.toString()) }
        return s
    }
}

/** Translate [en] into the app language; {0}, {1}… are replaced by [args]. */
fun tr(en: String, vararg args: Any?): String = I18n.t(en, *args)
