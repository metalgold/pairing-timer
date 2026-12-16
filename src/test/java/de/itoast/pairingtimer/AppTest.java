package de.itoast.pairingtimer;

import de.itoast.pairingtimer.theme.ThemeCatalog;
import de.itoast.pairingtimer.theme.ThemeSettings;
import org.junit.jupiter.api.Test;

import javax.swing.JPanel;
import javax.swing.WindowConstants;
import java.awt.GraphicsEnvironment;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

/**
 * T012 — App-level regression coverage: the zero-arg launch inputs
 * ({@code TimerConfiguration.configure}), the tolerant startup theme
 * resolution, and the guarded tray wiring of contract C6 — with the
 * availability supplier faked unavailable, the load path must still resolve
 * a theme and create the panel without throwing, and never touch the real
 * {@code java.awt.SystemTray} (headless-safe; Constitution Principle IV).
 * Extended for Story 2 (T016): the restore wiring targets the real window,
 * and a trayless host degrades to {@code EXIT_ON_CLOSE} even when the
 * availability seam says {@code true}.
 */
class AppTest {

    // ------------------------------------------------------------------
    // Launch inputs + startup resolution — headless, always runs
    // ------------------------------------------------------------------

    @Test
    void configureParsesFourArgs() {
        TimerConfiguration configuration = TimerConfiguration.configure(new String[]{"60", "30", "4", "10"});
        assertEquals(60, configuration.getPairingDuration());
        assertEquals(30, configuration.getPauseDuration());
        assertEquals(4, configuration.getPairingSessionsBeforePause());
        assertTrue(configuration.hasLimitedPairingSessions());
        assertEquals(10, configuration.getMaxPairingSessions());
    }

    @Test
    void configureWithoutArgsKeepsTheDefaults() {
        TimerConfiguration configuration = TimerConfiguration.configure(null);
        assertEquals(600, configuration.getPairingDuration());
        assertEquals(300, configuration.getPauseDuration());
        assertEquals(4, configuration.getPairingSessionsBeforePause());
        assertFalse(configuration.hasLimitedPairingSessions());
    }

    @Test
    void startupThemeResolutionNeverYieldsNull() {
        assertNotNull(new ThemeCatalog().resolve(ThemeSettings.forApp().load()));
    }

    @Test
    void panelIsCreatedWithTimerAndTheme() {
        TimerPanel panel = new TimerPanel(new TimerConfiguration());
        assertNotNull(panel.getTheme());
        assertNotNull(panel.getTimer());
    }

    // ------------------------------------------------------------------
    // Guarded tray wiring (contract C6) — headless, always runs
    // ------------------------------------------------------------------

    @Test
    void unavailableAvailabilityYieldsNoIndicatorAndTouchesNoTray() {
        TimerPanel panel = new TimerPanel(new TimerConfiguration());
        // The faked supplier answers false: createTrayIndicator must return
        // null before any TrayIcon construction — no SystemTray call at all.
        assertNull(App.createTrayIndicator(panel, () -> false));
    }

    @Test
    void repaintHookIgnoresForeignComponentsAndAMissingIndicator() {
        App.TrayRepaintHook hook = new App.TrayRepaintHook();
        TimerPanel panel = new TimerPanel(new TimerConfiguration());
        JPanel foreign = new JPanel();
        hook.bind(panel, null);
        // Repaints of anything but the watched panel — and any repaint while
        // no indicator is bound — must be plain no-ops, never throw.
        assertDoesNotThrow(() -> hook.addDirtyRegion(foreign, 0, 0, 10, 10));
        assertDoesNotThrow(() -> hook.addDirtyRegion(panel, 0, 0, 10, 10));
    }

    // ------------------------------------------------------------------
    // Full load path — needs a display, skipped headlessly
    // ------------------------------------------------------------------

    @Test
    void loadPathWithFakedUnavailableTrayBuildsTheUiAsToday() {
        assumeFalse(GraphicsEnvironment.isHeadless());
        TimerFrame frame = App.loadUIWith(new TimerConfiguration(), () -> false);
        assertNotNull(frame);
        assertNotNull(frame.window());
        // Invariant I1: without an indicator the frame keeps EXIT_ON_CLOSE.
        assertEquals(WindowConstants.EXIT_ON_CLOSE, frame.window().getDefaultCloseOperation());
        frame.window().dispose();
    }

