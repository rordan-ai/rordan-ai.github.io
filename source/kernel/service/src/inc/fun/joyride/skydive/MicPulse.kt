package inc.`fun`.joyride.skydive

// One monotonic timestamp per peer. Silent audio still counts as flowing.
internal class MicPulse {
    @Volatile private var last = 0L
    fun tick(now: Long) { last = now }
    fun stalled(now: Long) = now - last >= 12_000L
}
