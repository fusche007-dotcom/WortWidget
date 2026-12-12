package app.wortwidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent

class WordWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        manager.updateAppWidget(ids, WidgetController.buildViews(context))
    }

    override fun onEnabled(context: Context) = WidgetController.schedule(context)

    override fun onDisabled(context: Context) = WidgetController.schedule(context)

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val prefs = Prefs(context)
        when (intent.action) {
            WidgetController.ACTION_NEXT, WidgetController.ACTION_TICK -> WidgetController.next(context)
            WidgetController.ACTION_REVEAL -> prefs.revealed = true
            WidgetController.ACTION_LEARNED -> {
                val id = WidgetController.current(context).id
                val wasLearned = id in prefs.learned
                prefs.toggleLearned(id)
                if (!wasLearned) WidgetController.next(context)
            }
            else -> return
        }
        WidgetController.updateAll(context)
    }
}
