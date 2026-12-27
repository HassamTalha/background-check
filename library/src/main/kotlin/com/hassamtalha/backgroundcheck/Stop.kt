package com.hassamtalha.backgroundcheck

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import java.util.Date

/** Who or what ended the app. */
public enum class Cause {
    /** An error in the app itself, in Kotlin, Java or native code. */
    CRASH,

    /** The app did not react for too long, so Android closed it (an ANR). */
    FROZE,

    /** The app used too much memory, battery or processor time. */
    USED_TOO_MUCH,

    /** The phone needed the memory for something else. Normal, and not a fault of the app. */
    LOW_MEMORY,

    /** Somebody pressed Force stop, or swiped the app away. */
    PERSON,

    /** The app was updated, switched off, or a permission changed. */
    CHANGED,

    /** The app ended itself. */
    ITSELF,

    /** The system ended it for a reason of its own. [Stop.detail] can say more. */
    SYSTEM,

    /**
     * Something killed it and Android does not say who. Low memory looks like this on some phones,
     * and so do the battery apps of some phone makers.
     */
    KILLED_WITHOUT_REASON,
}

/** One time that the app ended. */
public class Stop internal constructor(
    public val time: Date,
    public val cause: Cause,
    /** Whether people were using the app at that moment. */
    public val wasOnScreen: Boolean,
    /** The process, for apps with more than one. */
    public val process: String,
    /** Android's own number, one of the `REASON_` values of `ApplicationExitInfo`. */
    public val reason: Int,
    /** What Android wrote down about it. Meant for developers, and often empty. */
    public val detail: String?,
) {
    override fun toString(): String =
        "$time, $cause${if (wasOnScreen) " on screen" else " in the background"} (reason $reason${detail?.let { ", $it" }.orEmpty()})"
}

internal fun readStops(context: Context, most: Int): List<Stop> {
    if (Build.VERSION.SDK_INT < 30 || most <= 0) return emptyList()
    return context.getSystemService(ActivityManager::class.java)
        .getHistoricalProcessExitReasons(null, 0, most)
        .map(::stopOf)
}

@RequiresApi(30)
private fun stopOf(info: ApplicationExitInfo) = Stop(
    time = Date(info.timestamp),
    cause = causeOf(info.reason),
    wasOnScreen = info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND,
    process = info.processName,
    reason = info.reason,
    detail = info.description?.takeIf(String::isNotBlank),
)

internal fun causeOf(reason: Int): Cause = when (reason) {
    ApplicationExitInfo.REASON_CRASH,
    ApplicationExitInfo.REASON_CRASH_NATIVE,
    ApplicationExitInfo.REASON_INITIALIZATION_FAILURE,
    -> Cause.CRASH
    ApplicationExitInfo.REASON_ANR -> Cause.FROZE
    ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> Cause.USED_TOO_MUCH
    ApplicationExitInfo.REASON_LOW_MEMORY -> Cause.LOW_MEMORY
    ApplicationExitInfo.REASON_USER_REQUESTED,
    ApplicationExitInfo.REASON_USER_STOPPED,
    -> Cause.PERSON
    ApplicationExitInfo.REASON_PERMISSION_CHANGE,
    ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE,
    ApplicationExitInfo.REASON_PACKAGE_UPDATED,
    -> Cause.CHANGED
    ApplicationExitInfo.REASON_EXIT_SELF -> Cause.ITSELF
    ApplicationExitInfo.REASON_SIGNALED,
    ApplicationExitInfo.REASON_UNKNOWN,
    -> Cause.KILLED_WITHOUT_REASON
    else -> Cause.SYSTEM
}
