package com.lumas.app.phone

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.lumas.app.data.ImageAttachment
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.Executors
import kotlin.coroutines.resume

class LumasAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: LumasAccessibilityService? = null
            private set

        fun isConnected(): Boolean = instance != null
    }

    private val screenshotExecutor = Executors.newSingleThreadExecutor()

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Events handled on demand when inspecting screen
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        screenshotExecutor.shutdownNow()
        super.onDestroy()
    }

    fun dumpScreenTree(maxNodes: Int = 110): String {
        val root = rootInActiveWindow ?: return "No active window available."
        val dm = resources.displayMetrics
        val lines = mutableListOf<String>()
        val pkg = root.packageName?.toString() ?: "unknown"
        lines.add("Screen: ${dm.widthPixels}x${dm.heightPixels} | Active package: $pkg")

        fun visit(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || lines.size >= maxNodes) return
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val viewId = node.viewIdResourceName?.substringAfterLast("/")?.orEmpty().orEmpty()
            val clickable = node.isClickable
            val editable = node.isEditable
            val scrollable = node.isScrollable

            if (text.isNotEmpty() || desc.isNotEmpty() || clickable || editable || scrollable) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                val cx = rect.centerX()
                val cy = rect.centerY()
                val flags = buildList {
                    if (clickable) add("click")
                    if (editable) add("edit")
                    if (scrollable) add("scroll")
                }.joinToString(",")
                val label = when {
                    text.isNotEmpty() && desc.isNotEmpty() -> "\"$text\" ($desc)"
                    text.isNotEmpty() -> "\"$text\""
                    desc.isNotEmpty() -> "($desc)"
                    viewId.isNotEmpty() -> "#$viewId"
                    else -> node.className?.toString()?.substringAfterLast(".") ?: "Node"
                }
                val indent = "  ".repeat(depth.coerceAtMost(4))
                lines.add("$indent- $label [$flags] center=($cx,$cy)")
            }

            for (i in 0 until node.childCount) {
                if (lines.size >= maxNodes) break
                visit(node.getChild(i), depth + 1)
            }
        }

        visit(root, 0)
        return lines.joinToString("\n")
    }

    suspend fun findAndTapByText(query: String): Pair<Boolean, String> {
        val root = rootInActiveWindow ?: return false to "No active window available."
        val q = query.trim()
        if (q.isEmpty()) return false to "Target text is required."

        val exactMatches = mutableListOf<AccessibilityNodeInfo>()
        val partialMatches = mutableListOf<AccessibilityNodeInfo>()

        fun collect(node: AccessibilityNodeInfo?) {
            if (node == null) return
            val t = node.text?.toString()?.trim().orEmpty()
            val d = node.contentDescription?.toString()?.trim().orEmpty()
            if (t.equals(q, ignoreCase = true) || d.equals(q, ignoreCase = true)) {
                exactMatches.add(node)
            } else if (t.contains(q, ignoreCase = true) || d.contains(q, ignoreCase = true)) {
                partialMatches.add(node)
            }
            for (i in 0 until node.childCount) {
                collect(node.getChild(i))
            }
        }

        collect(root)
        val target = exactMatches.firstOrNull() ?: partialMatches.firstOrNull()
            ?: return false to "No element found matching '$query'."

        val rect = Rect()
        target.getBoundsInScreen(rect)
        val cx = rect.centerX().toFloat()
        val cy = rect.centerY().toFloat()

        var clickableNode: AccessibilityNodeInfo? = target
        while (clickableNode != null && !clickableNode.isClickable) {
            clickableNode = clickableNode.parent
        }
        if (clickableNode != null && clickableNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return true to "Clicked '$query' at (${cx.toInt()}, ${cy.toInt()})."
        }

        val tapped = performTap(cx, cy)
        return tapped to if (tapped) "Tapped '$query' at (${cx.toInt()}, ${cy.toInt()})." else "Tap failed for '$query'."
    }

    suspend fun captureScreenshot(): Result<ImageAttachment> = suspendCancellableCoroutine { cont ->
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            cont.resume(Result.failure(IllegalStateException("Screenshot API requires Android 11+ (API 30)")))
            return@suspendCancellableCoroutine
        }
        try {
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                screenshotExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        val hwBuffer = screenshot.hardwareBuffer
                        val colorSpace = screenshot.colorSpace
                        val hwBitmap = Bitmap.wrapHardwareBuffer(hwBuffer, colorSpace)
                        hwBuffer.close()
                        if (hwBitmap == null) {
                            cont.resume(Result.failure(IllegalStateException("Failed to decode screenshot")))
                            return
                        }
                        val softBitmap = hwBitmap.copy(Bitmap.Config.ARGB_8888, false)
                        hwBitmap.recycle()

                        val maxDim = 1280
                        val scale = minOf(1f, maxDim.toFloat() / maxOf(softBitmap.width, softBitmap.height))
                        val scaled = if (scale < 1f) {
                            Bitmap.createScaledBitmap(
                                softBitmap,
                                (softBitmap.width * scale).toInt(),
                                (softBitmap.height * scale).toInt(),
                                true
                            ).also { softBitmap.recycle() }
                        } else {
                            softBitmap
                        }

                        val out = ByteArrayOutputStream()
                        scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
                        scaled.recycle()

                        val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                        cont.resume(
                            Result.success(
                                ImageAttachment(
                                    id = UUID.randomUUID().toString(),
                                    mimeType = "image/jpeg",
                                    base64Data = b64,
                                    fileName = "phone_screen.jpg"
                                )
                            )
                        )
                    }

                    override fun onFailure(errorCode: Int) {
                        cont.resume(Result.failure(IllegalStateException("Screenshot failed (code $errorCode)")))
                    }
                }
            )
        } catch (e: Exception) {
            cont.resume(Result.failure(e))
        }
    }

    suspend fun performTap(x: Float, y: Float): Boolean = suspendCancellableCoroutine { cont ->
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0, 80)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val dispatched = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                if (cont.isActive) cont.resume(true)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                if (cont.isActive) cont.resume(false)
            }
        }, null)
        if (!dispatched && cont.isActive) cont.resume(false)
    }

    suspend fun performSwipe(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        durationMs: Long = 400L
    ): Boolean = suspendCancellableCoroutine { cont ->
        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, durationMs.coerceIn(120L, 2000L))
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val dispatched = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                if (cont.isActive) cont.resume(true)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                if (cont.isActive) cont.resume(false)
            }
        }, null)
        if (!dispatched && cont.isActive) cont.resume(false)
    }

    suspend fun inputTextOnFocused(text: String, submit: Boolean = false): Boolean {
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: findFirstEditable(root)
            ?: return false

        focused.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val setOk = focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        if (setOk && submit && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            delay(250)
            focused.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
        }
        return setOk
    }

    private fun findFirstEditable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable) return node
        for (i in 0 until node.childCount) {
            findFirstEditable(node.getChild(i))?.let { return it }
        }
        return null
    }
}
