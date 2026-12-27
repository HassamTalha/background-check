package com.hassamtalha.backgroundcheck

import android.content.ComponentName
import android.content.Intent

/**
 * Pages that phone makers added for background use. None of them is documented, and an update can
 * move or lock them, so [Limit.openSettings] tries them in order and has a safe page at the end.
 *
 * To add a phone: put its page here and its package in the manifest, under queries.
 */
private val pages: Map<String, List<String>> = run {
    val xiaomi = listOf("com.miui.securitycenter/com.miui.permcenter.autostart.AutoStartManagementActivity")
    val oppo = listOf(
        "com.coloros.safecenter/com.coloros.safecenter.permission.startup.StartupAppListActivity",
        "com.coloros.safecenter/com.coloros.safecenter.startupapp.StartupAppListActivity",
        "com.oppo.safe/com.oppo.safe.permission.startup.StartupAppListActivity",
    )
    val vivo = listOf(
        "com.vivo.permissionmanager/com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
        "com.iqoo.secure/com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
        "com.iqoo.secure/com.iqoo.secure.ui.phoneoptimize.BgStartUpManager",
    )
    val huawei = listOf(
        "com.huawei.systemmanager/com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        "com.huawei.systemmanager/com.huawei.systemmanager.optimize.process.ProtectActivity",
    )
    mapOf(
        "xiaomi" to xiaomi,
        "redmi" to xiaomi,
        "poco" to xiaomi,
        "oppo" to oppo,
        "realme" to oppo,
        "oneplus" to listOf(
            "com.oneplus.security/com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity",
        ) + oppo,
        "vivo" to vivo,
        "iqoo" to vivo,
        "huawei" to huawei,
        "honor" to huawei,
        "samsung" to listOf(
            "com.samsung.android.lool/com.samsung.android.sm.battery.ui.BatteryActivity",
            "com.samsung.android.lool/com.samsung.android.sm.ui.battery.BatteryActivity",
        ),
        "asus" to listOf(
            "com.asus.mobilemanager/com.asus.mobilemanager.powersaver.PowerSaverSettings",
            "com.asus.mobilemanager/com.asus.mobilemanager.autostart.AutoStartActivity",
        ),
    )
}

internal fun makerPages(maker: String): List<Intent> =
    pages[maker.trim().lowercase()].orEmpty().map { page ->
        val (app, screen) = page.split('/')
        Intent().setComponent(ComponentName(app, screen))
    }
