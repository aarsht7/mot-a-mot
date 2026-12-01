package com.aarsht7.motamot.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import androidx.work.workDataOf
import com.aarsht7.motamot.BuildConfig
import com.aarsht7.motamot.data.Repository
import com.aarsht7.motamot.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object WidgetUpdates {
    val ACTION = "${BuildConfig.APPLICATION_ID}.widget.PRACTICE"
    const val ID = "widget_id"
    const val OP = "widget_action"
    const val SESSION = "widget_session"
    const val POSITION = "widget_position"
    const val REVEALED = "widget_revealed"
    const val TEXT_OFFSET = "widget_text_offset"
    const val NEXT_TEXT_OFFSET = "widget_next_text_offset"
    private val rendering = Mutex()

    fun ids(context: Context): IntArray = AppWidgetManager.getInstance(context)
        .getAppWidgetIds(ComponentName(context, PracticeWidgetProvider::class.java))

    fun time(context: Context): WidgetTime = WidgetTime(System.currentTimeMillis(), SystemClock.elapsedRealtime(),
        runCatching { Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT) }.getOrDefault(-1))

    suspend fun handle(context: Context, id: Int, action: WidgetAction = WidgetAction.RENDER,
                       session: String = "", position: Int = -1, revealed: Boolean = false,
                       fromTimer: Boolean = false, textOffset: Int = 0, nextTextOffset: Int = 0) = withContext(Dispatchers.IO) {
        rendering.withLock {
            val live = ids(context).toSet()
            if (id !in live) return@withLock
            val repository = Repository(context.applicationContext)
            val deck = repository.loadDeck()
            val now = time(context)
            val day = Instant.ofEpochMilli(now.wallMs).atZone(ZoneId.systemDefault()).toLocalDate().toString()
            val (_, data) = repository.updateProgress { latest ->
                val clean = latest.copy(widgetSessions = latest.widgetSessions.filterKeys { it in live })
                WidgetSessionEngine.apply(clean, deck.words, id, action, now, day, session, position, revealed,
                    textOffset, nextTextOffset)
            }
            WidgetViews.update(context, id, data, now)
            schedule(context, id, data.widgetSessions[id], now, fromTimer)
        }
    }

    /** Cosmetic/app updates refresh placed widgets without creating widgets or replacing active decks. */
    suspend fun refreshPlaced(context: Context) {
        for (id in ids(context)) try { handle(context, id) }
        catch (error: CancellationException) { throw error }
        catch (error: Exception) { Log.w("MotAMotWidget", "Could not refresh a placed widget", error) }
    }

    suspend fun remove(context: Context, removed: Set<Int>) = withContext(Dispatchers.IO) {
        rendering.withLock {
            val live = ids(context).toSet()
            Repository(context.applicationContext).updateProgress { latest ->
                latest.copy(widgetSessions = latest.widgetSessions.filterKeys { it !in removed || it in live })
            }
            removed.filterNot { it in live }.forEach { WorkManager.getInstance(context).cancelUniqueWork(workName(it)).await() }
        }
    }

    private fun workName(id: Int) = "mot-a-mot-widget-cooldown-$id"

    private suspend fun schedule(context: Context, id: Int, session: WidgetSession?, now: WidgetTime, fromTimer: Boolean) {
        val manager = WorkManager.getInstance(context)
        if (session?.complete == true) {
            val request = OneTimeWorkRequestBuilder<WidgetCooldownWorker>()
                .setInputData(workDataOf(ID to id))
                .setInitialDelay(session.remaining(now), TimeUnit.MILLISECONDS)
                .build()
            // The delay is always measured from the recorded final review, never from a resize/update.
            // Keep goAsync alive until WorkManager has durably saved the delayed request.
            // An early timer (for example after a clock change) must not cancel its own worker.
            val policy = if (fromTimer) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.REPLACE
            manager.enqueueUniqueWork(workName(id), policy, request).await()
        } else if (!fromTimer) {
            manager.cancelUniqueWork(workName(id)).await()
        }
    }

    fun requestPin(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        return manager.isRequestPinAppWidgetSupported &&
            manager.requestPinAppWidget(ComponentName(context, PracticeWidgetProvider::class.java), null, null)
    }
}

/** WorkManager persists the one-hour request across process death and reboot; no exact-alarm permission. */
class WidgetCooldownWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getInt(WidgetUpdates.ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (id <= 0) return Result.success()
        return try {
            WidgetUpdates.handle(applicationContext, id, fromTimer = true)
            Result.success()
        } catch (error: CancellationException) { throw error
        } catch (_: Exception) { Result.retry() }
    }
}
