package de.itoast.pairingtimer.theme;

import de.itoast.pairingtimer.AngleTimer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.BufferedImageOp;
import java.awt.image.ImageObserver;
import java.awt.image.RenderedImage;
import java.awt.image.renderable.RenderableImage;
import java.text.AttributedCharacterIterator;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

/**
 * T020: the bundled Swiss sprite ships with the jar and renders in every
 * state and every supported aspect; a missing/corrupt asset makes the theme
 * unavailable so the catalog resolves Classic instead (FR-005, FR-006,
 * FR-010, FR-011, SC-002, C6). Follows the fake-Graphics2D pattern of
 * {@code TimerPanelTest}; headless-safe (Constitution IV).
 *
 * <p>003 T005 extends the recorded sequence with the single live hand
 * (data-model DM1: exactly one shadow-fill + one hand-fill per frame, CS1)
 * and pins the read-only timer contract (CS2). 003 T006 adds real
 * {@code BufferedImage} pixel probes proving the DM1 angle mapping
 * headlessly (CS2, CS3, quickstart Q3). 003 T008 adds the US2 legibility
 * probes: WCAG contrast against the light dial at the smallest supported
 * size and resize alignment across square/wide/tall bounds (CS6, SC-004).</p>
 */
public class SwissThemeTest extends Graphics2D {
    private StringBuilder paintingResult = new StringBuilder("");
    private SwissTheme swiss;

    @BeforeEach
    public void setUp() {
        swiss = new SwissTheme();
    }

    @Test
    public void bundledSpriteIsAvailable() {
        assertTrue(swiss.isAvailable(), "the watch sprite must ship inside the jar (C7)");
        assertNotNull(SwissTheme.loadSprite());
    }

    @Test
    public void rendersIdleAndCountdownInSquareWideAndTallBounds() {
        // 400x400 is the minimum window (SC-002); wide and tall must stay centered
        Rectangle[] boundsSet = {
                new Rectangle(0, 0, 400, 400),
                new Rectangle(0, 0, 800, 400),
                new Rectangle(0, 0, 400, 800)};
        // The squares these bounds produce (002 T019 geometry: min side minus
        // the 10px margin, centered); the sprite lines pin them.
        Rectangle[] squareSet = {
                new Rectangle(10, 5, 390, 390),
                new Rectangle(210, 5, 390, 390),
                new Rectangle(5, 210, 390, 390)};

        AngleTimer idle = timer(0.0);
        AngleTimer counting = timer(270.0);

        StringBuilder expected = new StringBuilder();
        for (int i = 0; i < boundsSet.length; i++) {
            // idle: angle 0, no readout
            swiss.draw(this, idle, boundsSet[i], "");
            // pairing countdown at 3/4: green, 270 deg sweep, readout present
            swiss.draw(this, counting, boundsSet[i], "30s");

            // Each draw: background fill, scaled sprite, the single DM1 hand
            // (shadow fill + hand fill + ridge), ring guide track, timer
            // color, live arc, then the engraved readout (two text passes).
            // Geometry is normalized (radius rounded, hand coordinates
            // derived from the square per DM1, text without coordinates) so
            // the expectation is platform-font independent.
            appendFrame(expected, boundsSet[i], squareSet[i], 0.0, "");
            appendFrame(expected, boundsSet[i], squareSet[i], 270.0, "30s");
        }
        assertEquals(expected.toString(), paintingResult.toString());

        // CS2 (read-only): each timer served three frames reading getAngle
        // twice (hand + live arc) and the warning color once.
        // verifyNoMoreInteractions fails on ANY other interaction — so
        // start/cancel/resume (and anything else) were never touched: the
        // theme never mutates the timer (002 D1 purity).
        verify(idle, times(6)).getAngle();
        verify(idle, times(3)).determineColorAccordingToRemainingTime(any(Graphics2D.class));
        verifyNoMoreInteractions(idle);
        verify(counting, times(6)).getAngle();
        verify(counting, times(3)).determineColorAccordingToRemainingTime(any(Graphics2D.class));
        verifyNoMoreInteractions(counting);
    }

