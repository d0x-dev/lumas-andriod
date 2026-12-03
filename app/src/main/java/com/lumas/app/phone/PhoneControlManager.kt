package com.lumas.app.phone

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import com.lumas.app.data.ImageAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

data class PhoneActionResult(
    val text: String,
    val screenshot: ImageAttachment? = null,
    val isError: Boolean = false
)

class PhoneControlManager(private val context: Context) {

    fun isAccessibilityEnabled(): Boolean = LumasAccessibilityService.isConnected()

    fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    suspend fun listInstalledApps(): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }
        resolved.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
            label to pkg
        }.distinctBy { it.second }.sortedBy { it.first.lowercase() }
    }

    suspend fun openApp(target: String): PhoneActionResult {
        val query = target.trim()
        if (query.isEmpty()) {
            return PhoneActionResult("Target app name or package is required.", isError = true)
        }
        val pm = context.packageManager
        val apps = listInstalledApps()
        val match = apps.firstOrNull { it.second.equals(query, ignoreCase = true) }
            ?: apps.firstOrNull { it.first.equals(query, ignoreCase = true) }
            ?: apps.firstOrNull { it.first.contains(query, ignoreCase = true) }
            ?: apps.firstOrNull { it.second.contains(query, ignoreCase = true) }

        if (match == null) {
            return PhoneActionResult("App not found matching '$query'.", isError = true)
        }

        val launchIntent = pm.getLaunchIntentForPackage(match.second)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return PhoneActionResult("No launchable activity for ${match.first} (${match.second}).", isError = true)

        context.startActivity(launchIntent)
        delay(2000)
        return PhoneActionResult("Opened ${match.first} (${match.second}).")
    }

    suspend fun executeAction(attrs: Map<String, String>): PhoneActionResult {
        val action = attrs["action"].orEmpty().lowercase()

        if (action == "open_app") {
            val target = attrs["target"] ?: attrs["app"] ?: attrs["package"] ?: ""
            return openApp(target)
        }
        if (action == "list_apps") {
            val apps = listInstalledApps()
            val formatted = apps.take(80).joinToString("\n") { "- ${it.first} (${it.second})" }
            return PhoneActionResult("Installed apps (${apps.size}):\n$formatted")
        }
        if (action == "wait") {
            val ms = attrs["ms"]?.toLongOrNull()?.coerceIn(200L, 5000L) ?: 1500L
            delay(ms)
            return PhoneActionResult("Waited ${ms}ms.")
        }

        val service = LumasAccessibilityService.instance
            ?: return PhoneActionResult(
                "Accessibility permission is not enabled. Ask the user to enable Lumas in Settings -> Accessibility -> Lumas.",
                isError = true
            )

        return when (action) {
            "screenshot" -> {
                val tree = service.dumpScreenTree()
                val shot = service.captureScreenshot()
                shot.fold(
                    onSuccess = { img ->
                        PhoneActionResult(
                            text = "Captured live screenshot and UI tree:\n$tree",
                            screenshot = img
                        )
                    },
                    onFailure = { err ->
                        PhoneActionResult(
                            text = "Screenshot unavailable (${err.message}). UI tree:\n$tree"
                        )
                    }
                )
            }

            "screen_tree", "inspect" -> {
                PhoneActionResult(service.dumpScreenTree())
            }

            "tap_text", "click_text" -> {
                val target = attrs["target"] ?: attrs["text"] ?: ""
                val (ok, msg) = service.findAndTapByText(target)
                if (ok) delay(800)
                PhoneActionResult(msg, isError = !ok)
            }

            "tap" -> {
                val x = attrs["x"]?.toFloatOrNull()
                val y = attrs["y"]?.toFloatOrNull()
                if (x == null || y == null) {
                    PhoneActionResult("tap requires numeric x and y coordinates.", isError = true)
                } else {
                    val ok = service.performTap(x, y)
                    if (ok) delay(800)
                    PhoneActionResult(if (ok) "Tapped ($x, $y)." else "Tap failed at ($x, $y).", isError = !ok)
                }
            }

            "swipe" -> {
                val x1 = attrs["x1"]?.toFloatOrNull() ?: 500f
                val y1 = attrs["y1"]?.toFloatOrNull() ?: 1400f
                val x2 = attrs["x2"]?.toFloatOrNull() ?: 500f
                val y2 = attrs["y2"]?.toFloatOrNull() ?: 500f
                val ok = service.performSwipe(x1, y1, x2, y2)
                if (ok) delay(800)
                PhoneActionResult(if (ok) "Swiped ($x1,$y1) -> ($x2,$y2)." else "Swipe failed.", isError = !ok)
            }

            "type", "input" -> {
                val text = attrs["text"].orEmpty()
                val submit = attrs["submit"]?.toBooleanStrictOrNull() ?: false
                val ok = service.inputTextOnFocused(text, submit)
                if (ok) delay(600)
                PhoneActionResult(
                    if (ok) "Typed '$text'${if (submit) " and submitted" else ""}." else "No editable focused field found.",
                    isError = !ok
                )
            }

            "back" -> {
                val ok = service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                if (ok) delay(700)
                PhoneActionResult(if (ok) "Pressed Back." else "Back action failed.", isError = !ok)
            }

            "home" -> {
                val ok = service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                if (ok) delay(700)
                PhoneActionResult(if (ok) "Pressed Home." else "Home action failed.", isError = !ok)
            }

            "recents" -> {
                val ok = service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
                if (ok) delay(700)
                PhoneActionResult(if (ok) "Opened Recents." else "Recents action failed.", isError = !ok)
            }

            "notifications" -> {
                val ok = service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
                if (ok) delay(700)
                PhoneActionResult(if (ok) "Opened Notifications." else "Notifications action failed.", isError = !ok)
            }

            else -> PhoneActionResult("Unknown phone_action: $action", isError = true)
        }
    }
}
