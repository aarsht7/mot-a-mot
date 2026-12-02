package com.aarsht7.motamot

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DevelopmentIdentityTest {
    @Test fun developmentApkHasItsOwnIdentityAndLauncherLabels() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("com.aarsht7.motamot.dev", BuildConfig.APPLICATION_ID)
        assertTrue(BuildConfig.VERSION_NAME.endsWith("-dev"))
        assertEquals("Mot à Mot Dev", context.applicationInfo.loadLabel(context.packageManager).toString())
        assertEquals("Mot à Mot Dev · 15-card practice", context.getString(R.string.widget_label))
        assertEquals("Open Mot à Mot Dev", context.getString(R.string.widget_open_app))
    }
}
