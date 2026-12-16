package de.itoast.pairingtimer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Contract C3 (007 tray-status-area): the derivation order
 * ENDED &rarr; PAUSE &rarr; PAIRING &rarr; STOPPED, the null fallback, and
 * purity of {@link TimerStateResolver#resolve(AngleTimer, TimerConfiguration)}.
 *
 * <p>Timers are Mockito subclass mocks (they satisfy the {@code instanceof}
 * checks without spawning real {@code java.util.Timer} threads);
 * {@link TimerConfiguration} instances are real, so the unlimited-config
 * throw guard in {@code hasPairingSessionLimitReached()} is exercised for
 * real.</p>
 */
public class TimerStateResolverTest {

    /** Unlimited sessions — {@code hasPairingSessionLimitReached()} throws on this. */
    private final TimerConfiguration unlimited = new TimerConfiguration();

    /** Limited to a single session, limit not yet reached. */
    private final TimerConfiguration limitedNotReached =
            new TimerConfiguration(new String[]{"600", "300", "4", "1"});

    /** Limited to a single session, limit reached (count incremented once). */
    private final TimerConfiguration limitedReached = new TimerConfiguration(
            new String[]{"600", "300", "4", "1"});

    {
        limitedReached.incrementPairingSessionCount();
    }

    private AngleTimer cancelledTimer() {
        AngleTimer timer = mock(AngleTimer.class);
        given(timer.isCancelled()).willReturn(true);
        return timer;
    }

    private AngleTimer runningTimer() {
        AngleTimer timer = mock(AngleTimer.class);
        given(timer.isCancelled()).willReturn(false);
        return timer;
    }

    // --- Contract C3, row 1: ENDED -----------------------------------------

    @Test
    public void cancelledTimerWithSessionLimitReachedResolvesToEnded() {
        assertEquals(TimerState.ENDED,
                TimerStateResolver.resolve(cancelledTimer(), limitedReached));
    }

    @Test
    public void endedDoesNotRequirePairingTimerType() {
        // ENDED is decided by the cancelled+limit facts alone, not by the
        // timer's class — a plain AngleTimer mock must still resolve ENDED.
        assertEquals(TimerState.ENDED,
                TimerStateResolver.resolve(cancelledTimer(), limitedReached));
    }

    @Test
    public void endedTakesPrecedenceOverRunningPairingAndPauseTypes() {
        // First-match-wins: even though the timer is a PairingTimer /
        // PauseTimer instance, the cancelled+limit facts win.
        PairingTimer cancelledPairing = mock(PairingTimer.class);
        given(cancelledPairing.isCancelled()).willReturn(true);
        assertEquals(TimerState.ENDED,
                TimerStateResolver.resolve(cancelledPairing, limitedReached));

        PauseTimer cancelledPause = mock(PauseTimer.class);
        given(cancelledPause.isCancelled()).willReturn(true);
        assertEquals(TimerState.ENDED,
                TimerStateResolver.resolve(cancelledPause, limitedReached));
    }

    // --- Contract C3, row 2: PAUSE -----------------------------------------

    @Test
    public void runningPauseTimerResolvesToPause() {
        PauseTimer timer = mock(PauseTimer.class);
        given(timer.isCancelled()).willReturn(false);
        assertEquals(TimerState.PAUSE, TimerStateResolver.resolve(timer, unlimited));
    }

    @Test
    public void cancelledPauseTimerResolvesToStopped() {
        PauseTimer timer = mock(PauseTimer.class);
        given(timer.isCancelled()).willReturn(true);
        assertEquals(TimerState.STOPPED, TimerStateResolver.resolve(timer, unlimited));
    }

    // --- Contract C3, row 3: PAIRING ----------------------------------------

    @Test
    public void runningPairingTimerResolvesToPairing() {
        PairingTimer timer = mock(PairingTimer.class);
        given(timer.isCancelled()).willReturn(false);
        assertEquals(TimerState.PAIRING, TimerStateResolver.resolve(timer, unlimited));
    }

    // --- Contract C3, row 4: STOPPED (fallback) -----------------------------

    @Test
    public void cancelledTimerWithoutSessionLimitResolvesToStopped() {
        // Unlimited sessions: the resolver must short-circuit before
        // hasPairingSessionLimitReached(), which throws on this config.
        assertEquals(TimerState.STOPPED,
                TimerStateResolver.resolve(cancelledTimer(), unlimited));
    }

    @Test
    public void cancelledTimerWithLimitedButUnreachedSessionsResolvesToStopped() {
        assertEquals(TimerState.STOPPED,
                TimerStateResolver.resolve(cancelledTimer(), limitedNotReached));
    }

    @Test
    public void plainRunningTimerResolvesToStopped() {
        // No instanceof match and not cancelled: the fallback row.
        assertEquals(TimerState.STOPPED,
                TimerStateResolver.resolve(runningTimer(), unlimited));
    }

    // --- Contract C3: null fallback -----------------------------------------

    @Test
    public void nullTimerResolvesToStopped() {
        assertEquals(TimerState.STOPPED, TimerStateResolver.resolve(null, unlimited));
    }

    @Test
    public void nullConfigurationResolvesToStopped() {
        assertEquals(TimerState.STOPPED, TimerStateResolver.resolve(cancelledTimer(), null));
    }

    @Test
    public void nullTimerAndNullConfigurationResolvesToStopped() {
        assertEquals(TimerState.STOPPED, TimerStateResolver.resolve(null, null));
    }

    // --- Research R3: purity -------------------------------------------------

    @Test
    public void resolveIsRepeatableAndNeverMutatesTheTimer() {
        AngleTimer timer = mock(AngleTimer.class);
        given(timer.isCancelled()).willReturn(false);
        TimerConfiguration configuration = mock(TimerConfiguration.class);
        given(configuration.hasLimitedPairingSessions()).willReturn(true);
        given(configuration.hasPairingSessionLimitReached()).willReturn(false);

        TimerState first = TimerStateResolver.resolve(timer, configuration);
        TimerState second = TimerStateResolver.resolve(timer, configuration);

        assertEquals(first, second);
        // The projection only reads: it never cancels, starts, resumes, or
        // advances the session count.
        verify(timer, never()).cancel();
        verify(timer, never()).start();
        verify(timer, never()).resume();
        verify(configuration, never()).incrementPairingSessionCount();
        verify(configuration, never()).setMaxPairingSessions(any());
    }
}