package com.hassamtalha.backgroundcheck

import android.content.Context

/** Finds out what holds your app back in the background, and what stopped it last time. */
public object BackgroundCheck {

    /**
     * Looks at this app on this phone, now. Takes a few milliseconds and asks for no permission.
     *
     * @param stops how many earlier stops to read. Android itself keeps only a limited number.
     */
    @JvmStatic
    @JvmOverloads
    public fun run(context: Context, stops: Int = 10): Report {
        val app = context.applicationContext
        return Report(findLimits(app), readStops(app, stops))
    }
}

/** What [BackgroundCheck.run] found. */
public class Report internal constructor(
    /** What can hold the app back now, the worst first. */
    public val limits: List<Limit>,
    /** How the app ended the last times, the newest first. Always empty before Android 11. */
    public val stops: List<Stop>,
) {
    /** Whether something is on that stops background work, rather than only delaying it. */
    public val isBlocked: Boolean get() = limits.any { it.effect == Effect.STOPS }

    /** A short text for a log or a support message. It holds nothing about the person using the phone. */
    override fun toString(): String = buildString {
        appendLine("Android ${android.os.Build.VERSION.SDK_INT}, ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
        if (limits.isEmpty()) appendLine("Nothing holds this app back")
        limits.forEach { appendLine("${it.effect}: ${it.name}") }
        stops.forEach { appendLine("Stopped: $it") }
    }.trimEnd()
}
