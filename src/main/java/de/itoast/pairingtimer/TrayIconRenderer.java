package de.itoast.pairingtimer;

import de.itoast.pairingtimer.theme.ClassicTheme;
import de.itoast.pairingtimer.theme.SwissTheme;
import de.itoast.pairingtimer.theme.Theme;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

/**
 * The dedicated, procedural tray-icon renderer (007 contract C4, research
 * R2): renders one {@link TimerState} glyph into an offscreen
 * {@link BufferedImage} of exactly {@code size × size} pixels with a
 * transparent ARGB background.
 *
 * <p>The renderer is independent from the {@link Theme} implementations —
 * they draw the full dial for the panel bounds and are never reused for the
 * icon (R2). It mirrors the {@code Theme.draw(Graphics2D, ...)} seam shape
 * only, so icon rendering stays a pure function: identical inputs produce
 * pixel-identical output, and it runs headlessly (no {@code Toolkit}, no
 * {@code SystemTray}, no display — Constitution IV).</p>
 *
 * <p><b>Opaque dark tile</b> (C4 I2, platform note): the image fills its
 * whole area with an opaque {@link #TRAY_BACKGROUND} tile and draws the glyph
 * in a <em>lightened</em> variant of the theme accent. Transparency cannot be
 * relied on for XEmbed tray hosts: the JDK's icon canvas fills itself with an
 * opaque background before compositing the image, and the host enforces a
 * fixed square slot — so an explicit dark tile is the deterministic
 * light/dark mechanism (FR-004), and the lightened glyphs keep a WCAG contrast
 * of at least 4.5:1 against it.</p>
 *
 * <p><b>Theme awareness</b> (C4): {@link Theme} exposes no accent accessor
 * and must not be modified (C6 I4, R2), so the glyph color is derived through
 * a closed mapping onto the two bundled themes, lightened from each theme's
 * signature color:</p>
 * <ul>
 *   <li>{@link ClassicTheme} → the pie's normal color ({@link Color#gray},
 *       the {@code PiePainter} / {@code determineColorAccordingToRemainingTime}
 *       resting color) lightened to {@link #CLASSIC_GLYPH}
 *       (light gray);</li>
 *   <li>{@link SwissTheme} → the dauphine hand's dark blued steel
 *       ({@code new Color(24, 42, 100)}, {@code SwissTheme.drawHand})
 *       lightened to {@link #SWISS_GLYPH} (light steel blue);</li>
 *   <li>{@code null} or any other theme → the Classic glyph, mirroring the
 *       tolerance {@code ThemeCatalog.resolve} already has for unknown
 *       inputs.</li>
 * </ul>
 *
 * <p><b>State glyphs</b> (C4 I3, FR-002/FR-004): the resting states are
 * static 007 shapes — {@code STOPPED} a hollow ring, {@code ENDED} a
 * checkmark; the running states mirror the active theme's countdown at icon
 * scale (008 C3): {@code PAIRING} the theme's progress presentation
 * (Classic: track ring + filled wedge; Swiss: guide ring + live arc +
 * hand), {@code PAUSE} the same presentation plus a tile-backed two-bar
 * pause badge (C4) — legible at the 16–20 px status-area sizes on light and
 * dark appearances (C4 I2).</p>
 */
final class TrayIconRenderer {

    /** Classic accent: the pie's resting color (PiePainter/determineColor...). */
    static final Color CLASSIC_ACCENT = Color.gray;

    /** Swiss accent: the dauphine hand's dark blued steel (SwissTheme). */
    static final Color SWISS_ACCENT = new Color(24, 42, 100);

    /**
     * The opaque tile background every icon fills (C4 I2). XEmbed tray hosts
     * composite the image onto an opaque canvas fill and clip it to a fixed
     * square slot, so transparency cannot survive the platform — the explicit
     * dark tile is the deterministic light/dark mechanism instead. Sits just
     * above the dark GNOME top bar (≈ RGB 19,19,19) so the icon reads as a
     * deliberate tile rather than a white glare square.
     */
    static final Color TRAY_BACKGROUND = new Color(32, 32, 32);

    /** Classic glyph: {@link #CLASSIC_ACCENT} lightened to a light gray. */
    static final Color CLASSIC_GLYPH = new Color(200, 200, 200);

    /** Swiss glyph: {@link #SWISS_ACCENT} lightened to a light steel blue. */
    static final Color SWISS_GLYPH = new Color(110, 150, 220);

    private TrayIconRenderer() {
        // Pure rendering seam — never instantiated.
    }

