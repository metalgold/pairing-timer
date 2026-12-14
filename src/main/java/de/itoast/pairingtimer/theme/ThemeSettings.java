package de.itoast.pairingtimer.theme;

import java.util.prefs.Preferences;

/**
 * Persists the selected theme across app restarts (data-model D3, FR-008;
 * research R4).
 *
 * <p>Backend: {@code java.util.prefs.Preferences} (JDK-built-in, OS-native
 * storage, zero dependencies). The node is constructor-injected so tests can
 * supply a mock or isolated node (Constitution IV). Single key
 * {@code selectedTheme}; the value is the {@link ThemeId} id string only
 * (D2/D8).</p>
 *
 * <p>Reads are tolerant (FR-009, SC-007): a missing, unknown, or corrupt
 * stored value — or an unreadable backing store — resolves to
 * {@link ThemeId#CLASSIC} and {@link #load()} never throws to the caller.
 * Writes are best-effort (contract C5): a failed write must not break the
 * running app and is logged at most once.</p>
 */
public class ThemeSettings {

    static final String KEY = "selectedTheme";

    private final Preferences node;
    private boolean writeFailureLogged;

    public ThemeSettings(Preferences node) {
        this.node = node;
    }

    /**
     * The app's own persisted settings, stored under the app's package
     * node ({@code /de/itoast/pairingtimer}; data-model D3, quickstart
     * Q5). The returned instance is safe for startup resolution and
     * best-effort saves.
     */
    public static ThemeSettings forApp() {
        return new ThemeSettings(Preferences.userNodeForPackage(ThemeSettings.class));
    }

    /**
     * Returns the stored theme, or {@link ThemeId#CLASSIC} when the value is
     * missing, unknown, corrupt, or unreadable. Never throws (D3; FR-009).
     */
    public ThemeId load() {
        String value;
        try {
            value = node.get(KEY, null);
        } catch (RuntimeException e) {
            // Unreadable backing store behaves exactly like a missing value.
            value = null;
        }
        return ThemeId.fromString(value);
    }

    /**
     * Best-effort persistence of the selected theme (D3). A write failure
     * never propagates — the running app and the visual switch stay intact —
     * and is reported to stderr at most once.
     */
    public void save(ThemeId themeId) {
        try {
            node.put(KEY, themeId.getId());
        } catch (RuntimeException e) {
            if (!writeFailureLogged) {
                writeFailureLogged = true;
                System.err.println("Theme preference could not be saved: " + e);
            }
        }
    }
}