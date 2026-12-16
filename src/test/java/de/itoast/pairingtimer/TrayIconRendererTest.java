package de.itoast.pairingtimer;

import de.itoast.pairingtimer.theme.ClassicTheme;
import de.itoast.pairingtimer.theme.SwissTheme;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Contract C4 (007 tray-status-area): square ARGB output with a transparent
 * background, positive-size rejection, the null-theme default accent, the
 * two bundled theme accents, four distinct state renderings, and purity
 * (C4 I1–I3).
 *
 * <p>Headless-safe (Constitution IV): everything renders into offscreen
 * {@link BufferedImage}s — no Toolkit, no SystemTray, no display — the same
 * pattern {@code SwissThemeTest} already uses.</p>
 */
public class TrayIconRendererTest {

    private static int[] pixels(BufferedImage image) {
        int[] pixels = new int[image.getWidth() * image.getHeight()];
        image.getRGB(0, 0, image.getWidth(), image.getHeight(), pixels, 0, image.getWidth());
        return pixels;
    }

    /** Fully opaque RGB of an accent, for center-pixel assertions. */
    private static int opaque(Color accent) {
        return (0xFF << 24) | (accent.getRGB() & 0x00FFFFFF);
    }

    // --- C4: output shape, ARGB, transparent background --------------------

    @Test
    public void renderProducesSquareArgbImageWithTransparentBackground() {
        for (TimerState state : TimerState.values()) {
            BufferedImage image = TrayIconRenderer.render(null, state, 16);
            assertNotNull(image, "render must never return null for " + state);
            assertEquals(16, image.getWidth(), "width must equal size");
            assertEquals(16, image.getHeight(), "height must equal size");
            assertEquals(BufferedImage.TYPE_INT_ARGB, image.getType(),
                    "output must be ARGB for " + state);
            // Corners stay transparent (C4 I2 — light/dark legibility).
            for (int[] corner : new int[][]{{0, 0}, {15, 0}, {0, 15}, {15, 15}}) {
                assertEquals(0, image.getRGB(corner[0], corner[1]) >>> 24,
                        "corner pixel must be transparent for " + state);
            }
        }
    }

    @Test
    public void renderHonorsVariousStatusAreaSizes() {
        // C4: 16–20 px on macOS/Windows, standard Linux tray size — plus
        // degenerate-but-positive and larger sizes for robustness.
        for (int size : new int[]{1, 8, 16, 17, 20, 32, 64}) {
            BufferedImage image = TrayIconRenderer.render(new ClassicTheme(), TimerState.PAIRING, size);
            assertEquals(size, image.getWidth());
            assertEquals(size, image.getHeight());
        }
    }

    // --- C4: non-positive size rejection ------------------------------------

    @Test
    public void nonPositiveSizeIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> TrayIconRenderer.render(null, TimerState.PAIRING, 0));
        assertThrows(IllegalArgumentException.class,
                () -> TrayIconRenderer.render(null, TimerState.PAIRING, -1));
        assertThrows(IllegalArgumentException.class,
                () -> TrayIconRenderer.render(null, TimerState.ENDED, Integer.MIN_VALUE));
    }

    // --- C4: theme awareness and the null-theme fallback ---------------------

    @Test
    public void nullThemeFallsBackToDefaultAccentWithoutThrowing() {
        BufferedImage image = TrayIconRenderer.render(null, TimerState.PAIRING, 16);
        assertNotNull(image);
        // The dot's center pixel carries the default (Classic) accent.
        assertEquals(opaque(TrayIconRenderer.CLASSIC_ACCENT), image.getRGB(8, 8));
    }

    @Test
    public void classicThemeRendersWithTheClassicAccent() {
        BufferedImage image = TrayIconRenderer.render(new ClassicTheme(), TimerState.PAIRING, 16);
        assertEquals(opaque(TrayIconRenderer.CLASSIC_ACCENT), image.getRGB(8, 8));
    }

    @Test
    public void swissThemeRendersWithTheSwissAccent() {
        BufferedImage image = TrayIconRenderer.render(new SwissTheme(), TimerState.PAIRING, 16);
        assertEquals(opaque(TrayIconRenderer.SWISS_ACCENT), image.getRGB(8, 8));
    }

    @Test
    public void themesProduceDifferentIconsForTheSameState() {
        BufferedImage classic = TrayIconRenderer.render(new ClassicTheme(), TimerState.PAIRING, 16);
        BufferedImage swiss = TrayIconRenderer.render(new SwissTheme(), TimerState.PAIRING, 16);
        assertTrue(!Arrays.equals(pixels(classic), pixels(swiss)),
                "theme-aware rendering: Classic and Swiss accents must differ");
    }

    // --- C4 I3: four distinct state renderings ------------------------------

    @Test
    public void fourStatesMapToFourDistinctRenderings() {
        TimerState[] states = TimerState.values();
        for (int i = 0; i < states.length; i++) {
            for (int j = i + 1; j < states.length; j++) {
                BufferedImage a = TrayIconRenderer.render(null, states[i], 16);
                BufferedImage b = TrayIconRenderer.render(null, states[j], 16);
                assertTrue(!Arrays.equals(pixels(a), pixels(b)),
                        states[i] + " and " + states[j] + " must render distinctly (C4 I3)");
            }
        }
    }

    // --- C4 I1: purity / determinism -----------------------------------------

    @Test
    public void identicalInputsProducePixelIdenticalOutput() {
        for (TimerState state : TimerState.values()) {
            BufferedImage first = TrayIconRenderer.render(new SwissTheme(), state, 20);
            BufferedImage second = TrayIconRenderer.render(new SwissTheme(), state, 20);
            assertArrayEquals(pixels(first), pixels(second),
                    "render must be a pure function for " + state);
        }
    }

    @Test
    public void nullStateRendersTheStoppedGlyph() {
        // Documented fallback: a null state (which the resolver never
        // produces) renders as STOPPED rather than throwing.
        assertArrayEquals(
                pixels(TrayIconRenderer.render(null, TimerState.STOPPED, 16)),
                pixels(TrayIconRenderer.render(null, null, 16)));
    }
}