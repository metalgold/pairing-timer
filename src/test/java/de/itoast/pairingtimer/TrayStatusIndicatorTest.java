package de.itoast.pairingtimer;

import de.itoast.pairingtimer.theme.ClassicTheme;
import de.itoast.pairingtimer.theme.SwissTheme;
import de.itoast.pairingtimer.theme.Theme;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.awt.Image;
import java.awt.TrayIcon;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Contract C1/C5 tests for the tray status indicator (007 T008), driven
 * entirely through the injected seams: a faked availability supplier, a
 * mocked {@link TimerPanel}, and — for the refresh path — a mocked
 * {@link TrayIcon} installed via the test seam. No test constructs a real
 * AWT menu or tray component, so the whole suite runs headless
 * (Constitution Principle IV).
 *
 * <p>The real tray registration itself ({@code SystemTray.add}/{@code remove})
 * is inherently manual-verification only (T013/T021); headlessly, "stop()
 * removes the icon" is verified as: state cleared, refresh disabled, and the
 * call safe to repeat (C5 I1).</p>
 */
public class TrayStatusIndicatorTest {

    private static final int SIZE = 20;

    private final Theme theme = new ClassicTheme();

    private TimerPanel panel;
    private TrayStatusIndicator indicator;

    @BeforeEach
    public void setUp() {
        panel = mock(TimerPanel.class);
        given(panel.getTimerConfiguration()).willReturn(new TimerConfiguration());
        // The indicator reads the theme fresh from the panel on every
        // refresh (008 C5) — the stub mirrors the field so the pixel
        // assertions below stay meaningful.
        given(panel.getTheme()).willReturn(theme);
        // Default availability is false: a test that never overrides it can
        // never reach the real SystemTray, even on a tray-capable host.
        indicator = new TrayStatusIndicator(panel, () -> false, SIZE);
    }

    // ------------------------------------------------------------------
    // C1 creation: availability seam and silent degradation (FR-007, I2)
    // ------------------------------------------------------------------

    @Test
    public void unavailableStartIsSilentNoOp() {
        AtomicInteger availabilityCalls = new AtomicInteger();
        TrayStatusIndicator unavailable = new TrayStatusIndicator(
                panel, () -> {
                    availabilityCalls.incrementAndGet();
                    return false;
                }, SIZE);

        assertDoesNotThrow(unavailable::start);
        assertFalse(unavailable.isRunning(), "no icon may exist when unavailable");
        assertEquals(1, availabilityCalls.get(), "availability must be consulted exactly once");

        // No partial state: refresh and stop on a never-started indicator are no-ops.
        assertDoesNotThrow(unavailable::onStateChanged);
        assertDoesNotThrow(unavailable::stop);
        assertFalse(unavailable.isRunning());
    }

    @Test
    public void startDegradesSilentlyWhenIconCreationFails() {
        // Any unexpected failure while building the icon (here: the state
        // resolution throws) must degrade exactly like "unavailable": no icon,
        // no exception, no partial state (C1/FR-007). Deterministic on every
        // host — the failure happens before any AWT component or the real
        // SystemTray is touched.
        TimerPanel brokenPanel = mock(TimerPanel.class);
        given(brokenPanel.getTimer()).willThrow(new IllegalStateException("boom"));
        TrayStatusIndicator fragile = new TrayStatusIndicator(
                brokenPanel, () -> true, SIZE);

        assertDoesNotThrow(fragile::start);
        assertFalse(fragile.isRunning());
    }

