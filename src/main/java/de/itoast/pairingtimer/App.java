package de.itoast.pairingtimer;

import de.itoast.pairingtimer.theme.ThemeCatalog;
import de.itoast.pairingtimer.theme.ThemeSettings;

import javax.swing.JComponent;
import javax.swing.RepaintManager;
import javax.swing.SwingUtilities;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.function.BooleanSupplier;

public class App {

    /** Edge length of the tray icon in pixels — the legibility floor for the procedural glyph (research R3, T005). */
    static final int TRAY_ICON_SIZE = 16;

    public static void main(String[] args) throws InterruptedException {
        // Must run before any AWT/Swing class is loaded: the JDK reads
        // sun.java2d.uiScale exactly once, during Toolkit initialization.
        applyHiDpiScale();
        loadUIWith(TimerConfiguration.configure(args));
    }

    private static void loadUIWith(TimerConfiguration timerConfiguration) {
        loadUIWith(timerConfiguration, SystemTrayProbe::available);
    }

    /**
     * The launch path with the tray availability injected (contract C6, T010):
     * the zero-arg path stays untouched (Constitution Principle V), the seam
     * exists so tests can fake the probe (T012). Order per C6: panel first,
     * then the guarded tray wiring, then the frame — the indicator must exist
     * before the frame so {@code TimerFrame} can pick its close operation.
     * When the availability probe says {@code false}, the indicator stays
     * {@code null} and the app behaves exactly as today (FR-007, invariant I1).
     *
     * @return the created frame (package-private for the test seam, T012)
     */
    static TimerFrame loadUIWith(TimerConfiguration timerConfiguration, BooleanSupplier trayAvailability) {
        // The repaint hook must be installed before any Swing component is
        // created, so every component resolves to this manager (research R4,
        // contract C7: push-based updates, no polling, no extra thread).
        TrayRepaintHook trayHook = new TrayRepaintHook();
        RepaintManager.setCurrentManager(trayHook);

        TimerPanel timerPanel = new TimerPanel(timerConfiguration);
        // Startup theme resolution (T016, contract C5): the saved
        // preference is applied before the frame is shown. load() is
        // tolerant (missing/unknown/corrupt value or unreadable store ->
        // Classic, never throws) and resolve() never returns null, so no
        // error path exists here (FR-009, SC-007).
        timerPanel.setTheme(new ThemeCatalog().resolve(ThemeSettings.forApp().load()));

        TrayStatusIndicator indicator = createTrayIndicator(timerPanel, trayAvailability);
        trayHook.bind(timerPanel, indicator);

        TimerFrame frame = new TimerFrame(timerPanel, timerConfiguration, indicator);
        wireTrayActions(indicator, frame);
        return frame;
    }

    /**
     * Tray action wiring (T014/T015/T019): the toggle needs no caller — the
     * indicator delegates to {@link TimerPanel#toggle()} itself and refreshes
     * from the panel (research R5) — so only restore and exit are injected
     * here. Restore targets the real window's {@link TimerFrame#restore()}
     * (C6); exit terminates the process, but only after the indicator's own
     * cleanup ran (C5: the exit item executes {@code stop()} — icon removal —
     * to completion before this callback fires; the AWT EDT is non-daemon, so
     * the process may only exit after cleanup, research R5). Without an
     * indicator there is no popup, hence nothing to wire.
     */
    static void wireTrayActions(TrayStatusIndicator indicator, TimerFrame frame) {
        wireTrayActions(indicator, frame, () -> System.exit(0));
    }

    /** The exit target is injectable so tests can wire a fake and exercise the full chain (T020). */
    static void wireTrayActions(TrayStatusIndicator indicator, TimerFrame frame, Runnable exitAction) {
        if (indicator != null) {
            indicator.setRestoreRequested(frame::restore);
            indicator.setExitRequested(exitAction);
        }
    }

    /**
     * The guarded tray wiring (contract C6): {@code null} when the availability
     * seam says {@code false} — no indicator, no tray contact, app behaves as
     * today (FR-007). When available, the indicator is created for the panel
     * and started; a failed start degrades to a non-running indicator (the
     * indicator's own silent no-op), which {@code TimerFrame.closeOperationFor}
     * still treats as "no tray". The panel's theme is read fresh on every
     * refresh (008 C5), so no theme is passed here.
     */
    static TrayStatusIndicator createTrayIndicator(TimerPanel panel, BooleanSupplier availability) {
        if (!availability.getAsBoolean()) {
            return null;
        }
        TrayStatusIndicator indicator =
                new TrayStatusIndicator(panel, availability, TRAY_ICON_SIZE);
        indicator.start();
        return indicator;
    }

