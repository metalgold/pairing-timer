package de.itoast.pairingtimer.theme;

import de.itoast.pairingtimer.AngleTimer;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

/**
 * Photo-realistic Swiss wristwatch presentation (002 data-model D6, research
 * R3/R7; 003 data-model DM1, contracts CS1–CS3; FR-005/FR-006).
 *
 * <p>Layered rendering per D6/DM1:</p>
 * <ol>
 *   <li><b>Background</b> — dark panel background, consistent with the app;</li>
 *   <li><b>Watch sprite</b> — bundled case + dial master PNG
 *       ({@value #SPRITE_RESOURCE}), centered square scale-to-fit with
 *       bicubic interpolation (R7); hands-free since 003 (DM2);</li>
 *   <li><b>Live hand</b> — the single timer-driven hand (003 DM1), drawn
 *       read-only from {@link AngleTimer#getAngle()} between sprite and
 *       ring: exactly one call site, so exactly one hand per frame
 *       (FR-001, CS1);</li>
 *   <li><b>Progress overlay</b> — countdown ring driven read-only by
 *       {@link AngleTimer#getAngle()}, colored via
 *       {@link AngleTimer#determineColorAccordingToRemainingTime(Graphics2D)}
 *       so the ≤10 s warning semantics carry over (C3);</li>
 *   <li><b>Readout</b> — the remaining-time string, legible on the dial.</li>
 * </ol>
 *
 * <p>Availability (D6/FR-010, contract C6): the sprite is loaded once via the
 * classloader; a missing or corrupt asset makes the theme report
 * unavailable via {@link #isAvailable()} so the {@code ThemeCatalog} can
 * resolve Classic instead. Rendering never throws on a missing sprite —
 * overlays still draw on the background. The theme never mutates the timer
 * (FR-007) and is headless-safe (Constitution IV).</p>
 */
public class SwissTheme implements Theme {

    /** Classpath location of the watch sprite (D6; ships inside the jar, C7). */
    static final String SPRITE_RESOURCE = "/de/itoast/pairingtimer/theme/swiss/watch-dial.png";

    private final BufferedImage sprite;

    /** Loads the bundled sprite; a missing/corrupt asset yields an unavailable theme. */
    public SwissTheme() {
        this.sprite = loadSprite();
    }

    /** Test seam: inject a sprite (or {@code null} to simulate a missing asset). */
    SwissTheme(BufferedImage sprite) {
        this.sprite = sprite;
    }

    /**
     * Loads the sprite via {@link ImageIO#read} from the classloader.
     *
     * @return the decoded image, or {@code null} when missing/corrupt/unreadable
     */
    static BufferedImage loadSprite() {
        try (InputStream in = SwissTheme.class.getResourceAsStream(SPRITE_RESOURCE)) {
            return in == null ? null : ImageIO.read(in);
        } catch (IOException | RuntimeException e) {
            // Corrupt or unreadable PNG behaves exactly like a missing asset (C6).
            return null;
        }
    }

    /** True iff the watch sprite could be loaded (D6 availability probe input). */
    public boolean isAvailable() {
        return sprite != null;
    }

    @Override
    public void draw(Graphics2D g2, AngleTimer timer, Rectangle bounds, String remainingTime) {
        Graphics2D g = (Graphics2D) g2.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

            // Layer 1: background, consistent with the app (D6)
            g.setColor(Color.darkGray);
            g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);

            Rectangle square = centeredSquare(bounds);

            // Layer 2: watch sprite, centered square scale-to-fit (R7).
            // NOTE: the 6-arg drawImage overload takes (x, y, width, height) —
            // passing square.x + square.width here would overflow the square.
            if (sprite != null) {
                g.drawImage(sprite, square.x, square.y, square.width, square.height, null);
            }

            // Layer 3: the single live hand (003 DM1) — exactly one call
            // site here, so exactly one hand per frame (FR-001, CS1)
            drawHand(g, timer, square);

