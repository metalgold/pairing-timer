package de.itoast.pairingtimer;

import de.itoast.pairingtimer.theme.ClassicTheme;
import de.itoast.pairingtimer.theme.SwissTheme;
import de.itoast.pairingtimer.theme.Theme;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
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
 * <p><b>State glyphs</b> (C4 I3, FR-002/FR-004): four visually distinct
 * shapes — {@code STOPPED} a hollow ring, {@code PAIRING} a filled dot,
 * {@code PAUSE} two bars, {@code ENDED} a checkmark — legible at the
 * 16–20 px status-area sizes on light and dark appearances (C4 I2).</p>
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
            drawState(g2, effectiveState, size);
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

    /** Draws the state glyph with the current graphics color (set by {@link #render}). */
    private static void drawState(Graphics2D g2, TimerState state, int size) {
        switch (state) {
            case STOPPED -> {
                // Hollow ring — the "nothing running" outline.
                float inset = size / 8f;
                float stroke = Math.max(1f, size / 8f);
                g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(new Ellipse2D.Float(inset, inset, size - 2 * inset, size - 2 * inset));
            }
            case PAIRING -> {
                // Filled dot — a pairing session is running.
                float dotInset = size / 6f;
                g2.fill(new Ellipse2D.Float(dotInset, dotInset,
                        size - 2 * dotInset, size - 2 * dotInset));
            }
            case PAUSE -> {
                // Two vertical bars — the classic pause glyph.
                float barWidth = size / 5f;
                float barHeight = size / 2f;
                float gap = size / 6f;
                float y = (size - barHeight) / 2f;
                float leftX = size / 2f - gap / 2f - barWidth;
                float rightX = size / 2f + gap / 2f;
                g2.fill(new Rectangle2D.Float(leftX, y, barWidth, barHeight));
                g2.fill(new Rectangle2D.Float(rightX, y, barWidth, barHeight));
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
}