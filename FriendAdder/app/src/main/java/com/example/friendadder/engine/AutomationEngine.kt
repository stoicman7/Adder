package com.example.friendadder.engine

import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.friendadder.core.BotConfig
import com.example.friendadder.core.BotMode
import com.example.friendadder.core.BotState
import com.example.friendadder.core.BotStatus
import com.example.friendadder.core.Pause
import com.example.friendadder.core.StopReason
import com.example.friendadder.core.TextMatcher

/**
 * Accessibility automation limited to the screen explicitly selected by the user.
 * Cancellation mode only clicks the exact "Annuler l’invitation" label on the
 * "Invitations envoyées" screen. It never navigates to another Facebook screen.
 */
class AutomationEngine(
    private val gateway: ScreenGateway,
    private val config: BotConfig = BotConfig(),
    private val handler: Handler = Handler(Looper.getMainLooper())
) {
    private val scanner = ScreenScanner(TextMatcher(config.labels), config.titleZoneRatio)
    private val tick = Runnable { onTick() }
    private val handledCards = HashSet<Int>()
    private val clickedPositions = HashSet<String>()

    private var lastClicked: ButtonRef? = null
    private var pendingAction = false
    private var consecutiveFailures = 0
    private var staleScrolls = 0
    private var lastScrollSignature: Int? = null

    var mode: BotMode = BotMode.ADD_FRIENDS
        private set

    fun setMode(newMode: BotMode) {
        if (!isRunning) mode = newMode
    }

    var status = BotStatus()
        private set
    var onStatusChanged: ((BotStatus) -> Unit)? = null
    val isRunning: Boolean get() = status.state == BotState.RUNNING

    fun start() {
        if (isRunning) return
        handledCards.clear()
        clickedPositions.clear()
        lastClicked = null
        pendingAction = false
        consecutiveFailures = 0
        staleScrolls = 0
        lastScrollSignature = null
        publish(BotStatus(state = BotState.RUNNING))
        scheduleIn(config.startDelayMs)
    }

    fun stop(reason: StopReason = StopReason.USER) {
        if (!isRunning) return
        handler.removeCallbacks(tick)
        publish(status.copy(state = BotState.STOPPED, stopReason = reason, pause = Pause.NONE))
    }

    private fun onTick() {
        if (!isRunning) return
        val root = gateway.activeRoot()
        val pkg = root?.packageName?.toString()
        if (root == null || pkg == null || pkg !in config.facebookPackages) {
            setPause(Pause.WAITING_FACEBOOK)
            scheduleIn(config.idleDelayMs)
            return
        }
        val screen = scanner.scan(root)

        if (mode == BotMode.ADD_FRIENDS && screen.errorDialogVisible) {
            setPause(Pause.NONE)
            handleErrorDialog(screen)
            return
        }

        val onExpectedScreen = when (mode) {
            BotMode.ADD_FRIENDS -> screen.onTargetScreen
            BotMode.CANCEL_SENT_INVITATIONS -> screen.onSentInvitationsScreen
        }
        if (config.requireTargetScreen && !onExpectedScreen) {
            setPause(Pause.WRONG_SCREEN)
            scheduleIn(config.idleDelayMs)
            return
        }
        setPause(Pause.NONE)

        when (mode) {
            BotMode.ADD_FRIENDS -> {
                resolvePendingAdd()
                if (screen.addButtons.isNotEmpty()) handleAddButtons(screen) else scroll(screen)
            }
            BotMode.CANCEL_SENT_INVITATIONS -> {
                resolvePendingCancellation(screen)
                if (screen.cancelInvitationButtons.isNotEmpty()) handleCancelButtons(screen)
                else scroll(screen)
            }
        }
    }

    private fun handleErrorDialog(screen: ScreenSnapshot) {
        lastClicked = null
        if (pendingAction) registerFailure()
        pendingAction = false
        val ok = screen.okButtons.firstOrNull()
        val closed = ok != null && (gateway.click(ok) || gateway.tap(ok))
        if (!closed) gateway.pressBack()
        publish(status.copy(dialogs = status.dialogs + 1))
        scheduleIn(config.afterDialogDelayMs)
    }

    private fun handleAddButtons(screen: ScreenSnapshot) {
        if (status.adds >= config.maxAddsPerSession) {
            stop(StopReason.ADD_LIMIT_REACHED)
            return
        }
        verifyLastAddClick(screen)
        val target = screen.addButtons.firstOrNull { !isHandled(it) }
        if (target == null) {
            scroll(screen)
            return
        }
        markHandled(target)
        val clicked = gateway.click(target.node) || gateway.tap(target.node)
        Log.d(TAG, "Click Ajouter (card=${target.cardId}) -> $clicked")
        if (clicked) {
            lastClicked = target
            pendingAction = true
            publish(status.copy(adds = status.adds + 1))
            scheduleIn(config.afterAddDelayMs)
        } else {
            registerFailure()
            scheduleIn(config.afterDialogDelayMs)
        }
    }

    private fun verifyLastAddClick(screen: ScreenSnapshot) {
        val last = lastClicked ?: return
        lastClicked = null
        val stillThere = screen.addButtons.firstOrNull { sameButton(it, last) } ?: return
        val retried = gateway.tap(stillThere.node)
        Log.d(TAG, "Ajouter still visible; gesture retry -> $retried")
        registerFailure()
    }

    private fun resolvePendingAdd() {
        if (pendingAction) {
            pendingAction = false
            consecutiveFailures = 0
        }
    }

    private fun handleCancelButtons(screen: ScreenSnapshot) {
        if (status.adds >= config.maxAddsPerSession) {
            stop(StopReason.ADD_LIMIT_REACHED)
            return
        }
        val target = screen.cancelInvitationButtons.firstOrNull { !isHandled(it) }
        if (target == null) {
            scroll(screen)
            return
        }
        markHandled(target)
        val clicked = gateway.click(target.node) || gateway.tap(target.node)
        Log.d(TAG, "Click exact Annuler l’invitation (card=${target.cardId}) -> $clicked")
        if (clicked) {
            lastClicked = target
            pendingAction = true
            publish(status.copy(adds = status.adds + 1))
            scheduleIn(config.afterAddDelayMs)
        } else {
            registerFailure()
            scheduleIn(config.afterDialogDelayMs)
        }
    }

    /** Confirm the previous cancellation by checking whether that exact row/button disappeared. */
    private fun resolvePendingCancellation(screen: ScreenSnapshot) {
        if (!pendingAction) return
        pendingAction = false
        val previous = lastClicked
        lastClicked = null
        val stillVisible = previous != null &&
            screen.cancelInvitationButtons.any { sameButton(it, previous) }
        if (stillVisible) {
            registerFailure()
            Log.w(TAG, "Cancellation button still visible; no repeat tap will be issued.")
        } else {
            consecutiveFailures = 0
        }
    }

    private fun registerFailure() {
        consecutiveFailures++
        publish(status.copy(failedClicks = status.failedClicks + 1))
        if (consecutiveFailures >= config.maxConsecutiveFailures) stop(StopReason.TOO_MANY_FAILURES)
    }

    private fun scroll(screen: ScreenSnapshot) {
        staleScrolls = if (screen.signature == lastScrollSignature) staleScrolls + 1 else 0
        lastScrollSignature = screen.signature
        if (staleScrolls >= config.maxStaleScrolls) {
            stop(StopReason.END_OF_LIST)
            return
        }
        val container = screen.scrollContainer
        val viaAction = { container != null && gateway.scrollForward(container) }
        val scrolled = if (staleScrolls == 0) viaAction() || gateway.swipeUp()
            else gateway.swipeUp() || viaAction()
        Log.d(TAG, "Scroll -> $scrolled (stale=$staleScrolls)")
        clickedPositions.clear()
        lastClicked = null
        publish(status.copy(scrolls = status.scrolls + 1))
        scheduleIn(config.afterScrollDelayMs)
    }

    private fun isHandled(button: ButtonRef): Boolean =
        if (button.cardId != 0) button.cardId in handledCards else button.positionKey in clickedPositions

    private fun markHandled(button: ButtonRef) {
        if (button.cardId != 0) handledCards += button.cardId else clickedPositions += button.positionKey
    }

    private fun sameButton(a: ButtonRef, b: ButtonRef): Boolean =
        if (a.cardId != 0 && b.cardId != 0) a.cardId == b.cardId else a.positionKey == b.positionKey

    private fun setPause(pause: Pause) {
        if (status.pause != pause) publish(status.copy(pause = pause))
    }

    private fun scheduleIn(range: LongRange) = scheduleIn(range.random())
    private fun scheduleIn(delayMs: Long) {
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, delayMs)
    }

    private fun publish(newStatus: BotStatus) {
        status = newStatus
        onStatusChanged?.invoke(newStatus)
    }

    private companion object { const val TAG = "FriendAdder" }
}
