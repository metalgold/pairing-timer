package de.itoast.pairingtimer;

/**
 * The four indicator states of the OS status-area integration
 * (007 data-model Entity 2, contract C3): a pure, derived-only projection
 * of the live timer model — never persisted, never drives the timer, and
 * never written to disk (research R3).
 *
 * <p>The state is produced by {@link TimerStateResolver#resolve(AngleTimer,
 * TimerConfiguration)} from the panel's current {@link AngleTimer} and
 * {@link TimerConfiguration}; the derivation order (first match wins) is
 * ENDED → PAUSE → PAIRING → STOPPED.</p>
 */
enum TimerState {

    /** Stopped, not yet started, or the fallback state (contract C3, row 4). */
    STOPPED,

    /** A pairing session is running (contract C3, row 3). */
    PAIRING,

    /** A pause session is running (contract C3, row 2). */
    PAUSE,

    /** The full configured sequence ended — the session limit was reached (contract C3, row 1). */
    ENDED
}