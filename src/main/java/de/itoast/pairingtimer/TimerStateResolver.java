package de.itoast.pairingtimer;

/**
 * Derives the {@link TimerState} for the OS status-area indicator from the
 * panel's live runtime objects (007 contract C3, research R3).
 *
 * <p>The resolver is a pure projection: it reads the current {@link AngleTimer}
 * and {@link TimerConfiguration} and maps them to a state. It never caches the
 * timer instance, never mutates anything, and never relies on state stored on
 * the timer object — only on its type and its {@code isCancelled()} flag.</p>
 *
 * <p>The rules are evaluated top-down, first match wins:</p>
 * <ol>
 *   <li>cancelled + limited pairing sessions + session limit reached →
 *       {@link TimerState#ENDED}. This must be checked first: a cancelled
 *       timer alone is ambiguous between "user stopped" and "sequence
 *       finished". Only {@code PairingTimer.startOver()} cancels due to the
 *       session limit, and it does so after
 *       {@code incrementPairingSessionCount()}, so the limit being reached is
 *       exactly the ENDED signal.</li>
 *   <li>live {@code PauseTimer} → {@link TimerState#PAUSE}</li>
 *   <li>live {@code PairingTimer} → {@link TimerState#PAIRING}</li>
 *   <li>everything else — including a user-stopped (cancelled without limit)
 *       timer and null inputs — → {@link TimerState#STOPPED}</li>
 * </ol>
 *
 * <p>Note on ordering safety: {@code hasPairingSessionLimitReached()} throws
 * when sessions are unlimited, so {@code hasLimitedPairingSessions()} must
 * short-circuit ahead of it (as in the first rule above).</p>
 */
final class TimerStateResolver {

    private TimerStateResolver() {
        // Pure projection helper — never instantiated.
    }

    /**
     * Resolves the indicator state for the given runtime objects.
     *
     * @param timer         the panel's current timer; may be {@code null}
     * @param configuration the panel's configuration; may be {@code null}
     * @return the derived state; never {@code null} — null inputs fall back
     *         to {@link TimerState#STOPPED} (contract C3)
     */
    static TimerState resolve(AngleTimer timer, TimerConfiguration configuration) {
        if (timer == null || configuration == null) {
            return TimerState.STOPPED;
        }
        if (timer.isCancelled()
                && configuration.hasLimitedPairingSessions()
                && configuration.hasPairingSessionLimitReached()) {
            return TimerState.ENDED;
        }
        if (timer instanceof PauseTimer && !timer.isCancelled()) {
            return TimerState.PAUSE;
        }
        if (timer instanceof PairingTimer && !timer.isCancelled()) {
            return TimerState.PAIRING;
        }
        return TimerState.STOPPED;
    }
}