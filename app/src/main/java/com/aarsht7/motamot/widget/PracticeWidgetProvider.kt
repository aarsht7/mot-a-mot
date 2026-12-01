package com.aarsht7.motamot.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import com.aarsht7.motamot.model.WidgetAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/** Local widget taps run in the app process, without launching an activity. */
class PracticeWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == WidgetUpdates.ACTION) {
            val id = intent.getIntExtra(WidgetUpdates.ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            val action = runCatching { WidgetAction.valueOf(intent.getStringExtra(WidgetUpdates.OP).orEmpty()) }.getOrNull() ?: return
            if (id <= 0) return
            dispatch(context, intArrayOf(id)) {
                WidgetUpdates.handle(context, id, action,
                    intent.getStringExtra(WidgetUpdates.SESSION).orEmpty(),
                    intent.getIntExtra(WidgetUpdates.POSITION, -1),
                    intent.getBooleanExtra(WidgetUpdates.REVEALED, false),
                    textOffset = intent.getIntExtra(WidgetUpdates.TEXT_OFFSET, 0),
                    nextTextOffset = intent.getIntExtra(WidgetUpdates.NEXT_TEXT_OFFSET, 0))
            }
        } else super.onReceive(context, intent)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        dispatch(context, ids) { ids.forEach { WidgetUpdates.handle(context, it) } }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        dispatch(context, intArrayOf(id)) { WidgetUpdates.handle(context, id) }
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        dispatch(context, ids) { WidgetUpdates.remove(context, ids.toSet()) }
    }

    private fun dispatch(context: Context, ids: IntArray, block: suspend () -> Unit) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { withTimeout(8_000) { block() } }
            catch (error: Exception) {
                Log.e("MotAMotWidget", "Widget update failed", error)
                ids.forEach { WidgetViews.showError(context, it) }
            } finally { pending.finish() }
        }
    }
}