    /**
     * One frame's expected draw sequence. Coordinates are computed from the
     * square geometry per 003 data-model DM1; radii are rounded and text is
     * logged without coordinates so the expectation stays platform-font
     * independent (002 T020 pattern).
     */
    private static void appendFrame(StringBuilder expected, Rectangle bounds, Rectangle square,
                                    double angle, String readout) {
        double r = square.width * 0.3535;   // ring radius on the bezel (002 T019)
        expected.append("color:64,64,64,255\n")                       // darkGray background (D6 layer 1)
                .append("fillRect:").append(bounds.x).append(",").append(bounds.y)
                .append(",").append(bounds.width).append(",").append(bounds.height).append("\n")
                .append("sprite:").append(square.x).append(",").append(square.y)
                .append(",").append(square.x + square.width).append(",")
                .append(square.y + square.height).append("\n");
        appendHand(expected, angle, square);                          // 003 DM1: exactly one hand per frame (CS1)
        expected.append("color:0,0,0,70\n")                           // ring guide track
                .append("draw:ellipse:").append(Math.round(r)).append("\n")
                .append("color:0,221,132,255\n")                      // timer warning color (C3)
                .append("draw:arc:").append(Math.round(r))
                .append(",start=90.0,extent=").append(-angle).append("\n");
        if (!readout.isEmpty()) {
            expected.append("color:255,255,255,150\n")                // engraved light offset pass
                    .append("text:").append(readout).append("\n")     // readout in the clear lower dial (FR-006)
                    .append("color:34,35,40,255\n")
                    .append("text:").append(readout).append("\n");
        }
    }

    /**
     * The DM1 hand events for one frame — shadow fill, hand fill, ridge
     * draw — with the kite vertices computed from the square geometry
     * exactly per data-model DM1 (tapered dauphine, Java2D degrees =
     * angle - 90, light from upper-left). Exactly one shadow-fill and one
     * hand-fill per frame (FR-001, CS1).
     */
    private static void appendHand(StringBuilder expected, double angle, Rectangle square) {
        double side = square.width;
        double cx = square.getCenterX();
        double cy = square.getCenterY();
        double theta = Math.toRadians(angle - 90);   // DM1: rest at 12 o'clock, clockwise sweep
        double ux = Math.cos(theta);
        double uy = Math.sin(theta);
        double vx = -uy;                             // width-wise unit vector
        double vy = ux;
        double tipR = side * 0.28;                   // inside the printed minute track (DM1)
        double shoulderR = tipR * 0.28;
        double heelR = side * 0.0156;
        double halfW = side * 0.0145;
        double heelHalfW = halfW * 0.55;
        double off = side * 0.007;                   // shadow offset (light from upper-left)

        double[] px = {cx + ux * tipR,
                cx + ux * shoulderR + vx * halfW,
                cx - ux * heelR + vx * heelHalfW,
                cx - ux * heelR - vx * heelHalfW,
                cx + ux * shoulderR - vx * halfW};
        double[] py = {cy + uy * tipR,
                cy + uy * shoulderR + vy * halfW,
                cy - uy * heelR + vy * heelHalfW,
                cy - uy * heelR - vy * heelHalfW,
                cy + uy * shoulderR - vy * halfW};
        double minX = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        for (int i = 0; i < px.length; i++) {
            minX = Math.min(minX, px[i]);
            maxX = Math.max(maxX, px[i]);
            minY = Math.min(minY, py[i]);
            maxY = Math.max(maxY, py[i]);
        }
        double w = maxX - minX;
        double h = maxY - minY;

        expected.append("color:0,0,0,70\n")                          // offset shadow
                .append("fill:").append(Math.round(minX + off)).append(",")
                .append(Math.round(minY + off)).append(",")
                .append(Math.round(w)).append("x").append(Math.round(h)).append("\n")
                .append("color:24,42,100,255\n")                     // the hand: constant blued steel (DM1)
                .append("fill:").append(Math.round(minX)).append(",")
                .append(Math.round(minY)).append(",")
                .append(Math.round(w)).append("x").append(Math.round(h)).append("\n")
                .append("color:255,255,255,200\n")                   // lighter facet edge (ridge highlight)
                .append("draw:line:").append(Math.round(cx + ux * tipR * 0.92)).append(",")
                .append(Math.round(cy + uy * tipR * 0.92)).append(",")
                .append(Math.round(cx - ux * side * 0.01)).append(",")
                .append(Math.round(cy - uy * side * 0.01)).append("\n");
    }