    @Test
    void traylessHostDegradesToExitOnCloseEvenWhenAvailable() {
        // The availability seam faked *true*, but the host has no tray
        // (or runs headless): the indicator never makes it in, so the frame
        // must still keep today's EXIT_ON_CLOSE (C6 "created successfully",
        // FR-007). Skipped on tray-capable hosts, where the indicator would
        // really start.
        assumeFalse(GraphicsEnvironment.isHeadless());
        assumeFalse(SystemTray.isSupported());
        TimerFrame frame = App.loadUIWith(new TimerConfiguration(), () -> true);
        assertEquals(WindowConstants.EXIT_ON_CLOSE, frame.window().getDefaultCloseOperation());
        frame.window().dispose();
    }

    @Test
    void restoreWiringTargetsTheRealWindow() {
        // T015 end-to-end: the popup's "Show window" entry must reach the
        // real window's restore() — hidden first, then shown again.
        assumeFalse(GraphicsEnvironment.isHeadless());
        TimerConfiguration configuration = new TimerConfiguration();
        TimerPanel panel = new TimerPanel(configuration);
        TimerFrame frame = new TimerFrame(panel, configuration, null);
        TrayStatusIndicator indicator =
                new TrayStatusIndicator(panel, panel.getTheme(), () -> false, App.TRAY_ICON_SIZE);
        indicator.installIcon(mock(TrayIcon.class));
        App.wireTrayActions(indicator, frame);

        frame.window().setVisible(false);
        indicator.menuEntries().get(1).action().run();

        assertTrue(frame.window().isVisible(),
                "the tray's 'Show window' action must show the real window again");
        frame.window().dispose();
    }

    @Test
    void exitWiringRunsCleanupBeforeTheInjectedExitTarget() {
        // T019/T020 end-to-end: the popup's "Exit" entry must run the
        // indicator's stop() — icon removal — to completion, and only then
        // fire the exit target (in production System.exit(0), here a fake
        // so the test JVM survives). The injected target is what proves the
        // ordering: cleanup already done when it runs.
        assumeFalse(GraphicsEnvironment.isHeadless());
        TimerConfiguration configuration = new TimerConfiguration();
        TimerPanel panel = new TimerPanel(configuration);
        TimerFrame frame = new TimerFrame(panel, configuration, null);
        TrayStatusIndicator indicator =
                new TrayStatusIndicator(panel, panel.getTheme(), () -> false, App.TRAY_ICON_SIZE);
        TrayIcon icon = mock(TrayIcon.class);
        indicator.installIcon(icon);
        indicator.onStateChanged();
        verify(icon, times(1)).setImage(any());

        AtomicBoolean runningWhenExitTargetFired = new AtomicBoolean(true);
        AtomicInteger exitTargetCalls = new AtomicInteger();
        App.wireTrayActions(indicator, frame, () -> {
            runningWhenExitTargetFired.set(indicator.isRunning());
            exitTargetCalls.incrementAndGet();
        });

        indicator.menuEntries().get(2).action().run();

        assertEquals(1, exitTargetCalls.get(), "the exit item must fire the exit target");
        assertFalse(runningWhenExitTargetFired.get(),
                "stop() must have completed before the exit target fires (C5 ordering)");
        // After stop() the refresh is disabled — the icon is never touched again.
        indicator.onStateChanged();
        verify(icon, times(1)).setImage(any());
        frame.window().dispose();
    }

    @Test
    void repaintHookPushesWatchedPanelRepaintsToTheIndicator() {
        assumeFalse(GraphicsEnvironment.isHeadless());
        App.TrayRepaintHook hook = new App.TrayRepaintHook();
        TimerPanel panel = new TimerPanel(new TimerConfiguration());
        TrayStatusIndicator indicator = mock(TrayStatusIndicator.class);
        hook.bind(panel, indicator);

        hook.addDirtyRegion(panel, 0, 0, 10, 10);
        // The hook dispatches via invokeLater; the EDT runs the refresh.
        verify(indicator, timeout(2000)).onStateChanged();

        // A repaint of a foreign component must not push anything (the call
        // above remains the only dispatch).
        hook.addDirtyRegion(new JPanel(), 0, 0, 1, 1);
        verify(indicator, times(1)).onStateChanged();
    }
}
