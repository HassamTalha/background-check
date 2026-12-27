package com.hassamtalha.backgroundcheck

import android.app.Activity
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.ServiceConnection
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Date
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/** Switches the real settings of the phone on and off, and checks that they are noticed. */
@RunWith(AndroidJUnit4::class)
class BackgroundCheckTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val app = context.packageName

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .bufferedReader().use { it.readText() }

    private fun has(limit: Limit) = limit in BackgroundCheck.run(context).limits

    private fun becomes(limit: Limit, on: Boolean) {
        repeat(50) {
            if (has(limit) == on) return
            Thread.sleep(100)
        }
        assertEquals("$limit", on, has(limit))
    }

    private fun needsAndroid(sdk: Int) = assumeTrue("Android has this since $sdk", Build.VERSION.SDK_INT >= sdk)

    @Before
    @After
    fun normal() {
        shell("cmd appops set $app RUN_ANY_IN_BACKGROUND allow")
        shell("cmd appops set $app AUTO_REVOKE_PERMISSIONS_IF_UNUSED allow")
        shell("cmd deviceidle whitelist -$app")
        shell("cmd netpolicy set restrict-background false")
        shell("cmd power set-mode 0")
        shell("cmd battery reset")
        shell("pm grant $app android.permission.POST_NOTIFICATIONS")
    }

    @Test
    fun noticesThatBackgroundUseIsOff() {
        needsAndroid(28)
        becomes(Limit.BACKGROUND_RESTRICTED, false)
        assertFalse(BackgroundCheck.run(context).isBlocked)
        shell("cmd appops set $app RUN_ANY_IN_BACKGROUND ignore")
        becomes(Limit.BACKGROUND_RESTRICTED, true)
        assertTrue(BackgroundCheck.run(context).isBlocked)
        assertEquals("the worst comes first", Limit.BACKGROUND_RESTRICTED, BackgroundCheck.run(context).limits.first())
    }

    @Test
    fun noticesBatteryOptimization() {
        becomes(Limit.BATTERY_OPTIMIZED, true)
        shell("cmd deviceidle whitelist +$app")
        becomes(Limit.BATTERY_OPTIMIZED, false)
    }

    @Test
    fun noticesBatterySaver() {
        becomes(Limit.BATTERY_SAVER, false)
        shell("cmd battery unplug")
        shell("cmd power set-mode 1")
        becomes(Limit.BATTERY_SAVER, true)
    }

    @Test
    fun noticesDataSaver() {
        becomes(Limit.DATA_SAVER, false)
        shell("cmd netpolicy set restrict-background true")
        becomes(Limit.DATA_SAVER, true)
    }

    // One way only: Android ends an app at the moment this permission is taken away.
    @Test
    fun noticesExactAlarms() {
        becomes(Limit.EXACT_ALARMS_OFF, Build.VERSION.SDK_INT >= 34)
        shell("cmd appops set $app SCHEDULE_EXACT_ALARM allow")
        becomes(Limit.EXACT_ALARMS_OFF, false)
    }

    @Test
    fun noticesThePauseWhenUnused() {
        needsAndroid(30)
        becomes(Limit.PAUSED_IF_UNUSED, true)
        shell("cmd appops set $app AUTO_REVOKE_PERMISSIONS_IF_UNUSED ignore")
        becomes(Limit.PAUSED_IF_UNUSED, false)
    }

    @Test
    fun anEmulatorHasNoPhoneMakerPage() = assertFalse(has(Limit.PHONE_MAKER))

    @Test
    fun knowsTheMakersInAnyCase() {
        assertEquals("com.miui.securitycenter", makerPages("Xiaomi").first().component!!.packageName)
        assertEquals("com.samsung.android.lool", makerPages("samsung").first().component!!.packageName)
        assertTrue(makerPages("Google").isEmpty())
    }

    @Test
    fun everyLimitOpensAPageThatExists() {
        Limit.entries.forEach { limit ->
            val opened = mutableListOf<Intent>()
            val watching = object : ContextWrapper(context) {
                override fun startActivity(intent: Intent) {
                    if (intent.resolveActivity(packageManager) == null) throw android.content.ActivityNotFoundException()
                    opened += intent
                }
            }
            assertTrue("$limit", limit.openSettings(watching))
            assertEquals("$limit opens one page", 1, opened.size)
        }
    }

    @Test
    fun fallsBackWhenAPageIsMissingOrLocked() {
        val tried = mutableListOf<String?>()
        val locked = object : ContextWrapper(context) {
            override fun startActivity(intent: Intent) {
                tried += intent.action
                if (tried.size == 1) throw SecurityException("Permission Denial")
            }
        }
        assertTrue(Limit.BATTERY_SAVER.openSettings(locked))
        assertEquals(listOf("android.settings.BATTERY_SAVER_SETTINGS", "android.settings.APPLICATION_DETAILS_SETTINGS"), tried)

        val nothingOpens = object : ContextWrapper(context) {
            override fun startActivity(intent: Intent) = throw android.content.ActivityNotFoundException()
        }
        assertFalse(Limit.BATTERY_SAVER.openSettings(nothingOpens))
    }

    @Test
    fun tellsACrashFromAQuietEnd() {
        needsAndroid(30)
        endVictim(Victim.CRASH, Cause.CRASH)
        endVictim(Victim.EXIT, Cause.ITSELF)
        endVictim(Victim.KILL, Cause.KILLED_WITHOUT_REASON)
    }

    @Test
    fun hasNoStopsBeforeAndroid11() {
        assumeTrue(Build.VERSION.SDK_INT < 30)
        assertTrue(BackgroundCheck.run(context).stops.isEmpty())
    }

    private fun endVictim(how: String, expected: Cause) {
        val start = Date()
        val gone = CountDownLatch(1)
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, service: IBinder) = Unit
            override fun onServiceDisconnected(name: ComponentName) = gone.countDown()
        }
        val victim = Intent(context, Victim::class.java).setAction(how)
        assertTrue("The helper started", context.bindService(victim, connection, Context.BIND_AUTO_CREATE))
        assertTrue("$how ended", gone.await(15, TimeUnit.SECONDS))
        context.unbindService(connection)
        // Android first writes down that the process is gone, and the reason a moment later.
        var found: Stop? = null
        repeat(50) {
            found = BackgroundCheck.run(context).stops.firstOrNull { it.process.endsWith(":victim") && it.time >= start }
            if (found?.reason != null && found.reason != 0) return assertEquals(how, expected, found.cause)
            Thread.sleep(100)
        }
        error("Android kept no reason for $how: $found")
    }

    @Test
    fun theReportNamesWhatItFound() {
        needsAndroid(28)
        shell("cmd appops set $app RUN_ANY_IN_BACKGROUND ignore")
        becomes(Limit.BACKGROUND_RESTRICTED, true)
        assertTrue(BackgroundCheck.run(context).toString().contains("STOPS: BACKGROUND_RESTRICTED"))
    }
}

/** Lives in a process of its own, and ends it in the way it is asked to. */
class Victim : Service() {
    override fun onBind(intent: Intent): IBinder {
        Handler(Looper.getMainLooper()).postDelayed({
            when (intent.action) {
                CRASH -> error("This crash is part of the test")
                EXIT -> exitProcess(Activity.RESULT_OK)
                else -> android.os.Process.sendSignal(android.os.Process.myPid(), 9)
            }
        }, 300)
        return android.os.Binder()
    }

    companion object {
        const val CRASH = "crash"
        const val EXIT = "exit"
        const val KILL = "kill"
    }
}