    /**
     * Push-based tray refresh (research R4, contract C7): piggybacks on the
     * panel's repaint path — the existing per-second timer tick already calls
     * {@code panel.repaint(...)}, and repaints also fire on resize, activation,
     * and configuration restarts — and pushes every panel repaint into the
     * indicator's {@code onStateChanged()}. No polling loop, no extra thread
     * (C7 I1); the refresh stays cheap, so the extra repaint traffic from
     * resize/activation is harmless. Installed as the current
     * {@link RepaintManager} before any component is created; repaints arrive
     * off the EDT (the timer tasks run on their own threads), so the refresh
     * is dispatched onto the EDT.
     */
    static class TrayRepaintHook extends RepaintManager {
        private volatile TimerPanel panel;
        private volatile TrayStatusIndicator indicator;

        /** Binds the watched panel and (optionally) the indicator; both may be set after installation. */
        void bind(TimerPanel panel, TrayStatusIndicator indicator) {
            this.panel = panel;
            this.indicator = indicator;
        }

        @Override
        public void addDirtyRegion(JComponent c, int x, int y, int w, int h) {
            super.addDirtyRegion(c, x, y, w, h);
            if (c == panel && indicator != null) {
                // onStateChanged() is a no-op when the indicator never made it
                // into the tray, and re-resolves the state fresh every time
                // (C7 I2 — the timer instance is never cached).
                SwingUtilities.invokeLater(indicator::onStateChanged);
            }
        }
    }

    /**
     * OpenJDK does not detect desktop scaling on Linux since Java 17
     * (JDK-8239894 removed the gsettings-based detection): it only honors
     * the J2D_UISCALE / GDK_SCALE environment variables and the
     * sun.java2d.uiScale system property, and it reads that property once
     * during Toolkit initialization. A desktop that advertises its scale
     * via Xft.dpi instead (GNOME on a 5K monitor sets Xft.dpi=192) would
     * therefore render the UI at 1x - tiny on a high-DPI screen.
     *
     * This derives an integer scale from Xft.dpi (read via xrdb -query,
     * the same source the NetBeans launcher uses) and sets
     * sun.java2d.uiScale. Any explicit setting by the user or a startup
     * script wins and is never touched. The JDK only supports integer
     * scales (fractional values such as 1.5 are ignored), so desktops
     * below 2x are left alone. Any failure (xrdb missing, no X server,
     * unreadable value) silently keeps the previous 1x behavior.
     */
    static void applyHiDpiScale() {
        if (!System.getProperty("os.name", "").contains("Linux")) {
            return;
        }
        if (System.getProperty("sun.java2d.uiScale") != null
                || System.getenv("J2D_UISCALE") != null
                || System.getenv("GDK_SCALE") != null
                || "false".equalsIgnoreCase(System.getProperty("sun.java2d.uiScale.enabled"))) {
            return;
        }
        try {
            int scale = scaleForDpi(readXftDpi());
            if (scale > 1) {
                System.setProperty("sun.java2d.uiScale", Integer.toString(scale));
            }
        } catch (Exception ignored) {
            // Keep the JDK default (1x).
        }
    }

    /**
     * Largest integer UI scale for the given Xft.dpi: 192 -> 2, 288 -> 3,
     * ...; anything below 192 DPI (and unusable values) maps to 1.
     */
    static int scaleForDpi(double xftDpi) {
        if (!Double.isFinite(xftDpi) || xftDpi < 192) {
            return 1;
        }
        return Math.min((int) (xftDpi / 96.0), 8);
    }

    /** Reads the "Xft.dpi" X resource; NaN when absent or unreadable. */
    private static double readXftDpi() throws Exception {
        Process xrdb = new ProcessBuilder("xrdb", "-query")
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
        try {
            if (!xrdb.waitFor(Duration.ofSeconds(2))) {
                xrdb.destroyForcibly();
                return Double.NaN;
            }
            try (BufferedReader out = new BufferedReader(
                    new InputStreamReader(xrdb.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = out.readLine()) != null) {
                    int colon = line.indexOf(':');
                    if (colon > 0 && "Xft.dpi".equalsIgnoreCase(line.substring(0, colon).trim())) {
                        return Double.parseDouble(line.substring(colon + 1).trim());
                    }
                }
            }
            return Double.NaN;
        } finally {
            xrdb.destroy();
        }
    }

}