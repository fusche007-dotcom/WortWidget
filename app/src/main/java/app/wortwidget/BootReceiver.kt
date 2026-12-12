package app.wortwidget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** После перезагрузки или обновления приложения заново ставит автосмену слова. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        WidgetController.schedule(context)
        WidgetController.updateAll(context)
    }
}
