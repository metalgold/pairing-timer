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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Contract C4 (007 tray-status-area) extended by the 008 animated-icon
 * contracts C1–C4: square ARGB output with an opaque dark tile background
 * (C4 I2 platform note — XEmbed can never honor transparency), positive-size
 * rejection, the null-theme default glyph, the two bundled theme glyph
 * colors, glyph/tile contrast, four distinct state renderings, purity
 * (C4 I1–I3), angle-independence of the resting glyphs (008 C1 I2), the
 * animated PAIRING/PAUSE geometry (C3: theme-mirrored wedge/arc/hand, the
 * window's angle conventions, growth across 0/90/180/359/360), the
 * PAIRING/PAUSE pixel-difference grid (C4 I1), and the legibility floor —
 * clamped strokes and stable proportions at the 16 px floor (C2 I1, FR-005).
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

    /** Squared RGB distance between two packed ARGB pixels (alpha ignored). */
    private static long sqDist(int a, int b) {
        long dr = ((a >> 16) & 0xFF) - ((b >> 16) & 0xFF);
        long dg = ((a >> 8) & 0xFF) - ((b >> 8) & 0xFF);
        long db = (a & 0xFF) - (b & 0xFF);
        return dr * dr + dg * dg + db * db;
    }

    /**
     * Number of pixels whose color is closer to {@code glyph} than to the
     * tile — an antialiasing-tolerant proxy for glyph coverage. Exact-color
     * counts would undercount antialiased edges; this counts every pixel
     * that reads as glyph rather than background.
     */
    private static long glyphCoveredPixels(BufferedImage image, Color glyph) {
        int glyphRgb = opaque(glyph);
        int tileRgb = opaque(TrayIconRenderer.TRAY_BACKGROUND);
        long count = 0;
        for (int pixel : pixels(image)) {
            if (sqDist(pixel, glyphRgb) < sqDist(pixel, tileRgb)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Whether the pixel at {@code (x, y)} reads as glyph rather than tile —
     * the same antialiasing-tolerant rule {@link #glyphCoveredPixels} uses,
     * for single-pixel assertions.
     */
    private static boolean readsAsGlyph(BufferedImage image, Color glyph, int x, int y) {
        int pixel = image.getRGB(x, y);
        int tileRgb = opaque(TrayIconRenderer.TRAY_BACKGROUND);
        return sqDist(pixel, opaque(glyph)) < sqDist(pixel, tileRgb);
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

    // --- C3: the animated glyph grows with the angle -------------------------

    @Test
    public void classicWedgeGrowsWithAngleFromRingOnlyToFullDisc() {
        // C3 I1 / data-model Entity 1: the Classic wedge sweeps one
        // revolution per phase from 12 o'clock — glyph coverage must grow
        // monotonically from the bare track ring (angle 0) through the
        // three-quarter turn, and the completed sweep must fill the disc.
        Theme theme = new ClassicTheme();
        Color glyph = TrayIconRenderer.CLASSIC_GLYPH;
        long ring = glyphCoveredPixels(TrayIconRenderer.render(theme, TimerState.PAIRING, 0, 16), glyph);
        long quarter = glyphCoveredPixels(TrayIconRenderer.render(theme, TimerState.PAIRING, 90, 16), glyph);
        long half = glyphCoveredPixels(TrayIconRenderer.render(theme, TimerState.PAIRING, 180, 16), glyph);
        long almost = glyphCoveredPixels(TrayIconRenderer.render(theme, TimerState.PAIRING, 359, 16), glyph);
        assertTrue(ring > 0 && ring < quarter && quarter < half && half < almost,
                "Classic wedge coverage must grow with the angle (got "
                        + ring + "/" + quarter + "/" + half + "/" + almost + ")");

        BufferedImage full = TrayIconRenderer.render(theme, TimerState.PAIRING, 360, 16);
        assertTrue(glyphCoveredPixels(full, glyph) > half,
                "the full sweep must cover strictly more than the half turn");
        assertEquals(opaque(glyph), full.getRGB(8, 5),
                "angle 360 must fill the whole disc (interior pixel is exact glyph)");
    }

    @Test
    public void swissArcAndHandGrowWithAngle() {
        // C3: the Swiss guide ring stays in place while the live arc and the
        // hand sweep one revolution — coverage grows through 359°, and the
        // completed sweep puts glyph on all four cardinal points (arc + ring
        // + the hand back at 12 o'clock).
        Theme theme = new SwissTheme();
        Color glyph = TrayIconRenderer.SWISS_GLYPH;
        long ring = glyphCoveredPixels(TrayIconRenderer.render(theme, TimerState.PAIRING, 0, 16), glyph);
        long quarter = glyphCoveredPixels(TrayIconRenderer.render(theme, TimerState.PAIRING, 90, 16), glyph);
        long half = glyphCoveredPixels(TrayIconRenderer.render(theme, TimerState.PAIRING, 180, 16), glyph);
        long almost = glyphCoveredPixels(TrayIconRenderer.render(theme, TimerState.PAIRING, 359, 16), glyph);
        assertTrue(ring > 0 && ring < quarter && quarter < half && half < almost,
                "Swiss arc/hand coverage must grow with the angle (got "
                        + ring + "/" + quarter + "/" + half + "/" + almost + ")");

        BufferedImage full = TrayIconRenderer.render(theme, TimerState.PAIRING, 360, 16);
        assertTrue(glyphCoveredPixels(full, glyph) > half,
                "the full sweep must cover strictly more than the half turn");
        for (int[] cardinal : new int[][]{{8, 2}, {14, 8}, {8, 14}, {2, 8}}) {
            assertTrue(readsAsGlyph(full, glyph, cardinal[0], cardinal[1]),
                    "the completed sweep must reach the cardinal point ("
                            + cardinal[0] + "," + cardinal[1] + ")");
        }
    }

    // --- C4 I1: PAUSE is always pixel-different from PAIRING ------------------

    @Test
    public void pauseDiffersFromPairingAcrossThemesAnglesAndSizes() {
        // C4 I1: the two-bar badge must make PAUSE pixel-different from
        // PAIRING at every theme × angle × supported size — no angle may
        // hide the badge.
        Theme[] themes = {new ClassicTheme(), new SwissTheme()};
        double[] angles = {0, 90, 180, 359, 360};
        int[] sizes = {16, 20};
        for (Theme theme : themes) {
            for (double angle : angles) {
                for (int size : sizes) {
                    int[] pairing = pixels(TrayIconRenderer.render(theme, TimerState.PAIRING, angle, size));
                    int[] pause = pixels(TrayIconRenderer.render(theme, TimerState.PAUSE, angle, size));
                    assertFalse(Arrays.equals(pairing, pause),
                            "PAUSE must be pixel-different from PAIRING ("
                                    + theme.getClass().getSimpleName() + " @" + angle + "° " + size + "px)");
                }
            }
        }
    }

    @Test
    public void pauseBadgeLandsInTopRightCornerAtBothSupportedSizes() {
        // C4: the compact two-bar badge sits top-right on the tile backing.
        // Its geometry is size-relative, so its anchor pixels are fixed per
        // size — at 16 px the first bar's interior is (10, 3), at 20 px
        // (13, 4) — and both themes paint the bars in their own glyph color.
        for (double angle : new double[]{0, 137.5, 360}) {
            BufferedImage classic = TrayIconRenderer.render(new ClassicTheme(), TimerState.PAUSE, angle, 16);
            assertEquals(opaque(TrayIconRenderer.CLASSIC_GLYPH), classic.getRGB(10, 3),
                    "Classic badge bar must sit at (10,3) at 16px for angle " + angle);
            BufferedImage classic20 = TrayIconRenderer.render(new ClassicTheme(), TimerState.PAUSE, angle, 20);
            assertEquals(opaque(TrayIconRenderer.CLASSIC_GLYPH), classic20.getRGB(13, 4),
                    "Classic badge bar must sit at (13,4) at 20px for angle " + angle);
            BufferedImage swiss = TrayIconRenderer.render(new SwissTheme(), TimerState.PAUSE, angle, 16);
            assertEquals(opaque(TrayIconRenderer.SWISS_GLYPH), swiss.getRGB(10, 3),
                    "Swiss badge bar must sit at (10,3) at 16px for angle " + angle);
            BufferedImage swiss20 = TrayIconRenderer.render(new SwissTheme(), TimerState.PAUSE, angle, 20);
            assertEquals(opaque(TrayIconRenderer.SWISS_GLYPH), swiss20.getRGB(13, 4),
                    "Swiss badge bar must sit at (13,4) at 20px for angle " + angle);
        }
    }

    // --- C3 I1 / FR-005: legibility floor and proportion stability -----------

    @Test
    public void glyphStaysLegibleAtTheSixteenPixelFloor() {
        // FR-005 / C4 I2: at the smallest supported tray size the glyph must
        // be unambiguous — the half-turn puts exact glyph at the center in
        // both themes, and the 12 o'clock track/guide ring reads as glyph
        // even where the wedge/hand don't reach.
        BufferedImage classic = TrayIconRenderer.render(new ClassicTheme(), TimerState.PAIRING, 180, 16);
        BufferedImage swiss = TrayIconRenderer.render(new SwissTheme(), TimerState.PAIRING, 180, 16);
        assertEquals(opaque(TrayIconRenderer.CLASSIC_GLYPH), classic.getRGB(8, 8));
        assertEquals(opaque(TrayIconRenderer.SWISS_GLYPH), swiss.getRGB(8, 8));
        assertTrue(readsAsGlyph(classic, TrayIconRenderer.CLASSIC_GLYPH, 8, 2),
                "Classic 12 o'clock ring must read as glyph at 16px");
        assertTrue(readsAsGlyph(swiss, TrayIconRenderer.SWISS_GLYPH, 8, 2),
                "Swiss 12 o'clock ring must read as glyph at 16px");
    }

    @Test
    public void proportionsAreStableFromSixteenToTwentyPixels() {
        // C3 I1 scale invariance: rendering the same angle at 16 and 20 px
        // must keep the glyph's share of the tile nearly the same — the
        // ideal area ratio is (20/16)² ≈ 1.56. The generous [1.2, 2.0]
        // band absorbs antialiasing and the ≥1px stroke clamps while still
        // catching any geometry that fails to scale with the size.
        for (Theme theme : new Theme[]{new ClassicTheme(), new SwissTheme()}) {
            Color glyph = theme instanceof SwissTheme
                    ? TrayIconRenderer.SWISS_GLYPH : TrayIconRenderer.CLASSIC_GLYPH;
            for (int angle : new int[]{0, 90, 180}) {
                long small = glyphCoveredPixels(
                        TrayIconRenderer.render(theme, TimerState.PAIRING, angle, 16), glyph);
                long large = glyphCoveredPixels(
                        TrayIconRenderer.render(theme, TimerState.PAIRING, angle, 20), glyph);
                double ratio = (double) large / small;
                assertTrue(ratio >= 1.2 && ratio <= 2.0,
                        theme.getClass().getSimpleName() + " @" + angle
                                + " must keep proportions from 16px to 20px (ratio "
                                + String.format("%.3f", ratio) + " vs ideal 1.5625)");
            }
        }
    }

    // --- C6: purity at nonzero angles -----------------------------------------

    @Test
    public void renderingRemainsPureAtNonzeroAngles() {
        // C6: the renderer holds no animation state — it mirrors the angle
        // handed in, so repeated calls at nonzero angles must be pixel-
        // identical, and the tile background must stay opaque (C4 I2) at
        // every angle.
        double[] angles = {0.5, 45.5, 137.5, 270, 359.9};
        for (Theme theme : new Theme[]{new ClassicTheme(), new SwissTheme()}) {
            for (TimerState state : new TimerState[]{TimerState.PAIRING, TimerState.PAUSE}) {
                for (double angle : angles) {
                    BufferedImage first = TrayIconRenderer.render(theme, state, angle, 16);
                    BufferedImage second = TrayIconRenderer.render(theme, state, angle, 16);
                    assertArrayEquals(pixels(first), pixels(second),
                            "render must stay a pure function at angle " + angle + " (" + state + ")");
                    for (int[] corner : new int[][]{{0, 0}, {15, 0}, {0, 15}, {15, 15}}) {
                        assertEquals(opaque(TrayIconRenderer.TRAY_BACKGROUND),
                                first.getRGB(corner[0], corner[1]),
                                "corner must stay the opaque tile at angle " + angle);
                    }
                }
            }
        }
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
        // Angle 180 puts the center pixel deep inside the glyph for both
        // presentations (Classic: filled wedge half; Swiss: hand at the
        // center) — an exact-color assertion the antialiased edges can't
        // blur. The null theme must carry the default (Classic) glyph.
        BufferedImage image = TrayIconRenderer.render(null, TimerState.PAIRING, 180, 16);
        assertNotNull(image);
        assertEquals(opaque(TrayIconRenderer.CLASSIC_GLYPH), image.getRGB(8, 8));
    }

    @Test
    public void classicThemeRendersWithTheClassicGlyph() {
        BufferedImage image = TrayIconRenderer.render(new ClassicTheme(), TimerState.PAIRING, 180, 16);
        assertEquals(opaque(TrayIconRenderer.CLASSIC_GLYPH), image.getRGB(8, 8));
    }

    @Test
    public void swissThemeRendersWithTheSwissGlyph() {
        BufferedImage image = TrayIconRenderer.render(new SwissTheme(), TimerState.PAIRING, 180, 16);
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