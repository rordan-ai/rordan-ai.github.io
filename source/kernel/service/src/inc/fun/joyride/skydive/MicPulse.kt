package inc.`fun`.joyride.skydive

// One monotonic timestamp per peer. Silent audio still counts as flowing.
internal class MicPulse {
    @Volatile private var last = 0L
    private var paused = false
    fun setPaused(value: Boolean, now: Long) {
        if (!value) tick(now)
        paused = value
    }
    fun tick(now: Long) { last = now }
    fun stalled(now: Long) = !paused && now - last >= 12_000L
}