            // Layer 4: countdown progress overlay (read-only AngleTimer)
            drawProgress(g, timer, square);

            // Layer 5: remaining-time readout
            drawRemainingTime(g, remainingTime, square);
        } finally {
            g.dispose();
        }
    }

    /**
     * Centered square inside {@code bounds} with the same 5px-margin
     * geometry as the Classic pie, so both themes stay centered and
     * proportioned at any window size (C3; spec edge case "Varying window
     * sizes"). Clamped to at least 1px for degenerate bounds.
     */
    static Rectangle centeredSquare(Rectangle bounds) {
        int side = Math.max(1, Math.min(bounds.width, bounds.height) - 10);
        int x;
        int y;
        if (bounds.width >= bounds.height) {
            x = (bounds.width - side) / 2 + 5;
            y = 5;
        } else {
            x = 5;
            y = (bounds.height - side) / 2 + 5;
        }
        return new Rectangle(x + bounds.x, y + bounds.y, side, side);
    }

    /**
     * The single live hand (003-swiss-single-hand, data-model DM1, contracts
     * CS1–CS3): one tapered dauphine-style kite plus its offset shadow and
     * ridge highlight, drawn between the sprite and the bezel ring —
     * {@link #draw} holds the exactly-one call site, so exactly one hand is
     * rendered per frame in every state (FR-001, CS1).
     *
     * <p>Angle mapping per DM1: Java2D degrees = {@code timer.getAngle() −
     * 90}, read-only (CS2 — the theme never mutates the timer), so angle 0
     * rests the hand at 12 o'clock and the countdown sweeps it clockwise
     * exactly one revolution per session; the session reset (360→0) is
     * periodic in cos/sin and shows no jump (CS3). Warning color never
     * touches the hand — that semantics stays on ring and readout (DM1).</p>
     *
     * <p>All geometry is a ratio of {@code square.width}, so the hand stays
     * centered, scaled and aligned at every window aspect (FR-005, CS6).
     * The style mirrors the master sprite's own dauphine hands
     * ({@code tools/sprite/GenerateSwissSpriteMaster.java}): dark blued
     * steel (24,42,100) with the sprite's white ridge highlight as the
     * lighter facet edge, and a (0,0,0,70) shadow offset to the lower-right
     * (light from upper-left, matching the sprite). Vertices are computed
     * directly in world coordinates (no Graphics2D transform), which keeps
     * the draw sequence a deterministic function of the square geometry.</p>
     */
    private void drawHand(Graphics2D g, AngleTimer timer, Rectangle square) {
        double side = square.width;
        double cx = square.getCenterX();
        double cy = square.getCenterY();

        // DM1: Java2D degrees = angle - 90 → angle 0 rests at 12 o'clock,
        // growing angle sweeps clockwise; u points from the pivot to the tip.
        double theta = Math.toRadians(timer.getAngle() - 90);
        double ux = Math.cos(theta);
        double uy = Math.sin(theta);
        double vx = -uy;  // width-wise unit vector (perpendicular to u)
        double vy = ux;

        // Kite ratios of the master sprite's dauphine handShape (tip,
        // shoulders at 28% of the length, heel just inside the 17px center
        // cap), scaled by the square side. Tip 0.28 stays inside the printed
        // minute track (302/1024 ≈ 0.295, DM1/FR-005).
        double tipR = side * 0.28;
        double shoulderR = tipR * 0.28;
        double heelR = side * 0.0156;    // 16/1024 of the sprite
        double halfW = side * 0.0145;    // ≈ 30/1024 full width at the shoulders
        double heelHalfW = halfW * 0.55;

        Path2D hand = new Path2D.Double();
        hand.moveTo(cx + ux * tipR, cy + uy * tipR);                                            // tip
        hand.lineTo(cx + ux * shoulderR + vx * halfW, cy + uy * shoulderR + vy * halfW);        // shoulder +v
        hand.lineTo(cx - ux * heelR + vx * heelHalfW, cy - uy * heelR + vy * heelHalfW);        // heel +v
        hand.lineTo(cx - ux * heelR - vx * heelHalfW, cy - uy * heelR - vy * heelHalfW);        // heel -v
        hand.lineTo(cx + ux * shoulderR - vx * halfW, cy + uy * shoulderR - vy * halfW);        // shoulder -v
        hand.closePath();

        // Offset shadow first (light from upper-left → cast to the lower-right).
        double off = side * 0.007;
        Shape shadow = hand.createTransformedShape(AffineTransform.getTranslateInstance(off, off));
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(shadow);

        // The hand itself: constant dark blued steel (DM1 — no warning color).
        g.setColor(new Color(24, 42, 100));
        g.fill(hand);

        // Lighter facet edge: the sprite's own white ridge highlight along
        // the axis (a draw event — the frame still carries exactly one
        // shadow fill and one hand fill, CS1).
        g.setStroke(new BasicStroke((float) Math.max(1.0, side * 0.0035),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(255, 255, 255, 200));
        g.draw(new Line2D.Double(cx + ux * tipR * 0.92, cy + uy * tipR * 0.92,
                cx - ux * side * 0.01, cy - uy * side * 0.01));
    }

    /**
     * Countdown ring on the watch: a static guide track plus the live arc,
     * centered on the polished bezel (sprite radii 334..390px of 1024, so
     * {@code 0.3535 * side} with a {@code 0.03 * side} stroke stays inside
     * the bezel and covers no dial element — T019 geometry). Angle
     * semantics match the Classic pie exactly (start 90°, sweep
     * {@code -angle}); the warning color comes from the timer itself, so the
     * ≤10 s red/gray alternation carries over untouched (C3).
     */
    void drawProgress(Graphics2D g, AngleTimer timer, Rectangle square) {
        double side = square.width;
        double cx = square.getCenterX();
        double cy = square.getCenterY();
        double r = side * 0.3535;
        double width = side * 0.03;

        g.setStroke(new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        // guide track: keeps the countdown element legible at angle 0 (idle)
        g.setColor(new Color(0, 0, 0, 70));
        g.draw(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));

        // live arc, colored by the timer's own warning semantics
        timer.determineColorAccordingToRemainingTime(g);
        g.draw(new Arc2D.Double(cx - r, cy - r, 2 * r, 2 * r, 90, -timer.getAngle(), Arc2D.OPEN));
    }

    /**
     * Remaining time in the clear lower half of the dial (the sprite keeps
     * it free of hands/text — T018/T019), scaled to the square so it stays
     * legible at a glance from the 400x400 window minimum up (FR-006,
     * SC-002; every state: idle, pairing countdown, pause countdown).
     */
    void drawRemainingTime(Graphics2D g, String remainingTime, Rectangle square) {
        if (remainingTime == null || remainingTime.isEmpty()) {
            return;
        }
        double side = square.width;
        Font font = new Font("SansSerif", Font.BOLD, Math.max(12, (int) (side * 0.095)));
        g.setFont(font);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        FontMetrics fm = g.getFontMetrics(font);
        int x = (int) (square.getCenterX() - fm.stringWidth(remainingTime) / 2.0);
        // digit block visually centered at 0.15 * side below the dial center
        int y = (int) (square.getCenterY() + side * 0.15 + fm.getAscent() / 2.0 - side * 0.01);

        // engraved look: light offset below, dark text on top — legible on the light dial
        int off = Math.max(1, (int) Math.round(side * 0.002));
        g.setColor(new Color(255, 255, 255, 150));
        g.drawString(remainingTime, x + off, y + 2 * off);
        g.setColor(new Color(34, 35, 40));
        g.drawString(remainingTime, x, y);
    }
}
