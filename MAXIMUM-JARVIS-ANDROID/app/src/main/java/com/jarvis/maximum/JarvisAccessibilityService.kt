package com.jarvis.maximum

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityNodeInfo

class JarvisAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: android.view.accessibility.AccessibilityEvent?) {}
    override fun onInterrupt() {}

    companion object {
        @Volatile var instance: JarvisAccessibilityService? = null
        fun run(command: String): Boolean = instance?.perform(command) ?: false
    }

    override fun onServiceConnected() { super.onServiceConnected(); instance = this }
    override fun onDestroy() { if (instance === this) instance = null; super.onDestroy() }

    private fun perform(command: String): Boolean {
        return when {
            command.contains("scroll down") || command.contains("ତଳକୁ ସ୍କ୍ରୋଲ") -> scroll(false)
            command.contains("scroll up") || command.contains("ଉପରକୁ ସ୍କ୍ରୋଲ") -> scroll(true)
            command == "back" || command.contains("ପଛକୁ ଯାଅ") -> performGlobalAction(GLOBAL_ACTION_BACK)
            command == "home" || command.contains("ହୋମକୁ ଯାଅ") -> performGlobalAction(GLOBAL_ACTION_HOME)
            command.startsWith("click ") -> clickText(command.removePrefix("click ").trim())
            else -> false
        }
    }

    private fun scroll(up: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val node = findScrollable(root) ?: root
        val action = if (up) AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD else AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        return node.performAction(action)
    }

    private fun findScrollable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val found = node.getChild(i)?.let { findScrollable(it) }
            if (found != null) return found
        }
        return null
    }

    private fun clickText(label: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val nodes = root.findAccessibilityNodeInfosByText(label)
        for (node in nodes) {
            var current: AccessibilityNodeInfo? = node
            while (current != null) {
                if (current.isClickable && current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
                current = current.parent
            }
        }
        return false
    }
}
