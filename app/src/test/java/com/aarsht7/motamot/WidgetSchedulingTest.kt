package com.aarsht7.motamot

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.aarsht7.motamot.data.Repository
import com.aarsht7.motamot.model.*
import com.aarsht7.motamot.widget.PracticeWidgetProvider
import com.aarsht7.motamot.widget.WidgetUpdates
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetSchedulingTest {
    @Test fun `completion schedules a persistent hour request and manual refresh cancels it`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        WorkManagerTestInitHelper.initializeTestWorkManager(context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        val manager = WorkManager.getInstance(context)
        val widgets = AppWidgetManager.getInstance(context)
        shadowOf(widgets).addBoundWidget(7, AppWidgetProviderInfo().apply {
            provider = ComponentName(context, PracticeWidgetProvider::class.java)
            initialLayout = R.layout.widget_practice
        })
        val repository = Repository(context)
        val words = repository.loadDeck().words
        val time = WidgetUpdates.time(context)
        val day = "2026-12-01"
        var data = WidgetSessionEngine.apply(LearningData(), words, 7, WidgetAction.RENDER, time, day)
        repeat(15) {
            val question = data.widgetSessions.getValue(7)
            data = WidgetSessionEngine.apply(data, words, 7, WidgetAction.REVEAL, time, day,
                question.id, question.position, false)
            data = WidgetSessionEngine.apply(data, words, 7, WidgetAction.KNOWN, time, day,
                question.id, question.position, true)
        }
        repository.updateProgress { data }
        WidgetUpdates.handle(context, 7)
        val request = manager.getWorkInfosForUniqueWork("mot-a-mot-widget-cooldown-7").get().single { !it.state.isFinished }
        assertEquals(WorkInfo.State.ENQUEUED, request.state)
        assertTrue("Only a few seconds may pass during setup", request.initialDelayMillis in 3_580_000L..3_600_000L)
        val finished = repository.load().data.widgetSessions.getValue(7)
        WidgetUpdates.handle(context, 7, WidgetAction.REFRESH, finished.id, finished.position, false)
        assertTrue(manager.getWorkInfosForUniqueWork("mot-a-mot-widget-cooldown-7").get().all { it.state.isFinished })
        val fresh = Repository(context).load().data.widgetSessions.getValue(7)
        assertFalse(fresh.complete)
        assertNotEquals(finished.id, fresh.id)
    }
}