    @Test
    public void rendersIntoARealHeadlessBufferedImage() {
        // exercises the real pipeline: bicubic sprite scaling, stroke, text
        for (Rectangle bounds : new Rectangle[]{new Rectangle(0, 0, 400, 400),
                new Rectangle(0, 0, 800, 400), new Rectangle(0, 0, 400, 800)}) {
            BufferedImage image = new BufferedImage(bounds.width, bounds.height,
                    BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            try {
                swiss.draw(g, timer(270.0), bounds, "1m30s");
            } finally {
                g.dispose();
            }
            // the watch must actually appear: sample the dial centre and the
            // background corner — both must be painted and differ from each other
            int centre = image.getRGB(bounds.width / 2, bounds.height / 2);
            int corner = image.getRGB(2, 2);
            assertNotEquals(0xFF404040, centre, "sprite must cover the dial centre");
            assertEquals(0xFF404040, corner, "corner stays the darkGray panel background");
        }
    }

    /**
     * 003 T006 (quickstart Q3): headless {@code BufferedImage} pixel probes
     * proving the DM1 angle mapping on a real render — not just the recorded
     * draw sequence. At angle 0 the hand pixels sit on the vertical axis
     * above the pivot (12 o'clock, FR-004) while the symmetric pixels below
     * show pure dial; at 90/270 the hand lies right/left of the pivot; at a
     * mid-countdown diagonal it appears along the expected ray; a full
     * revolution (360) is pixel-identical to the rest position (CS3 — the
     * session reset shows no visible jump). The probe render also pins CS2:
     * the timer is read, never mutated.
     */
    @Test
    public void handPixelProbeProvesTheAngleMappingHeadlessly() {
        // 400x400 bounds -> square (10,5,390,390), pivot (205,200),
        // tipR = 0.28 * 390 (002 T019 geometry + 003 DM1).
        Rectangle square = new Rectangle(10, 5, 390, 390);

        AngleTimer idleTimer = timer(0.0);
        BufferedImage idle = renderOnRealImage(idleTimer);
        BufferedImage threeOClock = renderOnRealImage(timer(90.0));
        BufferedImage nineOClock = renderOnRealImage(timer(270.0));
        BufferedImage midCountdown = renderOnRealImage(timer(45.0));
        BufferedImage fullTurn = renderOnRealImage(timer(360.0));

        // FR-004 / CS3 rest: at angle 0 the single hand rests at 12 o'clock —
        // blued-steel hand pixels on the vertical axis above the pivot.
        assertHandOnRay(idle, square, 0.0, "angle 0 (12 o'clock)");

        // FR-004: the symmetric pixels below the pivot show pure dial, not
        // hand — and are identical to the same world pixels in the angle-90
        // render, where the hand points elsewhere (proves they are dial).
        for (double f : new double[]{0.40, 0.55, 0.70}) {
            int belowIdle = pixelBelowPivot(idle, square, f);
            assertTrue(bluedSteelDistance(belowIdle) > 120,
                    "below the pivot at angle 0 must show dial, not hand (f=" + f
                            + ") but was " + Integer.toHexString(belowIdle));
            assertEquals(belowIdle, pixelBelowPivot(threeOClock, square, f),
                    "pixels below the pivot must be pure dial at both angles (f=" + f + ")");
        }

        // 3 o'clock / 9 o'clock: the hand lies right / left of the pivot,
        // and the opposite ray still shows dial.
        assertHandOnRay(threeOClock, square, 90.0, "angle 90 (3 o'clock)");
        assertDialOnRay(threeOClock, square, 270.0, "opposite ray at angle 90");
        assertHandOnRay(nineOClock, square, 270.0, "angle 270 (9 o'clock)");
        assertDialOnRay(nineOClock, square, 90.0, "opposite ray at angle 270");

        // Mid-countdown (diagonal): the hand appears along the expected ray.
        assertHandOnRay(midCountdown, square, 45.0, "mid-countdown angle 45");
        assertDialOnRay(midCountdown, square, 225.0, "opposite ray at angle 45");

        // CS3: one full revolution lands pixel-identically on the rest
        // position — 360 -> 0 reset shows no visible jump.
        for (double f : new double[]{0.40, 0.55}) {
            for (double d : new double[]{-2, 0, 2}) {
                assertEquals(pixel(fullTurn, square, 0.0, f, d),
                        pixel(idle, square, 0.0, f, d),
                        "360 deg must equal the 0 deg rest position (f=" + f + ", d=" + d + ")");
            }
        }

        // CS2: the pixel probe never mutates the timer — only the two
        // expected reads (hand angle + live-arc extent) and the warning color.
        verify(idleTimer, times(2)).getAngle();
        verify(idleTimer).determineColorAccordingToRemainingTime(any(Graphics2D.class));
        verifyNoMoreInteractions(idleTimer);
    }

    /** Renders the Swiss theme at the smallest supported window (Constitution IV). */
    private BufferedImage renderOnRealImage(AngleTimer timer) {
        return renderOnRealImage(timer, new Rectangle(0, 0, 400, 400));
    }

    /** Renders the Swiss theme onto a real headless BufferedImage (Constitution IV). */
    private BufferedImage renderOnRealImage(AngleTimer timer, Rectangle bounds) {
        BufferedImage image = new BufferedImage(bounds.width, bounds.height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            swiss.draw(g, timer, bounds, "");
        } finally {
            g.dispose();
        }
        return image;
    }

    /**
     * Samples the hand ray per DM1: fraction {@code f} of tipR from the
     * pivot along the hand direction, {@code d} pixels across the axis.
     * Negative f samples the opposite ray behind the pivot.
     */
    private static int pixel(BufferedImage image, Rectangle square, double angle, double f, double d) {
        double theta = Math.toRadians(angle - 90);
        double tipR = square.width * 0.28;
        return image.getRGB(
                (int) Math.round(square.getCenterX() + f * tipR * Math.cos(theta) - d * Math.sin(theta)),
                (int) Math.round(square.getCenterY() + f * tipR * Math.sin(theta) + d * Math.cos(theta)));
    }

    /** Samples directly below the pivot — a world point independent of the hand direction. */
    private static int pixelBelowPivot(BufferedImage image, Rectangle square, double f) {
        return image.getRGB((int) Math.round(square.getCenterX()),
                (int) Math.round(square.getCenterY() + f * square.width * 0.28));
    }

    /**
     * Asserts blued-steel hand pixels along the ray at f = 0.40/0.55,
     * d = ±2 — inside the kite at every probed angle (the hand narrows
     * towards its tip, so the samples stay mid-span).
     */
    private static void assertHandOnRay(BufferedImage image, Rectangle square, double angle, String what) {
        for (double f : new double[]{0.40, 0.55}) {
            for (double d : new double[]{-2, 2}) {
                int rgb = pixel(image, square, angle, f, d);
                assertTrue(bluedSteelDistance(rgb) <= 48,
                        what + ": expected blued steel (24,42,100) at f=" + f + ", d=" + d
                                + " but was " + Integer.toHexString(rgb));
            }
        }
    }

    /** Asserts dial pixels (no hand) along the ray at f = 0.40/0.55/0.70 on the axis. */
    private static void assertDialOnRay(BufferedImage image, Rectangle square, double angle, String what) {
        for (double f : new double[]{0.40, 0.55, 0.70}) {
            int rgb = pixel(image, square, angle, f, 0);
            assertTrue(bluedSteelDistance(rgb) > 120,
                    what + ": expected dial pixels at f=" + f
                            + " but found hand blue " + Integer.toHexString(rgb));
        }
    }

    /** Channel-sum distance from the DM1 blued-steel hand color (24,42,100). */
    private static int bluedSteelDistance(int rgb) {
        return Math.abs(((rgb >> 16) & 255) - 24)
                + Math.abs(((rgb >> 8) & 255) - 42)
                + Math.abs((rgb & 255) - 100);
    }

    /**
     * 003 T008a (FR-005, SC-004, CS6): legibility at the smallest supported
     * window size (400x400 — {@code TimerFrame.setMinimumSize}). Along the
     * hand ray at every 45 degrees, the hand pixels must contrast clearly
     * with the adjacent light-dial pixels: WCAG 2.1 relative-luminance
     * ratio >= 4.5:1 (AA). Measured minimum is 4.67:1 at the darkest
     * sunray facet (angle 90, f=0.40, d=-2), so the gate carries the real
     * margin; the dial guard below proves each comparison is against the
     * light dial, never against the hand, its shadow, or a dial element.
     */
    @Test
    public void handContrastsClearlyWithTheLightDialAtSmallestSize() {
        // 400x400 -> square (10,5,390,390), pivot (205,200),
        // tipR = 0.28 * 390; f <= 0.55 keeps the samples inside the kite
        // (it narrows towards the tip — same rationale as assertHandOnRay).
        Rectangle square = new Rectangle(10, 5, 390, 390);
        double globalMin = Double.MAX_VALUE;
        String worstAt = "";
        for (double angle : new double[]{0, 45, 90, 135, 180, 225, 270, 315}) {
            BufferedImage image = renderOnRealImage(timer(angle));
            for (double f : new double[]{0.40, 0.55}) {
                for (double d : new double[]{-2, 2}) {
                    int hand = pixel(image, square, angle, f, d);
                    assertTrue(bluedSteelDistance(hand) <= 48,
                            "hand must be blued steel at angle " + angle + ", f=" + f
                                    + ", d=" + d + " but was " + Integer.toHexString(hand));
                    // adjacent reference on the same side, 12px off the axis
                    int dial = pixel(image, square, angle, f, 6 * d);
                    assertTrue(bluedSteelDistance(dial) > 120,
                            "contrast reference must be light dial at angle " + angle
                                    + ", f=" + f + ", d=" + (6 * d)
                                    + " but was " + Integer.toHexString(dial));
                    double ratio = wcagContrast(hand, dial);
                    if (ratio < globalMin) {
                        globalMin = ratio;
                        worstAt = "angle " + angle + ", f=" + f + ", d=" + d;
                    }
                }
            }
        }
        assertTrue(globalMin >= 4.5,
                "WCAG AA contrast 4.5:1 required against the light dial (SC-004), worst was "
                        + globalMin + " at " + worstAt);
    }

    /**
     * 003 T008b (FR-005, US2 acceptance 3, CS6): resize alignment. Square,
     * wide (800x400) and tall (400x800) bounds all produce the same 390px
     * centered square, so a 241x241 window around each dial center — large
     * enough to contain the whole hand (tip radius 0.28*390 = 109.2 < 120) —
     * must be pixel-identical across shapes. That identity proves the hand
     * pivot coincides with the dial center at every window shape; the ray
     * assertions then prove the hand still lies on the expected ray in wide
     * and tall, sampled through each shape's own square center.
     */
    @Test
    public void resizeKeepsHandPivotedOnTheDialCenterAndOnRay() {
        Rectangle[] boundsSet = {new Rectangle(0, 0, 400, 400), new Rectangle(0, 0, 800, 400),
                new Rectangle(0, 0, 400, 800)};
        Rectangle[] squareSet = {new Rectangle(10, 5, 390, 390), new Rectangle(210, 5, 390, 390),
                new Rectangle(5, 210, 390, 390)};
        int radius = 120; // window half-width: contains the whole hand

        for (double angle : new double[]{0, 90, 135, 270}) {
            BufferedImage[] images = new BufferedImage[boundsSet.length];
            for (int i = 0; i < boundsSet.length; i++) {
                images[i] = renderOnRealImage(timer(angle), boundsSet[i]);
            }
            int mismatches = 0;
            int[] firstMismatch = null; // {dx, dy, square, wide, tall}
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    int pSquare = images[0].getRGB(
                            (int) squareSet[0].getCenterX() + dx, (int) squareSet[0].getCenterY() + dy);
                    int pWide = images[1].getRGB(
                            (int) squareSet[1].getCenterX() + dx, (int) squareSet[1].getCenterY() + dy);
                    int pTall = images[2].getRGB(
                            (int) squareSet[2].getCenterX() + dx, (int) squareSet[2].getCenterY() + dy);
                    if (pSquare != pWide || pSquare != pTall) {
                        mismatches++;
                        if (firstMismatch == null) {
                            firstMismatch = new int[]{dx, dy, pSquare, pWide, pTall};
                        }
                    }
                }
            }
            assertEquals(0, mismatches,
                    "the 241x241 window around the dial center must be pixel-identical across "
                            + "square/wide/tall at angle " + angle
                            + (firstMismatch == null ? ""
                                    : " — first mismatch at dx=" + firstMismatch[0] + ", dy=" + firstMismatch[1]
                                    + ": square=" + Integer.toHexString(firstMismatch[2])
                                    + ", wide=" + Integer.toHexString(firstMismatch[3])
                                    + ", tall=" + Integer.toHexString(firstMismatch[4])));
        }

