package com.example.friendadder.engine

import android.graphics.Rect
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import com.example.friendadder.core.TextMatcher

class ButtonRef(val node: AccessibilityNodeInfo, val bounds: Rect, val cardId: Int) {
    val positionKey: String = bounds.flattenToString()
    val top: Int get() = bounds.top
    val left: Int get() = bounds.left
}

class ScreenSnapshot(
    val addButtons: List<ButtonRef>,
    val cancelInvitationButtons: List<ButtonRef>,
    val okButtons: List<AccessibilityNodeInfo>,
    val errorDialogVisible: Boolean,
    val onTargetScreen: Boolean,
    val onSentInvitationsScreen: Boolean,
    val topTexts: List<String>,
    val scrollContainer: AccessibilityNodeInfo?,
    val signature: Int
)

class ScreenScanner(private val matcher: TextMatcher, private val titleZoneRatio: Float = 0.18f) {
    private class Accumulator(val titleZoneBottom: Int) {
        val adds = ArrayList<ButtonRef>()
        val cancels = ArrayList<ButtonRef>()
        val oks = ArrayList<AccessibilityNodeInfo>()
        val topTexts = ArrayList<String>()
        var targetTitleSeen = false
        var sentTitleSeen = false
        var errorTextSeen = false
        var scrollContainer: AccessibilityNodeInfo? = null
        var scrollArea = 0L
        var signature = 17
    }

    fun scan(root: AccessibilityNodeInfo): ScreenSnapshot {
        val rootBounds = Rect().also { root.getBoundsInScreen(it) }
        val acc = Accumulator(rootBounds.top + (rootBounds.height() * titleZoneRatio).toInt())
        visit(root, 0, acc)
        fun dedupe(items: List<ButtonRef>): List<ButtonRef> {
            val result = ArrayList<ButtonRef>()
            for (candidate in items.sortedWith(compareBy({ it.top }, { it.left }))) {
                if (result.none { Rect.intersects(it.bounds, candidate.bounds) }) result += candidate
            }
            return result
        }
        return ScreenSnapshot(
            addButtons = dedupe(acc.adds),
            cancelInvitationButtons = dedupe(acc.cancels),
            okButtons = acc.oks,
            errorDialogVisible = acc.errorTextSeen && acc.oks.isNotEmpty(),
            onTargetScreen = acc.targetTitleSeen,
            onSentInvitationsScreen = acc.sentTitleSeen,
            topTexts = acc.topTexts,
            scrollContainer = acc.scrollContainer,
            signature = acc.signature
        )
    }

    private fun visit(node: AccessibilityNodeInfo, depth: Int, acc: Accumulator) {
        if (depth > MAX_DEPTH || !node.isVisibleToUser) return
        val bounds = Rect().also { node.getBoundsInScreen(it) }
        inspect(node, node.text, bounds, acc)
        inspect(node, node.contentDescription, bounds, acc)
        if (node.isScrollable) {
            val area = bounds.width().toLong() * bounds.height().toLong()
            if (area > acc.scrollArea) {
                acc.scrollArea = area
                acc.scrollContainer = node
            }
        }
        for (i in 0 until node.childCount) node.getChild(i)?.let { visit(it, depth + 1, acc) }
    }

    private fun inspect(node: AccessibilityNodeInfo, raw: CharSequence?, bounds: Rect, acc: Accumulator) {
        val text = TextMatcher.normalize(raw)
        if (text.isEmpty()) return
        acc.signature = 31 * acc.signature + text.hashCode()
        if (bounds.top < acc.titleZoneBottom) {
            if (acc.topTexts.size < MAX_TOP_TEXTS) acc.topTexts += text
            if (matcher.isTargetTitle(text)) acc.targetTitleSeen = true
            if (matcher.isSentInvitationsTitle(text)) acc.sentTitleSeen = true
        }
        when {
            matcher.isAddButton(text) -> acc.adds += ButtonRef(node, Rect(bounds), cardFingerprint(node, bounds))
            matcher.isCancelInvitationButton(text) -> acc.cancels += ButtonRef(node, Rect(bounds), cardFingerprint(node, bounds))
            matcher.isOkButton(text) -> acc.oks += node
            matcher.isErrorText(text) -> acc.errorTextSeen = true
            text.contains("annuler") && text.length <= 80 -> Log.d(TAG, "Texte non reconnu (annulation) : '$text'")
        }
    }

    private fun cardFingerprint(button: AccessibilityNodeInfo, buttonBounds: Rect): Int {
        val maxHeight = buttonBounds.height() * MAX_ROW_HEIGHT_FACTOR
        val box = Rect()
        var best = 0
        var ancestor = button.parent
        var hops = 0
        while (ancestor != null && hops < MAX_CARD_HOPS) {
            ancestor.getBoundsInScreen(box)
            if (box.height() > maxHeight) break
            val texts = LinkedHashSet<String>()
            if (collectTexts(ancestor, 0, texts) > 1) break
            texts.removeAll { matcher.isAddButton(it) || matcher.isCancelInvitationButton(it) }
            if (texts.isNotEmpty()) best = texts.hashCode()
            ancestor = ancestor.parent
            hops++
        }
        return best
    }

    private fun collectTexts(node: AccessibilityNodeInfo, depth: Int, out: MutableSet<String>): Int {
        if (depth > 5 || out.size >= 16) return 0
        var actions = 0
        var isActionNode = false
        for (raw in arrayOf(node.text, node.contentDescription)) {
            val t = TextMatcher.normalize(raw)
            if (t.isEmpty()) continue
            out.add(t)
            if (matcher.isAddButton(t) || matcher.isCancelInvitationButton(t)) isActionNode = true
        }
        if (isActionNode) actions++
        for (i in 0 until node.childCount) node.getChild(i)?.let { actions += collectTexts(it, depth + 1, out) }
        return actions
    }

    private companion object {
        const val MAX_DEPTH = 60
        const val MAX_CARD_HOPS = 5
        const val MAX_ROW_HEIGHT_FACTOR = 6
        const val MAX_TOP_TEXTS = 10
        const val TAG = "FriendAdder"
    }
}
