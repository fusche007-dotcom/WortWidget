package app.wortwidget

import android.content.Context
import android.content.SharedPreferences

/** Все настройки и прогресс хранятся локально на устройстве. */
class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("wortwidget", Context.MODE_PRIVATE)

    var levels: Set<String>
        get() = sp.getStringSet("levels", null)?.toSet() ?: WordRepository.LEVELS.toSet()
        set(v) = sp.edit().putStringSet("levels", v).apply()

    var favorites: Set<Int>
        get() = ids("favorites")
        set(v) = putIds("favorites", v)

    var learned: Set<Int>
        get() = ids("learned")
        set(v) = putIds("learned", v)

    /** Текущее слово виджета (-1 — ещё не выбрано). */
    var currentWordId: Int
        get() = sp.getInt("current", -1)
        set(v) = sp.edit().putInt("current", v).apply()

    var revealed: Boolean
        get() = sp.getBoolean("revealed", false)
        set(v) = sp.edit().putBoolean("revealed", v).apply()

    /** Интервал автосмены слова в минутах, 0 — только вручную. */
    var intervalMinutes: Int
        get() = sp.getInt("interval", 60)
        set(v) = sp.edit().putInt("interval", v).apply()

    var hideTranslation: Boolean
        get() = sp.getBoolean("hide_translation", false)
        set(v) = sp.edit().putBoolean("hide_translation", v).apply()

    var showExample: Boolean
        get() = sp.getBoolean("show_example", true)
        set(v) = sp.edit().putBoolean("show_example", v).apply()

    var favoritesOnly: Boolean
        get() = sp.getBoolean("favorites_only", false)
        set(v) = sp.edit().putBoolean("favorites_only", v).apply()

    var wordsSeen: Int
        get() = sp.getInt("seen", 0)
        set(v) = sp.edit().putInt("seen", v).apply()

    var quizCorrect: Int
        get() = sp.getInt("quiz_correct", 0)
        set(v) = sp.edit().putInt("quiz_correct", v).apply()

    var quizTotal: Int
        get() = sp.getInt("quiz_total", 0)
        set(v) = sp.edit().putInt("quiz_total", v).apply()

    var bestStreak: Int
        get() = sp.getInt("best_streak", 0)
        set(v) = sp.edit().putInt("best_streak", v).apply()

    fun toggleFavorite(id: Int) {
        favorites = favorites.toggle(id)
    }

    fun toggleLearned(id: Int) {
        learned = learned.toggle(id)
    }

    fun resetProgress() {
        sp.edit()
            .remove("favorites").remove("learned").remove("seen")
            .remove("quiz_correct").remove("quiz_total").remove("best_streak")
            .apply()
    }

    private fun ids(key: String): Set<Int> =
        sp.getStringSet(key, emptySet())!!.mapNotNull { it.toIntOrNull() }.toSet()

    private fun putIds(key: String, v: Set<Int>) =
        sp.edit().putStringSet(key, v.map { it.toString() }.toSet()).apply()

    private fun Set<Int>.toggle(id: Int) = if (id in this) this - id else this + id
}
