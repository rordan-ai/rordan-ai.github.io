package inc.`fun`.joyride.skydive

// Main thread only. Never loop dismissals or block access to the stop notification.
internal class ShadeRecovery {
    private var dragAt = -10000L
    private var visibleSince: Long? = null
    private var handled = false
    private var initiated = false
    enum class Action { NONE, DISMISS, HINT }
    fun drag(now: Long) { dragAt = now }
    fun check(now: Long, shade: Boolean): Action {
        if (!shade) {
            visibleSince = null
            handled = false
            return Action.NONE
        }
        if (visibleSince == null) {
            visibleSince = now
            initiated = now - dragAt in 0L..1800L
            dragAt = -10000L
        }
        if (handled || now - visibleSince!! < 600L) return Action.NONE
        handled = true
        return if (initiated) Action.DISMISS else Action.HINT
    }
}