    /**
     * Renders the glyph for {@code state} into a square ARGB image: an
     * opaque {@link #TRAY_BACKGROUND} tile with the theme's lightened glyph
     * color on top (contract C4).
     *
     * <p>The presentation is progress-aware (008 contract C1/C3): for
     * {@link TimerState#PAIRING} and {@link TimerState#PAUSE},
     * {@code angleDegrees} drives the theme-mirrored wedge/arc/hand geometry.
     * For the resting states {@link TimerState#STOPPED} and
     * {@link TimerState#ENDED} the angle is ignored — their 007 glyphs are
     * static and byte-identical across any angle (008 contract C1 I2,
     * FR-004).</p>
     *
     * <p>The renderer stays a pure function of its inputs (C4 I1): it never
     * calls back into the timer — no {@code resume()}, no {@code cancel()},
     * no field writes (C1 I3, FR-007).</p>
     *
     * @param theme the app's current theme; {@code null} or unknown themes
     *              fall back to the Classic glyph and never throw (C4)
     * @param state the derived state to render; {@code null} renders the
     *              {@link TimerState#STOPPED} glyph (the resolver's own
     *              null fallback, C3)
     * @param angleDegrees the current countdown angle in degrees, re-read
     *              fresh per refresh from {@code AngleTimer.getAngle()}
     *              (data-model Entity 1); meaningful only for
     *              PAIRING/PAUSE, ignored for STOPPED/ENDED (C1 I2); used
     *              as-is — Arc2D semantics, no clamping (C1)
     * @param size  the image edge length in pixels; must be positive —
     *              a non-positive size is rejected with an
     *              {@link IllegalArgumentException}, never a silent 0×0
     *              image (C4)
     * @return a non-null {@code size × size} {@link BufferedImage} of type
     *         {@link BufferedImage#TYPE_INT_ARGB}; pixel-identical for
     *         identical inputs (C4 I1)
     * @throws IllegalArgumentException if {@code size} is not positive
     */
    static BufferedImage render(Theme theme, TimerState state, double angleDegrees, int size) {
        if (size <= 0) {
            throw new IllegalArgumentException(
                    "Tray icon size must be positive, got: " + size);
        }
        TimerState effectiveState = state == null ? TimerState.STOPPED : state;
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = image.createGraphics();
        try {
            // Opaque tile first (C4 I2) — XEmbed can never honor transparency.
            g2.setColor(TRAY_BACKGROUND);
            g2.fillRect(0, 0, size, size);
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,
                    RenderingHints.VALUE_STROKE_PURE);
            g2.setColor(glyphFor(theme));
            drawState(g2, theme, effectiveState, angleDegrees, size);
        } finally {
            g2.dispose();
        }
        return image;
    }

    /**
     * The glyph color for the given theme (C4): light steel blue for
     * {@link SwissTheme}, light gray for everything else — including
     * {@code null} and unknown implementations, mirroring
     * {@code ThemeCatalog.resolve}'s unknown-id tolerance. Both are lightened
     * from their theme's signature accent ({@link #SWISS_ACCENT},
     * {@link #CLASSIC_ACCENT}) to stay legible on the dark tile.
     */
    static Color glyphFor(Theme theme) {
        if (theme instanceof SwissTheme) {
            return SWISS_GLYPH;
        }
        return CLASSIC_GLYPH;
    }

    /**
     * Draws the state glyph with the current graphics color (set by
     * {@link #render} to the theme's glyph color). The running states mirror
     * the theme's progress presentation (008 C3); the resting states keep
     * their static 007 shapes, byte-identical and angle-independent
     * (008 C1 I2, C4 I3).
     */
    private static void drawState(Graphics2D g2, Theme theme, TimerState state,
                                  double angleDegrees, int size) {
        switch (state) {
            case STOPPED -> {
                // Hollow ring — the "nothing running" outline.
                float inset = size / 8f;
                float stroke = Math.max(1f, size / 8f);
                g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(new Ellipse2D.Float(inset, inset, size - 2 * inset, size - 2 * inset));
            }
            case PAIRING -> {
                // The theme's progress presentation — a pairing session runs.
                drawProgress(g2, theme, angleDegrees, size);
            }
            case PAUSE -> {
                // Same presentation (FR-001: pause counts down too) plus the
                // two-bar badge (C4) so the two states never look alike.
                drawProgress(g2, theme, angleDegrees, size);
                drawPauseBadge(g2, glyphFor(theme), size);
            }
            case ENDED -> {
                // Checkmark — the configured sequence completed.
                float stroke = Math.max(1f, size / 6f);
                g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                Path2D check = new Path2D.Float();
                check.moveTo(size * 0.22f, size * 0.52f);
                check.lineTo(size * 0.42f, size * 0.72f);
                check.lineTo(size * 0.78f, size * 0.30f);
                g2.draw(check);
            }
        }
    }

    /**
     * The theme's progress presentation at icon scale (008 C3): the window's
     * angle conventions kept exactly — 90° start (12 o'clock), clockwise
     * sweep, one revolution per phase — with every coordinate a ratio of
     * {@code size} and a 1 px minimum on every stroke/fill (C2 I1). The
     * angle is used as-is, no clamping or normalization (C1). The geometry
     * follows the same closed {@code instanceof} mapping as {@link
     * #glyphFor(Theme)} (C3 I2); the theme classes' drawing code is never
     * reused (C3 I4).
     */
    private static void drawProgress(Graphics2D g2, Theme theme, double angleDegrees, int size) {
        if (theme instanceof SwissTheme) {
            drawSwissProgress(g2, angleDegrees, size);
        } else {
            drawClassicProgress(g2, angleDegrees, size);
        }
    }

    /**
     * Classic: the pie's outline track ring plus the filled wedge — the
     * exact {@code PiePainter.doDrawPie} shape language (90° start,
     * {@code −angle} sweep, {@link Arc2D#PIE}). Angle 0 → ring only;
     * angle 360 → full disc (C3 I3).
     */
    private static void drawClassicProgress(Graphics2D g2, double angleDegrees, int size) {
        float inset = size / 8f;
        float ringWidth = size - 2 * inset;
        float trackStroke = Math.max(1f, size / 12f);
        g2.setStroke(new BasicStroke(trackStroke));
        g2.draw(new Ellipse2D.Double(inset, inset, ringWidth, ringWidth));
        g2.fill(new Arc2D.Double(inset, inset, ringWidth, ringWidth,
                90.0, -angleDegrees, Arc2D.PIE));
    }

    /**
     * Swiss: guide ring, live arc and hand — the exact
     * {@code SwissTheme.drawHand}/{@code drawProgress} mapping: angle 0
     * rests at 12 o'clock, growing angle sweeps clockwise. The only
     * intentional deviation from the window (C3): the dauphine kite is
     * illegible at the 16 px floor, so the hand is a round-capped line,
     * ≤ 0.30·size long, inside the guide ring.
     */
    private static void drawSwissProgress(Graphics2D g2, double angleDegrees, int size) {
        float center = size / 2f;
        float radius = 0.35f * size;
        float guideStroke = Math.max(1f, size / 16f);
        g2.setStroke(new BasicStroke(guideStroke));
        g2.draw(new Ellipse2D.Double(center - radius, center - radius,
                2 * radius, 2 * radius));

        float progressStroke = Math.max(1f, size / 8f);
        g2.setStroke(new BasicStroke(progressStroke));
        g2.draw(new Arc2D.Double(center - radius, center - radius,
                2 * radius, 2 * radius, 90.0, -angleDegrees, Arc2D.OPEN));

        float handLength = 0.25f * size;
        double radians = Math.toRadians(angleDegrees - 90.0);
        g2.setStroke(new BasicStroke(progressStroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Line2D.Double(center, center,
                center + handLength * Math.cos(radians),
                center + handLength * Math.sin(radians)));
    }

    /**
     * The pause badge (008 C4): a compact two-bar glyph — 007's pause shape
     * language (C4 I2) — on a tile-colored backing in the top-right corner.
     * The backing separates the bars from the animation underneath so the
     * badge stays readable at every angle, which is what makes PAIRING and
     * PAUSE always pixel-different (C4 I1). Geometry is size-relative with
     * 1 px clamps (C2 I1), keeping the bars legible at the 16 px floor.
     * No new color: the backing is {@link #TRAY_BACKGROUND}, the bars the
     * current glyph color.
     */
    private static void drawPauseBadge(Graphics2D g2, Color glyph, int size) {
        float badgeSize = size * 0.42f;
        // Top-right corner (screen coordinates: large x, small y) with a
        // small margin so the tile frame stays visible (C4).
        float insetX = size * 0.56f;
        float insetY = size * 0.02f;
        g2.setColor(TRAY_BACKGROUND);
        g2.fill(new Rectangle2D.Double(insetX, insetY, badgeSize, badgeSize));

        g2.setColor(glyph);
        float barWidth = Math.max(1f, badgeSize / 4f);
        float barHeight = badgeSize * 0.6f;
        float gap = badgeSize * 0.2f;
        float barsWidth = 2 * barWidth + gap;
        float barX = insetX + (badgeSize - barsWidth) / 2f;
        float barY = insetY + (badgeSize - barHeight) / 2f;
        g2.fill(new Rectangle2D.Double(barX, barY, barWidth, barHeight));
        g2.fill(new Rectangle2D.Double(barX + barWidth + gap, barY, barWidth, barHeight));
    }
}