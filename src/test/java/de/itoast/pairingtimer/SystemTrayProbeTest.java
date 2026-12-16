package de.itoast.pairingtimer;

import org.junit.jupiter.api.Test;

import java.awt.SystemTray;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

/**
 * Contract C2 (007 tray-status-area): {@link SystemTrayProbe#available()}
 * never throws, is a pure repeatable query, and degrades to {@code false}
 * wherever the platform has no status area (FR-007).
 *
 * <p>Headless-safe (Constitution IV): the probe only queries
 * {@link SystemTray} — it never creates a tray, never adds icons. The
 * environment-dependent branch (a host that really has a tray) is guarded
 * by a JUnit assumption, so the suite passes on tray-less CI and on this
 * GNOME/Wayland workstation alike.</p>
 */
public class SystemTrayProbeTest {

    @Test
    public void availableNeverThrowsAndIsRepeatable() {
        // C2: never throws on any platform or in any environment — including
        // headless CI where getSystemTray() would throw HeadlessException.
        boolean first = assertDoesNotThrow(SystemTrayProbe::available);
        boolean second = assertDoesNotThrow(SystemTrayProbe::available);
        // Pure query: same answer every time, no side effects.
        assertEquals(first, second);
    }

    @Test
    public void availableIsFalseWhenThePlatformHasNoStatusArea() {
        // C2 I1 / FR-007: GNOME without tray support (this workstation,
        // verified 2026-12-16), headless JVMs, and minimal WMs must all
        // report false so the app behaves exactly as it does today.
        assumeFalse(SystemTray.isSupported(),
                "host has a status area — nothing to degrade here");
        assertFalse(SystemTrayProbe.available());
    }
}