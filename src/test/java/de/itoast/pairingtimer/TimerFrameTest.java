package de.itoast.pairingtimer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import javax.swing.WindowConstants;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.awt.event.WindowEvent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * T011 — contract C6 lifecycle coverage for {@link TimerFrame}:
 * the close-operation policy ({@code EXIT_ON_CLOSE} without a running
 * indicator, {@code HIDE_ON_CLOSE} with one), {@link TimerFrame#restore()},
 * and the untouched configuration-change path
 * ({@code notifyAboutConfigurationChange()} -> {@code restart()}).
 *
 * <p>The close-operation decision is a pure static seam and tested on any
 * JVM; the frame-lifecycle tests construct a real window and are therefore
 * skipped on a headless JVM (Constitution Principle IV — the suite stays
 * green without a display).</p>
 */
class TimerFrameTest {

    // ------------------------------------------------------------------
    // Close-operation policy (contract C6) — headless, always runs
    // ------------------------------------------------------------------

    @Test
    void nullIndicatorKeepsExitOnClose() {
        assertEquals(WindowConstants.EXIT_ON_CLOSE, TimerFrame.closeOperationFor(null));
    }

    @Test
    void indicatorThatNeverStartedKeepsExitOnClose() {
        TrayStatusIndicator indicator = mock(TrayStatusIndicator.class);
        when(indicator.isRunning()).thenReturn(false);
        assertEquals(WindowConstants.EXIT_ON_CLOSE, TimerFrame.closeOperationFor(indicator));
    }

    @Test
    void runningIndicatorHidesOnClose() {
        TrayStatusIndicator indicator = mock(TrayStatusIndicator.class);
        when(indicator.isRunning()).thenReturn(true);
        assertEquals(WindowConstants.HIDE_ON_CLOSE, TimerFrame.closeOperationFor(indicator));
    }

    // ------------------------------------------------------------------
    // Frame lifecycle — needs a display, skipped headlessly
    // ------------------------------------------------------------------

    private TimerFrame frame;

    @AfterEach
    void tearDown() {
        if (frame != null) {
            frame.window().dispose();
            frame = null;
        }
    }

    @Test
    void frameWithoutIndicatorClosesOnExit() {
        assumeFalse(GraphicsEnvironment.isHeadless());
        TimerConfiguration configuration = new TimerConfiguration();
        frame = new TimerFrame(new TimerPanel(configuration), configuration, null);
        assertEquals(WindowConstants.EXIT_ON_CLOSE, frame.window().getDefaultCloseOperation());
    }

    @Test
    void frameWithRunningIndicatorHidesInsteadOfExiting() {
        assumeFalse(GraphicsEnvironment.isHeadless());
        TrayStatusIndicator indicator = mock(TrayStatusIndicator.class);
        when(indicator.isRunning()).thenReturn(true);
        TimerConfiguration configuration = new TimerConfiguration();
        frame = new TimerFrame(new TimerPanel(configuration), configuration, indicator);
        assertEquals(WindowConstants.HIDE_ON_CLOSE, frame.window().getDefaultCloseOperation());
    }

    @Test
    void windowClosingWithRunningIndicatorHidesFrameAndKeepsTheJvmAlive() {
        // T020 (Story 3, FR-006): the real window-close event on a frame
        // backed by a running indicator must hide the frame — the app lives
        // on in the tray. That the test JVM survives this dispatch is the
        // proof of the "no exit" half (an EXIT_ON_CLOSE frame would have
        // killed it; the policy tests above pin that case separately).
        assumeFalse(GraphicsEnvironment.isHeadless());
        TrayStatusIndicator indicator = mock(TrayStatusIndicator.class);
        when(indicator.isRunning()).thenReturn(true);
        TimerConfiguration configuration = new TimerConfiguration();
        frame = new TimerFrame(new TimerPanel(configuration), configuration, indicator);

        frame.window().dispatchEvent(new WindowEvent(frame.window(), WindowEvent.WINDOW_CLOSING));

        assertFalse(frame.window().isVisible(),
                "WINDOW_CLOSING must hide the frame (HIDE_ON_CLOSE), not exit the app");
    }

    @Test
    void restoreMakesHiddenFrameVisibleAndNormal() {
        assumeFalse(GraphicsEnvironment.isHeadless());
        TimerConfiguration configuration = new TimerConfiguration();
        frame = new TimerFrame(new TimerPanel(configuration), configuration, null);
        frame.window().setVisible(false);
        frame.restore();
        assertTrue(frame.window().isVisible());
        assertEquals(Frame.NORMAL, frame.window().getState());
    }

    @Test
    void configurationChangeStillRestartsThePanel() {
        assumeFalse(GraphicsEnvironment.isHeadless());
        TimerConfiguration configuration = new TimerConfiguration();
        TimerPanel panel = new TimerPanel(configuration);
        AngleTimer before = panel.getTimer();
        frame = new TimerFrame(panel, configuration, null);
        frame.notifyAboutConfigurationChange();
        // restart() on a cancelled timer swaps in a fresh, not-started PairingTimer.
        assertNotSame(before, panel.getTimer());
        assertInstanceOf(PairingTimer.class, panel.getTimer());
    }
}
