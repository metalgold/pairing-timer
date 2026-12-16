package de.itoast.pairingtimer;

import java.awt.SystemTray;

/**
 * The single availability seam for the OS status area (007 contract C2,
 * FR-007): {@link #available()} answers whether the platform's status area
 * can accept an AWT tray icon — macOS menu bar, Windows notification area,
 * or an XEmbed Linux tray (research R1).
 *
 * <p>Guarantees (C2):</p>
 * <ul>
 *   <li>returns {@code SystemTray.isSupported() && SystemTray.getSystemTray()
 *       != null};</li>
 *   <li>never throws on any platform or in any environment — including
 *       headless CI, where {@code getSystemTray()} would throw
 *       {@link java.awt.HeadlessException};</li>
 *   <li>never creates the tray, never adds icons, no side effects — a pure
 *       query, repeatable with the same answer;</li>
 *   <li>no other class calls {@code SystemTray.isSupported()} directly:
 *       {@code App} asks this probe, and only {@code TrayStatusIndicator}
 *       touches the real {@code TrayIcon} add path.</li>
 * </ul>
 *
 * <p>On desktops without a status area (GNOME/Wayland, minimal window
 * managers — research R1) the answer is {@code false} and the app behaves
 * exactly as it does today: no indicator, no error (FR-007).</p>
 */
final class SystemTrayProbe {

    private SystemTrayProbe() {
        // Pure query — never instantiated.
    }

    /**
     * @return {@code true} exactly when the platform's status area can
     *         accept an AWT tray icon (C2 I2); {@code false} on headless
     *         JVMs, GNOME without tray support, and any desktop without a
     *         status area (C2 I1) — never throwing.
     */
    static boolean available() {
        try {
            return SystemTray.isSupported() && SystemTray.getSystemTray() != null;
        } catch (UnsupportedOperationException e) {
            // HeadlessException extends UnsupportedOperationException, and
            // some environments report an absent tray via this type as
            // well; both degrade to "no indicator" (FR-007).
            return false;
        } catch (SecurityException e) {
            // Restricted security manager: no tray access — degrade (FR-007).
            return false;
        } catch (RuntimeException e) {
            // C2: never throws in any environment — any further AWT tray
            // failure degrades to "no indicator" rather than breaking the
            // app's startup.
            return false;
        }
    }
}