    @Test
    public void constructorRejectsNonPositiveSizeAndNullSeams() {
        assertThrows(IllegalArgumentException.class,
                () -> new TrayStatusIndicator(panel, () -> false, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new TrayStatusIndicator(panel, () -> false, -1));
        assertThrows(NullPointerException.class,
                () -> new TrayStatusIndicator(null, () -> false, SIZE));
        assertThrows(NullPointerException.class,
                () -> new TrayStatusIndicator(panel, null, SIZE));
    }

    // ------------------------------------------------------------------
    // C1 refresh: state change re-renders for the new state (I4, FR-002/003)
    // ------------------------------------------------------------------

    @Test
    public void stateChangeRerendersIconAndTooltip() {
        // Concrete-class mock: the resolver distinguishes PAIRING via
        // `instanceof PairingTimer`, so an AngleTimer-interface mock would
        // (correctly) resolve to STOPPED.
        AngleTimer pairing = mock(PairingTimer.class);
        given(pairing.isCancelled()).willReturn(false);
        given(pairing.getSecondsLeft()).willReturn(360);
        given(panel.getTimer()).willReturn(pairing);

        TrayIcon icon = mock(TrayIcon.class);
        indicator.installIcon(icon);

        indicator.onStateChanged();
        verify(icon).setToolTip("6m");

        // resume() replaces the timer instance — the next refresh must
        // re-resolve from the panel's *current* timer, never a cached one (I4).
        AngleTimer pause = mock(PauseTimer.class);
        given(pause.isCancelled()).willReturn(false);
        given(pause.getSecondsLeft()).willReturn(300);
        given(panel.getTimer()).willReturn(pause);

        indicator.onStateChanged();
        verify(icon).setToolTip("5m");

        // One captor, one verification: Mockito accumulates captured values
        // across verify calls, so reusing a captor would shift the indices.
        ArgumentCaptor<Image> images = ArgumentCaptor.forClass(Image.class);
        verify(icon, times(2)).setImage(images.capture());
        assertRenderedAs(images.getAllValues().get(0), TimerState.PAIRING);
        assertRenderedAs(images.getAllValues().get(1), TimerState.PAUSE);
    }

    @Test
    public void tooltipAtZeroSecondsIsEmptyNeverNull() {
        // TimeUtil formats 0 seconds to the empty string; the contract renders
        // that as an empty tooltip — never "null", never a crash (C1).
        AngleTimer ended = mock(AngleTimer.class);
        given(ended.isCancelled()).willReturn(true);
        given(ended.getSecondsLeft()).willReturn(0);
        given(panel.getTimer()).willReturn(ended);

        TrayIcon icon = mock(TrayIcon.class);
        indicator.installIcon(icon);

        indicator.onStateChanged();

        verify(icon).setToolTip("");
    }

    // ------------------------------------------------------------------
    // C5 (008 T010): the theme is read fresh per refresh — mid-run switches
    // are adopted immediately, the running timer is never touched (FR-003)
    // ------------------------------------------------------------------

    @Test
    public void midSessionThemeSwitchIsAdoptedOnTheNextRefresh() {
        // C5 I1: a running pairing session under Classic; a mid-run switch to
        // Swiss must show up in the very next refresh — the indicator reads
        // panel.getTheme() fresh, so nothing can go stale.
        AngleTimer pairing = mock(PairingTimer.class);
        given(pairing.isCancelled()).willReturn(false);
        given(pairing.getSecondsLeft()).willReturn(360);
        given(panel.getTimer()).willReturn(pairing);

        TrayIcon icon = mock(TrayIcon.class);
        indicator.installIcon(icon);

        indicator.onStateChanged();

        Theme swiss = new SwissTheme();
        given(panel.getTheme()).willReturn(swiss);
        indicator.onStateChanged();

        ArgumentCaptor<Image> images = ArgumentCaptor.forClass(Image.class);
        verify(icon, times(2)).setImage(images.capture());
        assertRenderedAs(images.getAllValues().get(0), theme, TimerState.PAIRING);
        assertRenderedAs(images.getAllValues().get(1), swiss, TimerState.PAIRING);

        // The switch must visibly change the icon: Classic wedge vs Swiss
        // arc+hand at the same angle and state.
        BufferedImage classicImage = (BufferedImage) images.getAllValues().get(0);
        BufferedImage swissImage = (BufferedImage) images.getAllValues().get(1);
        assertFalse(Arrays.equals(
                        classicImage.getRGB(0, 0, SIZE, SIZE, null, 0, SIZE),
                        swissImage.getRGB(0, 0, SIZE, SIZE, null, 0, SIZE)),
                "the swapped theme must produce a different icon");
    }

    @Test
    public void themeSwitchLeavesTheRunningTimerUntouched() {
        // C5 I2 / SC-004: the theme switch is visual-only — the indicator's
        // refresh path re-resolves from the *same* timer instance (same
        // remaining time → same tooltip) and never calls a timer mutator.
        AngleTimer pairing = mock(PairingTimer.class);
        given(pairing.isCancelled()).willReturn(false);
        given(pairing.getSecondsLeft()).willReturn(360);
        given(panel.getTimer()).willReturn(pairing);

        TrayIcon icon = mock(TrayIcon.class);
        indicator.installIcon(icon);

        indicator.onStateChanged();
        given(panel.getTheme()).willReturn(new SwissTheme());
        indicator.onStateChanged();

        verify(icon, times(2)).setToolTip("6m");
        // Both refreshes read the *same* timer mock — the swap never caused
        // a re-resolution against a different or replaced timer object.
        verify(pairing, times(2)).getSecondsLeft();
        verify(panel, never()).setTimer(any());
        verify(panel, never()).toggle();
        verify(panel, never()).restart();
    }

    @Test
    public void nullThemeStillFallsBackOnTheFreshReadPath() {
        // C5 I3: the renderer's null-theme fallback (C4: default accent)
        // still applies when the fresh read yields null — the fresh-read
        // path did not lose the 007 guarantee.
        AngleTimer pairing = mock(PairingTimer.class);
        given(pairing.isCancelled()).willReturn(false);
        given(pairing.getSecondsLeft()).willReturn(360);
        given(panel.getTimer()).willReturn(pairing);
        given(panel.getTheme()).willReturn(null);

        TrayIcon icon = mock(TrayIcon.class);
        indicator.installIcon(icon);

        indicator.onStateChanged();

        ArgumentCaptor<Image> images = ArgumentCaptor.forClass(Image.class);
        verify(icon).setImage(images.capture());
        // Identical to the renderer's own null-theme output...
        assertRenderedAs(images.getValue(), null, TimerState.PAIRING);
        // ...and distinct from a real Swiss render, proving the fallback
        // (Classic default accent) was applied rather than any other path.
        BufferedImage fallback = (BufferedImage) images.getValue();
        BufferedImage swiss = TrayIconRenderer.render(new SwissTheme(), TimerState.PAIRING, 0.0, SIZE);
        assertFalse(Arrays.equals(
                        fallback.getRGB(0, 0, SIZE, SIZE, null, 0, SIZE),
                        swiss.getRGB(0, 0, SIZE, SIZE, null, 0, SIZE)),
                "the null-theme fallback must render the Classic default, not Swiss");
    }

    // ------------------------------------------------------------------
    // C7 (008 T013): active degradation — a throwing setImage keeps the
    // previous icon; C8 I3: clean stop after ENDED and stop()
    // ------------------------------------------------------------------

    @Test
    public void throwingSetImageKeepsThePreviousIconAndTheIndicatorFunctional() {
        // C7 I1/I2: a status-area host that rejects frequent setImage calls
        // throws a RuntimeException. The guard in onStateChanged() must
        // neither propagate it nor break the indicator: the previous image
        // stays installed and the tooltip keeps syncing.
        AngleTimer pairing = mock(PairingTimer.class);
        given(pairing.isCancelled()).willReturn(false);
        given(pairing.getSecondsLeft()).willReturn(360);
        given(panel.getTimer()).willReturn(pairing);

        // The host accepts the first image, then rejects every update.
        AtomicReference<Image> installed = new AtomicReference<>();
        TrayIcon icon = mock(TrayIcon.class);
        doAnswer(invocation -> {
            if (installed.get() == null) {
                installed.set(invocation.getArgument(0));
                return null;
            }
            throw new IllegalStateException("host rejects frequent setImage calls");
        }).when(icon).setImage(any());
        indicator.installIcon(icon);

        indicator.onStateChanged();
        Image first = installed.get();
        assertNotNull(first, "the initial image must install");

        // Every later refresh hits the throwing host — none may propagate
        // or replace the installed image.
        for (int i = 0; i < 5; i++) {
            assertDoesNotThrow(indicator::onStateChanged);
        }
        assertSame(first, installed.get(), "the previous icon must stay installed (C7 I1)");
        assertTrue(indicator.isRunning(), "the indicator must stay functional (C7 I1)");

        // Degradation is invisible, but the rest of the refresh keeps
        // working: the tooltip stays in sync through every rejection.
        verify(icon, times(6)).setToolTip("6m");
    }

    @Test
    public void afterEndedTransitionIconUpdatesComeToAnEnd() {
        // C8 I3 / FR-009 / SC-008: the ENDED transition is the last
        // legitimate update — the timer stops ticking by itself and nothing
        // is scheduled (C6 I1), so no further icon work can happen on its
        // own. A hidden scheduler or animation loop would betray itself
        // with extra setImage calls in the observation window.
        TimerConfiguration configuration =
                new TimerConfiguration(new String[]{"600", "300", "4", "1"});
        configuration.incrementPairingSessionCount();
        given(panel.getTimerConfiguration()).willReturn(configuration);

        AngleTimer finished = mock(AngleTimer.class);
        given(finished.isCancelled()).willReturn(true);
        given(finished.getSecondsLeft()).willReturn(0);
        given(panel.getTimer()).willReturn(finished);

        TrayIcon icon = mock(TrayIcon.class);
        indicator.installIcon(icon);

        indicator.onStateChanged();
        ArgumentCaptor<Image> images = ArgumentCaptor.forClass(Image.class);
        verify(icon, times(1)).setImage(images.capture());
        assertRenderedAs(images.getValue(), TimerState.ENDED);

        try {
            Thread.sleep(150);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        verify(icon, times(1)).setImage(any());
        verify(icon, times(1)).setToolTip(any());
    }

    @Test
    public void afterStopEndedSessionProducesNoFurtherUpdates() {
        // The combination: a session that ended, then the user exits — after
        // stop() the running flag is false, so even a late onStateChanged()
        // call (restart, stray repaint) can never touch the icon again
        // (C8 I3, FR-009).
        TimerConfiguration configuration =
                new TimerConfiguration(new String[]{"600", "300", "4", "1"});
        configuration.incrementPairingSessionCount();
        given(panel.getTimerConfiguration()).willReturn(configuration);

        AngleTimer finished = mock(AngleTimer.class);
        given(finished.isCancelled()).willReturn(true);
        given(finished.getSecondsLeft()).willReturn(0);
        given(panel.getTimer()).willReturn(finished);

        TrayIcon icon = mock(TrayIcon.class);
        indicator.installIcon(icon);

        indicator.onStateChanged();
        indicator.stop();
        assertFalse(indicator.isRunning());

        indicator.onStateChanged();
        verify(icon, times(1)).setImage(any());
    }

    // ------------------------------------------------------------------
    // C1 pixel mapping: HiDPI uiScale compensation (platform notes)
    // ------------------------------------------------------------------

    @Test
    public void refreshRendersAtUiScaleCompensatedSize() {
        // On a uiScale=2 desktop the JDK tray canvas blits the image through
        // a 2× Graphics transform (IconCanvas.paint), so the indicator must
        // render at size/2 for the host to receive exactly size×size device
        // pixels — without the compensation the glyph lands magnified and
        // clipped (observed live on this 192-DPI GNOME/XWayland host).
        String previous = System.getProperty("sun.java2d.uiScale");
        System.setProperty("sun.java2d.uiScale", "2");
        try {
            AngleTimer pairing = mock(PairingTimer.class);
            given(pairing.isCancelled()).willReturn(false);
            given(pairing.getSecondsLeft()).willReturn(360);
            given(pairing.getAngle()).willReturn(137.5);
            given(panel.getTimer()).willReturn(pairing);

            TrayIcon icon = mock(TrayIcon.class);
            indicator.installIcon(icon);

            indicator.onStateChanged();

            ArgumentCaptor<Image> images = ArgumentCaptor.forClass(Image.class);
            verify(icon).setImage(images.capture());
            BufferedImage rendered = (BufferedImage) images.getValue();
            assertEquals(SIZE / 2, rendered.getWidth(), "uiScale=2 halves the render edge");
            assertEquals(SIZE / 2, rendered.getHeight());
            // Pixel-identity against the renderer at the compensated size:
            // the indicator renders through TrayIconRenderer at that size,
            // never a scaled-up copy of the full-size image.
            BufferedImage expected = TrayIconRenderer.render(theme, TimerState.PAIRING, 137.5, SIZE / 2);
            int edge = SIZE / 2;
            assertArrayEquals(
                    expected.getRGB(0, 0, edge, edge, null, 0, edge),
                    rendered.getRGB(0, 0, edge, edge, null, 0, edge));
        } finally {
            restoreUiScale(previous);
        }
    }

    @Test
    public void effectiveIconSizeCompensatesUiScaleAndStaysSane() {
        // Direct rules for the compensation: size/uiScale with scale from
        // sun.java2d.uiScale; missing/garbage/degenerate values fall back to
        // 1 (rendering unchanged), and the result is never below 1 pixel.
        String previous = System.getProperty("sun.java2d.uiScale");
        try {
            System.clearProperty("sun.java2d.uiScale");
            assertEquals(16, TrayStatusIndicator.effectiveIconSize(16), "no property -> unchanged");

            System.setProperty("sun.java2d.uiScale", "1");
            assertEquals(16, TrayStatusIndicator.effectiveIconSize(16));

            System.setProperty("sun.java2d.uiScale", "2");
            assertEquals(8, TrayStatusIndicator.effectiveIconSize(16));

            System.setProperty("sun.java2d.uiScale", "3");
            assertEquals(5, TrayStatusIndicator.effectiveIconSize(16), "integer division, floor");

            System.setProperty("sun.java2d.uiScale", " 4 ");
            assertEquals(4, TrayStatusIndicator.effectiveIconSize(16), "surrounding whitespace tolerated");

            System.setProperty("sun.java2d.uiScale", "0");
            assertEquals(16, TrayStatusIndicator.effectiveIconSize(16), "scale below 1 -> 1");
            System.setProperty("sun.java2d.uiScale", "-2");
            assertEquals(16, TrayStatusIndicator.effectiveIconSize(16));
            System.setProperty("sun.java2d.uiScale", "nonsense");
            assertEquals(16, TrayStatusIndicator.effectiveIconSize(16), "unparsable -> 1");

            System.setProperty("sun.java2d.uiScale", "8");
            assertEquals(2, TrayStatusIndicator.effectiveIconSize(16));
            assertEquals(1, TrayStatusIndicator.effectiveIconSize(1), "never below 1 pixel");
        } finally {
            restoreUiScale(previous);
        }
    }

    /** Restores {@code sun.java2d.uiScale} to its pre-test state (null clears it). */
    private static void restoreUiScale(String previous) {
        if (previous == null) {
            System.clearProperty("sun.java2d.uiScale");
        } else {
            System.setProperty("sun.java2d.uiScale", previous);
        }
    }

    // ------------------------------------------------------------------
    // C1 popup: exactly three actions in order, toggle label mirrors the panel
    // ------------------------------------------------------------------

    @Test
    public void popupHasExactlyThreeActionsInContractOrder() {
        given(panel.getToggleText()).willReturn("Stop timer");

        List<TrayStatusIndicator.MenuEntry> entries = indicator.menuEntries();

        assertEquals(3, entries.size(), "exactly three actions — full menu parity is never added (I3)");
        assertEquals("Stop timer", entries.get(0).label());
        assertEquals("Show window", entries.get(1).label());
        assertEquals("Exit", entries.get(2).label());
    }

    @Test
    public void toggleLabelMirrorsPanelGetToggleText() {
        given(panel.getToggleText()).willReturn("Stop timer");
        assertEquals("Stop timer", indicator.menuEntries().get(0).label());

        // The label is read live from the panel — never a duplicated string.
        given(panel.getToggleText()).willReturn("Start timer");
        assertEquals("Start timer", indicator.menuEntries().get(0).label());
    }

    // ------------------------------------------------------------------
    // Story 2 (T014/T016): toggle dispatches to the panel, restore fires the callback
    // ------------------------------------------------------------------

    @Test
    public void toggleDispatchesPanelToggleOnceAndRerendersForNewState() {
        // The panel's timer before the toggle: a running pairing session.
        AngleTimer pairing = mock(PairingTimer.class);
        given(pairing.isCancelled()).willReturn(false);
        given(pairing.getSecondsLeft()).willReturn(360);
        given(panel.getTimer()).willReturn(pairing);
        given(panel.getToggleText()).willReturn("Stop timer");

        // toggle() flips the panel to a running pause phase — the refresh
        // inside handleToggle must re-resolve from the *new* timer instance
        // (never cached, C7 I2) and render the pause glyph.
        AngleTimer pause = mock(PauseTimer.class);
        given(pause.isCancelled()).willReturn(false);
        given(pause.getSecondsLeft()).willReturn(300);
        doAnswer(invocation -> {
            given(panel.getTimer()).willReturn(pause);
            return null;
        }).when(panel).toggle();

        TrayIcon icon = mock(TrayIcon.class);
        indicator.installIcon(icon);

        AtomicInteger toggleCallbacks = new AtomicInteger();
        indicator.setToggleRequested(toggleCallbacks::incrementAndGet);

        assertEquals("Stop timer", indicator.menuEntries().get(0).label(),
                "the toggle item label mirrors TimerPanel.getToggleText()");
        indicator.menuEntries().get(0).action().run();

        verify(panel, times(1)).toggle();
        ArgumentCaptor<Image> image = ArgumentCaptor.forClass(Image.class);
        verify(icon, times(1)).setImage(image.capture());
        assertRenderedAs(image.getValue(), TimerState.PAUSE);
        verify(icon, times(1)).setToolTip("5m");
        assertEquals(1, toggleCallbacks.get(),
                "the observational hook fires once, after the internal toggle");
    }

    @Test
    public void restoreActionInvokesTheInjectedCallbackExactlyOnce() {
        AtomicInteger restores = new AtomicInteger();
        indicator.setRestoreRequested(restores::incrementAndGet);

        indicator.menuEntries().get(1).action().run();

        assertEquals(1, restores.get());
    }

    @Test
    public void restoreWithoutCallbackIsASilentNoOp() {
        // The indicator never assumes frame ownership: without an injected
        // callback the restore item does nothing and never throws (T015).
        assertDoesNotThrow(() -> indicator.menuEntries().get(1).action().run());
    }

    // ------------------------------------------------------------------
    // C5 lifecycle: stop() is idempotent and disables further refresh
    // ------------------------------------------------------------------

    @Test
    public void stopIsIdempotentAndDisablesRefresh() {
        TrayIcon icon = mock(TrayIcon.class);
        indicator.installIcon(icon);
        assertTrue(indicator.isRunning());

        indicator.onStateChanged();
        verify(icon).setImage(any());

        indicator.stop();
        assertFalse(indicator.isRunning());
        assertDoesNotThrow(indicator::stop, "a second stop() must never throw (C5 I1)");

        indicator.onStateChanged();
        verify(icon, times(1)).setImage(any());
        verify(icon, times(1)).setToolTip(any());
    }

    // ------------------------------------------------------------------
    // Story 3 (T020): exit runs stop() to completion before the callback
    // ------------------------------------------------------------------

    @Test
    public void exitRemovesIconBeforeTheExitCallbackFires() {
        // C5 ordering: the exit item runs stop() — icon removal, state
        // cleared — to completion, and only then fires the exit callback
        // (the app wires System.exit(0) there; research R5: the AWT EDT is
        // non-daemon, so the process may only exit after cleanup).
        TrayIcon icon = mock(TrayIcon.class);
        indicator.installIcon(icon);
        indicator.onStateChanged();
        verify(icon, times(1)).setImage(any());

        AtomicBoolean runningWhenCallbackFired = new AtomicBoolean(true);
        AtomicBoolean callbackFired = new AtomicBoolean(false);
        indicator.setExitRequested(() -> {
            runningWhenCallbackFired.set(indicator.isRunning());
            callbackFired.set(true);
        });

        indicator.menuEntries().get(2).action().run();

        assertTrue(callbackFired.get(), "the exit item must fire the exit callback");
        assertFalse(runningWhenCallbackFired.get(),
                "stop() must have completed (state cleared) before the callback fires");
        // After exit: refresh is disabled — the icon is never touched again.
        indicator.onStateChanged();
        verify(icon, times(1)).setImage(any());
    }

    @Test
    public void doubleExitIsSafe() {
        // C5 I1: repeated exits never throw and never double-dispose — the
        // second stop() finds nothing left to remove.
        AtomicInteger exits = new AtomicInteger();
        indicator.setExitRequested(exits::incrementAndGet);
        TrayIcon icon = mock(TrayIcon.class);
        indicator.installIcon(icon);

        assertDoesNotThrow(() -> indicator.menuEntries().get(2).action().run());
        assertDoesNotThrow(() -> indicator.menuEntries().get(2).action().run());

        assertEquals(2, exits.get());
        assertFalse(indicator.isRunning());
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /**
     * Asserts pixel-identity against the renderer's output for the given
     * theme and state — sound because {@link TrayIconRenderer#render} is
     * pure (C4 I1).
     *
     * <p>The mocked timers of the calling tests leave {@code getAngle()} at
     * its interface default (0.0), which is the angle the indicator reads
     * fresh per refresh (008 data-model Entity 1); the expected image is
     * rendered at that same angle.</p>
     */
    private void assertRenderedAs(Image image, TimerState state) {
        assertRenderedAs(image, theme, state);
    }

    private void assertRenderedAs(Image image, Theme renderTheme, TimerState state) {
        assertTrue(image instanceof BufferedImage, "icon image must be a BufferedImage");
        BufferedImage expected = TrayIconRenderer.render(renderTheme, state, 0.0, SIZE);
        BufferedImage actual = (BufferedImage) image;
        int width = expected.getWidth();
        int height = expected.getHeight();
        assertEquals(width, actual.getWidth());
        assertEquals(height, actual.getHeight());
        assertArrayEquals(
                expected.getRGB(0, 0, width, height, null, 0, width),
                actual.getRGB(0, 0, width, height, null, 0, width));
    }
}