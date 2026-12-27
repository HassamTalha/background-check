package com.hassamtalha.backgroundcheck

import android.app.ActivityManager
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.usage.UsageStatsManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.annotation.StringRes

/** How much a [Limit] matters. */
public enum class Effect {
    /** Background work does not run. */
    STOPS,

    /** Background work runs later than you asked. This can be normal. */
    DELAYS,

    /** The work runs, but people do not see it. */
    HIDES,

    /** The phone maker keeps this setting to itself, so no app can read it. */
    UNKNOWN,
}

/** Something that can hold your app back in the background. The order is from bad to mild. */
public enum class Limit(
    public val effect: Effect,
    /** What is wrong, in words for the people who use your app. */
    @get:StringRes public val title: Int,
    /** What they can do about it. */
    @get:StringRes public val help: Int,
) {
    /** Somebody switched background use off for this app. Android 9 and newer. */
    BACKGROUND_RESTRICTED(
        Effect.STOPS, R.string.background_check_restricted, R.string.background_check_restricted_help,
    ),

    /** The app is in the "rare" or "restricted" standby bucket. Android 9 and newer. */
    RARELY_USED(
        Effect.DELAYS, R.string.background_check_rarely_used, R.string.background_check_rarely_used_help,
    ),

    /** Data Saver keeps this app offline in the background. Only on mobile data, not on Wi-Fi. */
    DATA_SAVER(
        Effect.DELAYS, R.string.background_check_data_saver, R.string.background_check_data_saver_help,
    ),

    /** Battery Saver is on for the whole phone. */
    BATTERY_SAVER(
        Effect.DELAYS, R.string.background_check_battery_saver, R.string.background_check_battery_saver_help,
    ),

    /** The app declares exact alarms, but may not set them. Android 12 and newer. */
    EXACT_ALARMS_OFF(
        Effect.DELAYS, R.string.background_check_exact_alarms_off, R.string.background_check_exact_alarms_off_help,
    ),

    /** The normal state of an app. Only ask people to change it if your app really needs that. */
    BATTERY_OPTIMIZED(
        Effect.DELAYS, R.string.background_check_battery_optimized, R.string.background_check_battery_optimized_help,
    ),

    /** After some months without use, Android will stop the app and take its permissions back. Android 11 and newer. */
    PAUSED_IF_UNUSED(
        Effect.DELAYS, R.string.background_check_unused_pause, R.string.background_check_unused_pause_help,
    ),

    /** People have switched notifications off, or never allowed them. */
    NOTIFICATIONS_OFF(
        Effect.HIDES, R.string.background_check_notifications_off, R.string.background_check_notifications_off_help,
    ),

    /** The phone maker added a switch of its own, such as Autostart. */
    PHONE_MAKER(
        Effect.UNKNOWN, R.string.background_check_phone_maker, R.string.background_check_phone_maker_help,
    ),
    ;

    /**
     * Opens the best settings page there is for this limit, and falls back to the app's own page
     * in the settings. Does not throw when a phone does not have a page, or guards it.
     *
     * @return whether a page opened.
     */
    public fun openSettings(context: Context): Boolean =
        pagesFor(this, context).any { page ->
            try {
                context.startActivity(page.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            } catch (_: ActivityNotFoundException) {
                false
            } catch (_: SecurityException) {
                // Some makers have the page, but do not let other apps open it.
                false
            }
        }
}

internal fun pagesFor(limit: Limit, context: Context): List<Intent> {
    val app = Uri.fromParts("package", context.packageName, null)
    val best = when (limit) {
        Limit.PHONE_MAKER -> makerPages(Build.MANUFACTURER)
        Limit.BATTERY_OPTIMIZED -> listOf(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        Limit.BATTERY_SAVER -> listOf(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
        Limit.DATA_SAVER -> listOf(Intent(Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS, app))
        Limit.EXACT_ALARMS_OFF ->
            if (Build.VERSION.SDK_INT >= 31) listOf(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, app)) else emptyList()
        Limit.NOTIFICATIONS_OFF ->
            if (Build.VERSION.SDK_INT >= 26) {
                listOf(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                )
            } else {
                emptyList()
            }
        // The app's own battery page. It is not documented, so a phone may not have it.
        Limit.BACKGROUND_RESTRICTED, Limit.RARELY_USED ->
            listOf(Intent("android.settings.VIEW_ADVANCED_POWER_USAGE_DETAIL", app))
        Limit.PAUSED_IF_UNUSED -> emptyList()
    }
    return best + Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app)
}

internal fun findLimits(context: Context): List<Limit> = Limit.entries.filter { isOn(it, context) }

private fun isOn(limit: Limit, context: Context): Boolean =
    when (limit) {
        Limit.BACKGROUND_RESTRICTED ->
            Build.VERSION.SDK_INT >= 28 && context.service<ActivityManager>().isBackgroundRestricted
        Limit.DATA_SAVER ->
            context.service<ConnectivityManager>().restrictBackgroundStatus ==
                ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
        Limit.RARELY_USED ->
            Build.VERSION.SDK_INT >= 28 && context.service<UsageStatsManager>().appStandbyBucket >= UsageStatsManager.STANDBY_BUCKET_RARE
        Limit.BATTERY_SAVER -> context.service<PowerManager>().isPowerSaveMode
        Limit.EXACT_ALARMS_OFF ->
            Build.VERSION.SDK_INT >= 31 && declares(context, "android.permission.SCHEDULE_EXACT_ALARM") &&
                !context.service<AlarmManager>().canScheduleExactAlarms()
        Limit.BATTERY_OPTIMIZED ->
            !context.service<PowerManager>().isIgnoringBatteryOptimizations(context.packageName)
        Limit.PAUSED_IF_UNUSED -> Build.VERSION.SDK_INT >= 30 && !context.packageManager.isAutoRevokeWhitelisted
        Limit.NOTIFICATIONS_OFF -> !context.service<NotificationManager>().areNotificationsEnabled()
        Limit.PHONE_MAKER -> makerPages(Build.MANUFACTURER).any { isInstalled(it.component!!.packageName, context) }
    }

private inline fun <reified T : Any> Context.service(): T = getSystemService(T::class.java)

private fun declares(context: Context, permission: String): Boolean =
    context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        .requestedPermissions.orEmpty().contains(permission)

private fun isInstalled(name: String, context: Context): Boolean = try {
    context.packageManager.getPackageInfo(name, 0)
    true
} catch (_: PackageManager.NameNotFoundException) {
    false
}