        // The hand stays on the expected ray in wide/tall too (CS6: centered,
        // scaled, aligned at every window aspect).
        assertHandOnRay(renderOnRealImage(timer(90.0), new Rectangle(0, 0, 800, 400)),
                new Rectangle(210, 5, 390, 390), 90.0, "wide 800x400 at angle 90");
        assertHandOnRay(renderOnRealImage(timer(90.0), new Rectangle(0, 0, 400, 800)),
                new Rectangle(5, 210, 390, 390), 90.0, "tall 400x800 at angle 90");
    }

    /** WCAG 2.1 relative-luminance contrast ratio between two rendered pixels (T008a). */
    private static double wcagContrast(int rgbA, int rgbB) {
        double luminanceA = relativeLuminance(rgbA);
        double luminanceB = relativeLuminance(rgbB);
        double lighter = Math.max(luminanceA, luminanceB);
        double darker = Math.min(luminanceA, luminanceB);
        return (lighter + 0.05) / (darker + 0.05);
    }

    /** WCAG 2.1 relative luminance of a rendered pixel (T008a). */
    private static double relativeLuminance(int rgb) {
        return 0.2126 * wcagChannelLuminance((rgb >> 16) & 255)
                + 0.7152 * wcagChannelLuminance((rgb >> 8) & 255)
                + 0.0722 * wcagChannelLuminance(rgb & 255);
    }

    /** WCAG 2.1 linearization of one 8-bit channel (T008a). */
    private static double wcagChannelLuminance(int channel8Bit) {
        double c = channel8Bit / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    @Test
    public void renderingNeverThrowsForAnyReadoutOrBounds() {
        AngleTimer timer = timer(123.0);
        String[] texts = {"", "5s", "59s", "1m", "1m30s", "1h0m1s", null};
        Rectangle[] boundsSet = {new Rectangle(0, 0, 400, 400), new Rectangle(-5, -5, 1, 1),
                new Rectangle(0, 0, 1920, 1080), new Rectangle(0, 0, 100, 900)};
        for (Rectangle bounds : boundsSet) {
            for (String text : texts) {
                assertDoesNotThrow(() -> swiss.draw(this, timer, bounds, text));
            }
        }
    }

    @Test
    public void missingSpriteMakesSwissUnavailableAndClassicTakesOver() {
        // C6 / FR-010: unreadable asset -> unavailable -> catalog falls back
        assertFalse(ThemeTestSupport.catalogWithUnavailableSwiss().isSwissAvailable());
        assertInstanceOf(ClassicTheme.class,
                ThemeTestSupport.catalogWithUnavailableSwiss().resolve(ThemeId.SWISS));

        // resolve never returns null and never throws for any id (C6)
        ThemeCatalog catalog = new ThemeCatalog();
        assertInstanceOf(ClassicTheme.class, catalog.resolve(ThemeId.CLASSIC));
        assertInstanceOf(Theme.class, catalog.resolve(ThemeId.SWISS));
        assertInstanceOf(Theme.class, catalog.resolve(null));
    }

    /** Read-only AngleTimer stub: fixed angle, green warning color. */
    private AngleTimer timer(double angle) {
        AngleTimer timer = mock(AngleTimer.class);
        given(timer.getAngle()).willReturn(angle);
        doAnswer(invocation -> {
            ((Graphics2D) invocation.getArgument(0)).setColor(new Color(0, 221, 132));
            return null;
        }).when(timer).determineColorAccordingToRemainingTime(any(Graphics2D.class));
        return timer;
    }

    @Override
    public void draw(Shape s) {
        if (s instanceof Arc2D) {
            Arc2D a = (Arc2D) s;
            paintingResult.append("draw:arc:").append(Math.round(a.getWidth() / 2))
                    .append(",start=").append(a.getAngleStart())
                    .append(",extent=").append(a.getAngleExtent()).append("\n");
        } else if (s instanceof Ellipse2D) {
            paintingResult.append("draw:ellipse:").append(Math.round(((Ellipse2D) s).getWidth() / 2)).append("\n");
        } else if (s instanceof Line2D) {
            // 003 DM1: the hand's ridge highlight along its axis
            Line2D l = (Line2D) s;
            paintingResult.append("draw:line:").append(Math.round(l.getX1())).append(",")
                    .append(Math.round(l.getY1())).append(",")
                    .append(Math.round(l.getX2())).append(",")
                    .append(Math.round(l.getY2())).append("\n");
        }
    }

    @Override
    public boolean drawImage(Image img, AffineTransform xform, ImageObserver obs) {
        return false;
    }

    @Override
    public void drawImage(BufferedImage img, BufferedImageOp op, int x, int y) {

    }

    @Override
    public void drawRenderedImage(RenderedImage img, AffineTransform xform) {

    }

    @Override
    public void drawRenderableImage(RenderableImage img, AffineTransform xform) {

    }

    @Override
    public void drawString(String str, int x, int y) {
        // text only: coordinates depend on platform font metrics
        paintingResult.append("text:").append(str).append("\n");
    }

    @Override
    public void drawString(String str, float x, float y) {

    }

    @Override
    public void drawString(AttributedCharacterIterator iterator, int x, int y) {

    }

    @Override
    public boolean drawImage(Image img, int x, int y, ImageObserver observer) {
        return false;
    }

    @Override
    public boolean drawImage(Image img, int x, int y, int width, int height, ImageObserver observer) {
        paintingResult.append("sprite:").append(x).append(",").append(y)
                .append(",").append(x + width).append(",").append(y + height).append("\n");
        return true;
    }

    @Override
    public boolean drawImage(Image img, int x, int y, Color bgcolor, ImageObserver observer) {
        return false;
    }

    @Override
    public boolean drawImage(Image img, int x, int y, int width, int height, Color bgcolor, ImageObserver observer) {
        return false;
    }

    @Override
    public boolean drawImage(Image img, int dx1, int dy1, int dx2, int dy2, int sx1, int sy1, int sx2, int sy2, ImageObserver observer) {
        return false;
    }

    @Override
    public boolean drawImage(Image img, int dx1, int dy1, int dx2, int dy2, int sx1, int sy1, int sx2, int sy2, Color bgcolor, ImageObserver observer) {
        return false;
    }

    @Override
    public void dispose() {

    }

    @Override
    public void drawString(AttributedCharacterIterator iterator, float x, float y) {

    }

    @Override
    public void drawGlyphVector(GlyphVector g, float x, float y) {

    }

    @Override
    public void fill(Shape s) {
        if (s instanceof Arc2D) {
            Arc2D a = (Arc2D) s;
            this.paintingResult.append("Start angle: ");
            this.paintingResult.append(a.getAngleStart());
            this.paintingResult.append("\n");
            this.paintingResult.append("End angle: ");
            this.paintingResult.append(a.getAngleExtent());
            this.paintingResult.append("\n");
        } else {
            // 003 DM1/CS1: the hand and its offset shadow are the only
            // filled shapes — log their bounds so the sequence proves
            // exactly one shadow-fill + one hand-fill per frame.
            Rectangle2D b = s.getBounds2D();
            this.paintingResult.append("fill:").append(Math.round(b.getX())).append(",")
                    .append(Math.round(b.getY())).append(",")
                    .append(Math.round(b.getWidth())).append("x")
                    .append(Math.round(b.getHeight())).append("\n");
        }
    }

    @Override
    public boolean hit(Rectangle rect, Shape s, boolean onStroke) {
        return false;
    }

    @Override
    public GraphicsConfiguration getDeviceConfiguration() {
        return null;
    }

    @Override
    public void setComposite(Composite comp) {

    }

    @Override
    public void setPaint(Paint paint) {

    }

    @Override
    public void setStroke(Stroke s) {

    }

    @Override
    public void setRenderingHint(RenderingHints.Key hintKey, Object hintValue) {

    }

    @Override
    public Object getRenderingHint(RenderingHints.Key hintKey) {
        return null;
    }

    @Override
    public void setRenderingHints(Map<?, ?> hints) {

    }

    @Override
    public void addRenderingHints(Map<?, ?> hints) {

    }

    @Override
    public RenderingHints getRenderingHints() {
        return null;
    }

    @Override
    public Graphics create() {
        return this;
    }

    @Override
    public void translate(int x, int y) {

    }

    @Override
    public Color getColor() {
        return null;
    }

    @Override
    public void setColor(Color c) {
        paintingResult.append("color:").append(c.getRed()).append(",").append(c.getGreen())
                .append(",").append(c.getBlue()).append(",").append(c.getAlpha()).append("\n");
    }

    @Override
    public void setPaintMode() {

    }

    @Override
    public void setXORMode(Color c1) {

    }

    @Override
    public Font getFont() {
        return null;
    }

    @Override
    public void setFont(Font font) {

    }

    @Override
    public FontMetrics getFontMetrics(Font f) {
        return f == null ? null : Toolkit.getDefaultToolkit().getFontMetrics(f);
    }

    @Override
    public Rectangle getClipBounds() {
        return null;
    }

    @Override
    public void clipRect(int x, int y, int width, int height) {

    }

    @Override
    public void setClip(int x, int y, int width, int height) {

    }

    @Override
    public Shape getClip() {
        return null;
    }

    @Override
    public void setClip(Shape clip) {

    }

    @Override
    public void copyArea(int x, int y, int width, int height, int dx, int dy) {

    }

    @Override
    public void drawLine(int x1, int y1, int x2, int y2) {

    }

    @Override
    public void fillRect(int x, int y, int width, int height) {
        paintingResult.append("fillRect:").append(x).append(",").append(y)
                .append(",").append(width).append(",").append(height).append("\n");
    }

    @Override
    public void clearRect(int x, int y, int width, int height) {

    }

    @Override
    public void drawRoundRect(int x, int y, int width, int height, int arcWidth, int arcHeight) {

    }

    @Override
    public void fillRoundRect(int x, int y, int width, int height, int arcWidth, int arcHeight) {

    }

    @Override
    public void drawOval(int x, int y, int width, int height) {

    }

    @Override
    public void fillOval(int x, int y, int width, int height) {

    }

    @Override
    public void drawArc(int x, int y, int width, int height, int startAngle, int arcAngle) {

    }

    @Override
    public void fillArc(int x, int y, int width, int height, int startAngle, int arcAngle) {

    }

    @Override
    public void drawPolyline(int[] xPoints, int[] yPoints, int nPoints) {

    }

    @Override
    public void drawPolygon(int[] xPoints, int[] yPoints, int nPoints) {

    }

    @Override
    public void fillPolygon(int[] xPoints, int[] yPoints, int nPoints) {

    }

    @Override
    public void translate(double tx, double ty) {

    }

    @Override
    public void rotate(double theta) {

    }

    @Override
    public void rotate(double theta, double x, double y) {

    }

    @Override
    public void scale(double sx, double sy) {

    }

    @Override
    public void shear(double shx, double shy) {

    }

    @Override
    public void transform(AffineTransform Tx) {

    }

    @Override
    public void setTransform(AffineTransform Tx) {

    }

    @Override
    public AffineTransform getTransform() {
        return null;
    }

    @Override
    public Paint getPaint() {
        return null;
    }

    @Override
    public Composite getComposite() {
        return null;
    }

    @Override
    public void setBackground(Color color) {

    }

    @Override
    public Color getBackground() {
        return null;
    }

    @Override
    public Stroke getStroke() {
        return null;
    }

    @Override
    public void clip(Shape s) {

    }

    @Override
    public FontRenderContext getFontRenderContext() {
        return null;
    }
}
