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
 * and pins the read-only timer contract (CS2).</p>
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
