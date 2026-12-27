<p align="center">
  <img src="docs/banner.webp" alt="Background Check. Why did Android stop your app? And what is holding it back now?">
</p>

<p align="center">
  <a href="https://jitpack.io/#HassamTalha/background-check"><img src="https://jitpack.io/v/HassamTalha/background-check.svg" alt="Version on JitPack"></a>
  <a href="https://github.com/HassamTalha/background-check/actions"><img src="https://github.com/HassamTalha/background-check/actions/workflows/check.yml/badge.svg" alt="Tests"></a>
  <img src="https://img.shields.io/badge/Android-7%2B-1d3fbb" alt="Android 7 or newer">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-1d3fbb" alt="MIT licence"></a>
</p>

"Your app does not send me reminders." It works on your phone, so what is different on theirs?

**Background Check is a small Android library that answers that question on the phone itself.** One call tells you
what holds your app back, what ended it last time, and opens the right settings page to fix it.

- 🔎 **Nine things that hold an app back**, from a switched-off battery setting to a sleeping app
- 🧾 **How the app ended before**: a crash, low memory, a person, or a kill that nobody explains
- 🛠️ **A Fix button that works**: it opens the right page, and never crashes when a phone does not have it
- 🪶 **No dependencies**, no permission to ask for, nothing leaves the phone

## 🚀 Quick start

**1. Add JitPack** in `settings.gradle.kts`

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}
```

**2. Add the library** in your app's `build.gradle.kts`

```kotlin
implementation("com.github.HassamTalha:background-check:1.0.0")
```

**3. Ask**

```kotlin
val report = BackgroundCheck.run(context)

if (report.isBlocked) {
    val problem = report.limits.first()
    showBanner(
        text = getString(problem.title),            // Background use is switched off for this app
        onFix = { problem.openSettings(context) },  // Opens the battery page of your app
    )
}
```

## 📖 Recipes

### Show everything that holds the app back

```kotlin
report.limits.forEach { limit ->
    println("${getString(limit.title)}. ${getString(limit.help)}")
}
```

The list starts with the worst. The texts are normal string resources: put one with the same name in your app to
translate or reword it.

### Find out what ended the app

```kotlin
val last = report.stops.firstOrNull()

when (last?.cause) {
    Cause.CRASH, Cause.FROZE -> println("Our fault: ${last.detail}")
    Cause.PERSON -> println("Somebody closed it")
    Cause.LOW_MEMORY -> println("The phone needed the memory")
    Cause.KILLED_WITHOUT_REASON -> println("Killed, and Android does not say by whom")
    else -> println("Nothing to worry about")
}
```

### Put it in a support message

```kotlin
val text = report.toString()
```

```
Android 37, Google sdk_gphone64_arm64
STOPS: BACKGROUND_RESTRICTED
DELAYS: BATTERY_OPTIMIZED
Stopped: Sun Dec 27 18:20:11 GMT 2026, CRASH on screen (reason 4, crash)
```

### Look again when people come back

```kotlin
override fun onResume() {
    super.onResume()
    showReport(BackgroundCheck.run(this))
}
```

## 🧭 What it finds

| `Limit` | Effect | From Android |
|---|---|---|
| 🔴 `BACKGROUND_RESTRICTED` | Background use is switched off for your app | 9 |
| 🟠 `RARELY_USED` | Android put the app to sleep, because it is hardly used | 9 |
| 🟠 `DATA_SAVER` | No internet in the background on mobile data | 7 |
| 🟠 `BATTERY_SAVER` | Work waits until Battery Saver is off | 7 |
| 🟠 `EXACT_ALARMS_OFF` | Alarms can go off late. Only if your app declares them | 12 |
| 🟠 `BATTERY_OPTIMIZED` | Work is grouped and delayed. **This is normal** | 7 |
| 🟠 `PAUSED_IF_UNUSED` | After months without use, Android stops the app | 11 |
| ⚪ `NOTIFICATIONS_OFF` | The work runs, but nobody sees it | 7 |
| ❔ `PHONE_MAKER` | This phone has its own switch, such as Autostart | 7 |

How the app ended before is known from Android 11. On older phones, `report.stops` is empty.

## ⚠️ Good to know

- **Nobody can read a phone maker's own switch.** Xiaomi, Oppo, Vivo, Huawei, Samsung and others keep it to
  themselves. The library says that the switch exists and opens its page. It never claims to know the answer.
- **Those pages are not documented and can move.** I collected them from other open projects and could not test
  them on every phone. When a page is missing or locked, the app's normal settings page opens.
- **Do not ask everybody to switch battery optimization off.** Most apps work well with it, and Google Play has
  [rules about asking](https://developer.android.com/training/monitoring-device-state/doze-standby#exemption-cases).
- It explains and opens settings. It does not keep an app alive by force, and nothing can do that properly.

## 📱 Try the sample

```bash
git clone https://github.com/HassamTalha/background-check
cd background-check
./gradlew :sample:installDebug
```

Press **Crash**, open it again, and it tells you what happened.

## 🤝 Help out

**Have a Xiaomi, Oppo, Vivo, Huawei, Honor, Samsung, OnePlus or Asus phone?** Run the sample, press **Fix** next to
"This phone has its own background setting", and
[tell me what opened](https://github.com/HassamTalha/background-check/issues). New pages go in
[`PhoneMakers.kt`](library/src/main/kotlin/com/hassamtalha/backgroundcheck/PhoneMakers.kt).

The tests switch the real settings of a phone on and off, so run them on an emulator:

```bash
./gradlew :library:connectedDebugAndroidTest
```

Made by [Hassam Talha](https://hassam-talha.web.app). [MIT licence](LICENSE).
