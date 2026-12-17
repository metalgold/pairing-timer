package de.itoast.pairingtimer;

import de.itoast.pairingtimer.theme.ClassicTheme;
import de.itoast.pairingtimer.theme.SwissTheme;
import de.itoast.pairingtimer.theme.Theme;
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
 * Contract C4 (007 tray-status-area) extended by the 008 progress seam
 * (contract C1): square ARGB output with an opaque dark tile background
 * (C4 I2 platform note — XEmbed can never honor transparency), positive-size
 * rejection, the null-theme default glyph, the two bundled theme glyph
 * colors, glyph/tile contrast, four distinct state renderings, purity
 * (C4 I1–I3), and angle-independence of the resting glyphs (008 C1 I2).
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

    /** Fully opaque RGB of a color, for center-pixel assertions. */
    private static int opaque(Color color) {
        return (0xFF << 24) | (color.getRGB() & 0x00FFFFFF);
    }

    /** WCAG 2.x relative luminance of an sRGB channel triple. */
    private static double luminance(int rgb) {
        double[] lin = new double[3];
        for (int i = 0; i < 3; i++) {
            double c = ((rgb >> (16 - 8 * i)) & 0xFF) / 255.0;
            lin[i] = c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * lin[0] + 0.7152 * lin[1] + 0.0722 * lin[2];
    }

    /** WCAG contrast ratio between two opaque sRGB colors. */
    private static double contrast(Color a, Color b) {
        double la = luminance(opaque(a));
        double lb = luminance(opaque(b));
        double lighter = Math.max(la, lb);
        double darker = Math.min(la, lb);
        return (lighter + 0.05) / (darker + 0.05);
    }

    // --- C4: output shape, ARGB, opaque tile background ---------------------

    @Test
    public void renderProducesSquareArgbImageWithOpaqueTileBackground() {
        for (TimerState state : TimerState.values()) {
            BufferedImage image = TrayIconRenderer.render(null, state, 0, 16);
            assertNotNull(image, "render must never return null for " + state);
            assertEquals(16, image.getWidth(), "width must equal size");
            assertEquals(16, image.getHeight(), "height must equal size");
            assertEquals(BufferedImage.TYPE_INT_ARGB, image.getType(),
                    "output must be ARGB for " + state);
            // Corners carry the opaque dark tile (C4 I2 — XEmbed hosts fill
            // the slot opaquely; transparency cannot survive the platform).
            for (int[] corner : new int[][]{{0, 0}, {15, 0}, {0, 15}, {15, 15}}) {
                assertEquals(opaque(TrayIconRenderer.TRAY_BACKGROUND),
                        image.getRGB(corner[0], corner[1]),
                        "corner pixel must be the opaque tile for " + state);
            }
        }
    }

    // --- C4 I2: glyph legibility on the tile --------------------------------

    @Test
    public void bothGlyphColorsContrastEnoughWithTheTileBackground() {
        // FR-004 legibility floor: both lightened accents must stay clearly
        // readable on the dark tile (WCAG AA for small text: 4.5:1).
        assertTrue(contrast(TrayIconRenderer.CLASSIC_GLYPH, TrayIconRenderer.TRAY_BACKGROUND) >= 4.5,
                "Classic glyph must contrast with the tile");
        assertTrue(contrast(TrayIconRenderer.SWISS_GLYPH, TrayIconRenderer.TRAY_BACKGROUND) >= 4.5,
                "Swiss glyph must contrast with the tile");
    }

    @Test
    public void renderHonorsVariousStatusAreaSizes() {
        // C4: 16–20 px on macOS/Windows, standard Linux tray size — plus
        // degenerate-but-positive and larger sizes for robustness.
        for (int size : new int[]{1, 8, 16, 17, 20, 32, 64}) {
            BufferedImage image = TrayIconRenderer.render(new ClassicTheme(), TimerState.PAIRING, 0, size);
            assertEquals(size, image.getWidth());
            assertEquals(size, image.getHeight());
        }
    }

    // --- C4: non-positive size rejection ------------------------------------

    @Test
    public void nonPositiveSizeIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> TrayIconRenderer.render(null, TimerState.PAIRING, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> TrayIconRenderer.render(null, TimerState.PAIRING, 0, -1));
        assertThrows(IllegalArgumentException.class,
                () -> TrayIconRenderer.render(null, TimerState.ENDED, 0, Integer.MIN_VALUE));
    }

    // --- C4: theme awareness and the null-theme fallback ---------------------

    @Test
    public void glyphMappingCoversTheTwoBundledThemesAndUnknownInputs() {
        assertEquals(TrayIconRenderer.SWISS_GLYPH, TrayIconRenderer.glyphFor(new SwissTheme()));
        assertEquals(TrayIconRenderer.CLASSIC_GLYPH, TrayIconRenderer.glyphFor(new ClassicTheme()));
        // Unknown/null themes mirror ThemeCatalog.resolve's tolerance.
        assertEquals(TrayIconRenderer.CLASSIC_GLYPH, TrayIconRenderer.glyphFor(null));
        assertEquals(TrayIconRenderer.CLASSIC_GLYPH,
                TrayIconRenderer.glyphFor((g2, timer, bounds, remaining) -> { /* unknown theme */ }));
    }

    @Test
    public void nullThemeFallsBackToDefaultGlyphWithoutThrowing() {
        BufferedImage image = TrayIconRenderer.render(null, TimerState.PAIRING, 0, 16);
        assertNotNull(image);
        // The dot's center pixel carries the default (Classic) glyph color.
        assertEquals(opaque(TrayIconRenderer.CLASSIC_GLYPH), image.getRGB(8, 8));
    }

    @Test
    public void classicThemeRendersWithTheClassicGlyph() {
        BufferedImage image = TrayIconRenderer.render(new ClassicTheme(), TimerState.PAIRING, 0, 16);
        assertEquals(opaque(TrayIconRenderer.CLASSIC_GLYPH), image.getRGB(8, 8));
    }

    @Test
    public void swissThemeRendersWithTheSwissGlyph() {
        BufferedImage image = TrayIconRenderer.render(new SwissTheme(), TimerState.PAIRING, 0, 16);
        assertEquals(opaque(TrayIconRenderer.SWISS_GLYPH), image.getRGB(8, 8));
    }

    @Test
    public void themesProduceDifferentIconsForTheSameState() {
        BufferedImage classic = TrayIconRenderer.render(new ClassicTheme(), TimerState.PAIRING, 0, 16);
        BufferedImage swiss = TrayIconRenderer.render(new SwissTheme(), TimerState.PAIRING, 0, 16);
        assertTrue(!Arrays.equals(pixels(classic), pixels(swiss)),
                "theme-aware rendering: Classic and Swiss glyphs must differ");
    }

    // --- C4 I3: four distinct state renderings ------------------------------

    @Test
    public void fourStatesMapToFourDistinctRenderings() {
        TimerState[] states = TimerState.values();
        for (int i = 0; i < states.length; i++) {
            for (int j = i + 1; j < states.length; j++) {
                BufferedImage a = TrayIconRenderer.render(null, states[i], 0, 16);
                BufferedImage b = TrayIconRenderer.render(null, states[j], 0, 16);
                assertTrue(!Arrays.equals(pixels(a), pixels(b)),
                        states[i] + " and " + states[j] + " must render distinctly (C4 I3)");
            }
        }
    }

    // --- C4 I1: purity / determinism -----------------------------------------

    @Test
    public void identicalInputsProducePixelIdenticalOutput() {
        for (TimerState state : TimerState.values()) {
            BufferedImage first = TrayIconRenderer.render(new SwissTheme(), state, 0, 20);
            BufferedImage second = TrayIconRenderer.render(new SwissTheme(), state, 0, 20);
            assertArrayEquals(pixels(first), pixels(second),
                    "render must be a pure function for " + state);
        }
    }

    @Test
    public void nullStateRendersTheStoppedGlyph() {
        // Documented fallback: a null state (which the resolver never
        // produces) renders as STOPPED rather than throwing.
        assertArrayEquals(
                pixels(TrayIconRenderer.render(null, TimerState.STOPPED, 0, 16)),
                pixels(TrayIconRenderer.render(null, null, 0, 16)));
    }

    // --- 008 C1 I2: resting glyphs are angle-independent ----------------------

    @Test
    public void stoppedAndEndedGlyphsAreAngleIndependent() {
        // FR-004 / C1 I2: STOPPED and ENDED are static resting glyphs — for
        // any two distinct angles they must render byte-identical images, at
        // every theme (the angle simply never reaches their drawing path).
        for (TimerState state : new TimerState[]{TimerState.STOPPED, TimerState.ENDED}) {
            for (Theme theme : new Theme[]{null, new ClassicTheme(), new SwissTheme()}) {
                assertArrayEquals(
                        pixels(TrayIconRenderer.render(theme, state, 0, 16)),
                        pixels(TrayIconRenderer.render(theme, state, 200, 16)),
                        state + " must not vary with the angle (C1 I2)");
            }
        }
    }
}