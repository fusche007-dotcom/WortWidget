package app.wortwidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import kotlin.random.Random

/** Выбор слова, перерисовка виджетов и расписание автосмены. */
object WidgetController {
    const val ACTION_NEXT = "app.wortwidget.NEXT"
    const val ACTION_LEARNED = "app.wortwidget.LEARNED"
    const val ACTION_REVEAL = "app.wortwidget.REVEAL"
    const val ACTION_TICK = "app.wortwidget.TICK"
    const val EXTRA_WORD_ID = "word_id"

    /** Текущее слово; если его ещё нет — выбирает первое. */
    fun current(context: Context): Word {
        val prefs = Prefs(context)
        WordRepository.byId(context, prefs.currentWordId)?.let { return it }
        return next(context)
    }

    /** Выбирает следующее случайное слово с учётом настроек. */
    fun next(context: Context): Word {
        val prefs = Prefs(context)
        val all = WordRepository.all(context)
        val levels = prefs.levels.ifEmpty { WordRepository.LEVELS.toSet() }
        val learned = prefs.learned
        val favorites = prefs.favorites
        val currentId = prefs.currentWordId

        val byLevel = all.filter { it.level in levels }.ifEmpty { all }
        val base = if (prefs.favoritesOnly) byLevel.filter { it.id in favorites }.ifEmpty { byLevel } else byLevel
        // Сначала невыученные; если выучено всё — повторяем всё подряд.
        val pool = base.filter { it.id !in learned }.ifEmpty { base }
        val candidates = if (pool.size > 1) pool.filter { it.id != currentId } else pool
        val word = candidates[Random.nextInt(candidates.size)]

        prefs.currentWordId = word.id
        prefs.revealed = false
        prefs.wordsSeen = prefs.wordsSeen + 1
        return word
    }

    fun widgetIds(context: Context): IntArray =
        AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, WordWidgetProvider::class.java))

    fun updateAll(context: Context) {
        val ids = widgetIds(context)
        if (ids.isEmpty()) return
        val views = buildViews(context)
        AppWidgetManager.getInstance(context).updateAppWidget(ids, views)
    }

    fun buildViews(context: Context): RemoteViews {
        val prefs = Prefs(context)
        val word = current(context)
        val v = RemoteViews(context.packageName, R.layout.widget_word)

        v.setTextViewText(R.id.w_level, word.level)
        if (word.isNoun) {
            v.setViewVisibility(R.id.w_article, View.VISIBLE)
            v.setTextViewText(R.id.w_article, word.article)
            v.setTextColor(R.id.w_article, Articles.color(word.article))
        } else {
            v.setViewVisibility(R.id.w_article, View.GONE)
        }
        v.setTextViewText(R.id.w_word, word.word)
        if (word.plural.isNotEmpty()) {
            v.setViewVisibility(R.id.w_plural, View.VISIBLE)
            v.setTextViewText(R.id.w_plural, "мн. ч.: ${word.pluralText}")
        } else {
            v.setViewVisibility(R.id.w_plural, View.GONE)
        }

        val hidden = prefs.hideTranslation && !prefs.revealed
        v.setTextViewText(R.id.w_translation, if (hidden) "👁  Нажмите, чтобы увидеть перевод" else word.translation)
        val showExample = prefs.showExample && !hidden && word.exampleDe.isNotEmpty()
        v.setViewVisibility(R.id.w_example, if (showExample) View.VISIBLE else View.GONE)
        v.setViewVisibility(R.id.w_example_ru, if (showExample) View.VISIBLE else View.GONE)
        if (showExample) {
            v.setTextViewText(R.id.w_example, word.exampleDe)
            v.setTextViewText(R.id.w_example_ru, word.exampleRu)
        }
        val isLearned = word.id in prefs.learned
        v.setImageViewResource(R.id.w_learned, if (isLearned) R.drawable.ic_check_done else R.drawable.ic_check)

        v.setOnClickPendingIntent(R.id.w_next, broadcast(context, ACTION_NEXT, 1))
        v.setOnClickPendingIntent(R.id.w_learned, broadcast(context, ACTION_LEARNED, 2))
        v.setOnClickPendingIntent(
            R.id.w_translation,
            if (hidden) broadcast(context, ACTION_REVEAL, 3) else openApp(context, word.id)
        )
        v.setOnClickPendingIntent(R.id.w_root, openApp(context, word.id))
        return v
    }

    private fun broadcast(context: Context, action: String, code: Int): PendingIntent {
        val intent = Intent(context, WordWidgetProvider::class.java).setAction(action)
        return PendingIntent.getBroadcast(
            context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openApp(context: Context, wordId: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_WORD_ID, wordId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context, 10, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Ставит (или снимает) повторяющийся будильник автосмены слова. */
    fun schedule(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = broadcast(context, ACTION_TICK, 4)
        am.cancel(pi)
        val minutes = Prefs(context).intervalMinutes
        if (minutes <= 0 || widgetIds(context).isEmpty()) return
        val interval = minutes * 60_000L
        am.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + interval, interval, pi
        )
    }
}
