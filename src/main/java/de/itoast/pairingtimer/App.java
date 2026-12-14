package de.itoast.pairingtimer;

import de.itoast.pairingtimer.theme.ThemeCatalog;
import de.itoast.pairingtimer.theme.ThemeSettings;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public class App {

    public static void main(String[] args) throws InterruptedException {
        // Must run before any AWT/Swing class is loaded: the JDK reads
        // sun.java2d.uiScale exactly once, during Toolkit initialization.
        applyHiDpiScale();
        loadUIWith(TimerConfiguration.configure(args));
    }

    private static void loadUIWith(TimerConfiguration timerConfiguration) {
        TimerPanel timerPanel = new TimerPanel(timerConfiguration);
        // Startup theme resolution (T016, contract C5): the saved
        // preference is applied before the frame is shown. load() is
        // tolerant (missing/unknown/corrupt value or unreadable store ->
        // Classic, never throws) and resolve() never returns null, so no
        // error path exists here (FR-009, SC-007).
        timerPanel.setTheme(new ThemeCatalog().resolve(ThemeSettings.forApp().load()));
        new TimerFrame(timerPanel, timerConfiguration);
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