package com.garajsaya.app.util

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

enum class Lang(val code: String, val display: String) { MS("ms", "Bahasa Melayu"), EN("en", "English") }

/**
 * App language. Compose state, so every screen re-renders instantly when it changes.
 * Default: English if the phone is set to English, otherwise Bahasa Melayu.
 */
object I18n {
    var lang by mutableStateOf(Lang.MS)
        private set

    private const val KEY = "lang"

    fun init(ctx: Context) {
        val saved = prefs(ctx).getString(KEY, null)
        lang = Lang.entries.firstOrNull { it.code == saved }
            ?: if (Locale.getDefault().language == "en") Lang.EN else Lang.MS
    }

    fun set(ctx: Context, l: Lang) {
        lang = l
        prefs(ctx).edit().putString(KEY, l.code).apply()
    }

    val locale: Locale get() = if (lang == Lang.EN) Locale.UK else Locale("ms", "MY")

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
}

/** Pick the text for the current language. */
fun t(ms: String, en: String): String = if (I18n.lang == Lang.EN) en else ms
