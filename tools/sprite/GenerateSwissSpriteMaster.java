import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Master procedural generator for the Swiss-theme watch-dial sprite
 * (T018 — replaces the T006 first pass). Self-generated artwork,
 * license-clean per the constitution.
 *
 * <p>Composition: round polished-steel watch head (case + bezel +
 * anthracite rehaut), silver sunray dial with applied markers, printed
 * minute track, brand-free dial text, center cap as the pivot,
 * lugs and short leather-strap stubs fading out at the sprite edge,
 * crystal highlights. No brands or trademarks (spec assumption).</p>
 *
 * <p>003-swiss-single-hand: the sprite ships HANDS-FREE. The single
 * live hand is drawn at runtime by {@code SwissTheme.drawHand} over
 * {@link AngleTimer#getAngle()}, so baking static hands into the master
 * would double them (003 research R2, contract CS2).</p>
 *
 * <p>Run: java GenerateSwissSpriteMaster.java [output.png]</p>
 */
public class GenerateSwissSpriteMaster {

    static final int S = 1024;
    static final double C = S / 2.0;

    // Radii in sprite pixels (sprite is 1024x1024, center 512)
    static final double CASE_R = 390;      // outer case edge
    static final double CASE_SIDE_R = 397; // case side band (thickness hint)
    static final double BEZEL_IN_R = 334;  // bezel inner edge
    static final double DIAL_R = 326;      // dial edge
    static final double LIGHT_DEG = 225;   // light from upper-left

    public static void main(String[] args) throws Exception {
        BufferedImage img = new BufferedImage(S, S, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        drawDropShadow(g);
        drawStrap(g);
        drawLugs(g);
        drawCaseSide(g);
        drawCrown(g);
        drawCaseAndBezel(g);
        drawDial(g);
        drawMinuteTrack(g);
        drawAppliedIndices(g);
        drawDialText(g);
        // Hands-free dial (003): only the center cap (pivot) is baked in;
        // the single live hand is drawn at runtime by SwissTheme.drawHand.
        drawCenterCap(g);
        drawCrystal(g);

        g.dispose();

        File out = new File(args.length > 0 ? args[0] : "watch-dial-master.png");
        ImageIO.write(img, "PNG", out);
        System.out.println("wrote " + out.getAbsolutePath() + " (" + img.getWidth() + "x" + img.getHeight() + ")");
    }

    /** Soft shadow under the whole watch so it sits on the dark panel background. */
    static void drawDropShadow(Graphics2D g) {
        double r = CASE_SIDE_R + 60;
        RadialGradientPaint rp = new RadialGradientPaint(
                new Point2D.Double(C, C + 16), (float) r,
                new float[]{0.72f, 1.0f},
                new Color[]{new Color(0, 0, 0, 130), new Color(0, 0, 0, 0)});
        g.setPaint(rp);
        g.fill(new Ellipse2D.Double(C - r, C + 16 - r, 2 * r, 2 * r));
    }

    /** Short leather-strap stubs top and bottom, fading out at the sprite edge. */
    static void drawStrap(Graphics2D g) {
        double halfW = 104;
        for (int dir = -1; dir <= 1; dir += 2) { // -1 = top, +1 = bottom
            double yInner = C + dir * 240;  // hidden under the case
            double yOuter = dir < 0 ? 0 : S; // sprite edge
            Rectangle2D strap = new Rectangle2D.Double(C - halfW, Math.min(yInner, yOuter),
                    2 * halfW, Math.abs(yOuter - yInner));
            // leather body with alpha fade toward the edge
            GradientPaint leather = new GradientPaint(
                    0, (float) yInner, new Color(44, 37, 34, 255),
                    0, (float) yOuter, new Color(30, 25, 23, 0));
            Graphics2D sg = (Graphics2D) g.create();
            sg.clip(strap);
            sg.setPaint(leather);
            sg.fill(strap);
            // subtle center sheen
            RadialGradientPaint sheen = new RadialGradientPaint(
                    new Point2D.Double(C, C + dir * 330), 220f,
                    new float[]{0f, 1f},
                    new Color[]{new Color(255, 240, 225, 26), new Color(255, 240, 225, 0)});
            sg.setPaint(sheen);
            sg.fill(strap);
            // stitching: two dashed rows, fading with the strap
            for (double sx : new double[]{C - 84, C + 84}) {
                for (double y = yInner; dir < 0 ? y > yOuter + 8 : y < yOuter - 8; y += dir * 16) {
                    double t = Math.abs(y - yInner) / Math.abs(yOuter - yInner);
                    int alpha = (int) (170 * (1 - t));
                    if (alpha <= 6) break;
                    sg.setColor(new Color(196, 168, 128, alpha));
                    sg.fill(new RoundRectangle2D.Double(sx - 1.6, y, 3.2, 9 * dir == 0 ? 9 : 9, 2, 2));
                }
            }
            sg.dispose();
        }
    }

    /** Four metal lugs; their inner ends are covered by the case drawn later. */
    static void drawLugs(Graphics2D g) {
        double[] xs = {C - 152, C + 98}; // left/right lug inner x (54 wide)
        for (int dir = -1; dir <= 1; dir += 2) {
            for (double x : xs) {
                double y0 = dir < 0 ? C - 486 : C + 300;
                RoundRectangle2D lug = new RoundRectangle2D.Double(x, y0, 54, 186, 20, 20);
                // metallic gradient across the lug (light from upper-left)
                g.setPaint(new GradientPaint(
                        (float) x, (float) y0, new Color(226, 228, 233),
                        (float) (x + 54), (float) (y0 + 186), new Color(108, 111, 118)));
                g.fill(lug);
                g.setColor(new Color(56, 58, 64));
                g.setStroke(new BasicStroke(2f));
                g.draw(lug);
                // highlight along the outer tip
                g.setColor(new Color(255, 255, 255, 150));
                g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                double tipY = dir < 0 ? y0 + 10 : y0 + 186 - 10;
                g.draw(new Line2D.Double(x + 10, tipY, x + 44, tipY));
            }
        }
    }

    /** Case side band — a slightly larger dark ring behind the case top. */
    static void drawCaseSide(Graphics2D g) {
        g.setPaint(new GradientPaint(
                (float) (C - CASE_SIDE_R), (float) (C - CASE_SIDE_R), new Color(190, 192, 198),
                (float) (C + CASE_SIDE_R), (float) (C + CASE_SIDE_R), new Color(58, 60, 66)));
        g.fill(new Ellipse2D.Double(C - CASE_SIDE_R, C - CASE_SIDE_R, 2 * CASE_SIDE_R, 2 * CASE_SIDE_R));
    }

    /** Winding crown at 3 o'clock. */
    static void drawCrown(Graphics2D g) {
        double w = 44, h = 76;
        double x0 = C + CASE_R - 10;
        double y0 = C - h / 2;
        RoundRectangle2D crown = new RoundRectangle2D.Double(x0, y0, w, h, 12, 12);

        g.setPaint(new GradientPaint((float) x0, 0, new Color(104, 108, 116),
                (float) (x0 + w), 0, new Color(230, 232, 237)));
        g.fill(crown);

        // ridges (grooves around the crown circumference)
        g.setStroke(new BasicStroke(1.6f));
        for (int i = 1; i < 9; i++) {
            double x = x0 + 3 + i * (w - 6) / 9.0;
            g.setColor(new Color(76, 78, 86, 195));
            g.draw(new Line2D.Double(x, y0 + 8, x, y0 + h - 8));
        }

        g.setColor(new Color(58, 60, 68));
        g.setStroke(new BasicStroke(2f));
        g.draw(crown);

        g.setColor(new Color(255, 255, 255, 135));
        g.setStroke(new BasicStroke(2f));
        g.draw(new Line2D.Double(x0 + 9, y0 + 10, x0 + w - 9, y0 + 10));
    }

    /** Polished steel bezel with banding + machining marks; anthracite rehaut. */
    static void drawCaseAndBezel(Graphics2D g) {
        Area bezel = new Area(new Ellipse2D.Double(C - CASE_R, C - CASE_R, 2 * CASE_R, 2 * CASE_R));
        bezel.subtract(new Area(new Ellipse2D.Double(C - BEZEL_IN_R, C - BEZEL_IN_R, 2 * BEZEL_IN_R, 2 * BEZEL_IN_R)));

        // multi-stop diagonal gradient: polished-metal banding
        GradientPaint polish = new GradientPaint(
                (float) (C - CASE_R), (float) (C - CASE_R), new Color(250, 251, 253),
                (float) (C + CASE_R), (float) (C + CASE_R), new Color(92, 95, 102));
        Graphics2D bg = (Graphics2D) g.create();
        bg.clip(bezel);
        bg.setPaint(polish);
        bg.fill(bezel.getBounds2D());
        // alternating light/dark bands perpendicular to the light axis
        for (int i = 0; i < 6; i++) {
            double t = i / 6.0;
            double x = (C - CASE_R) + t * 2 * CASE_R;
            bg.setPaint(new GradientPaint(
                    (float) x, (float) (C - CASE_R), new Color(255, 255, 255, i % 2 == 0 ? 46 : 0),
                    (float) (x + 2 * CASE_R / 6.0), (float) (C + CASE_R), new Color(0, 0, 0, i % 2 == 0 ? 0 : 40)));
            bg.fill(bezel.getBounds2D());
        }
        bg.dispose();

        // fine concentric machining marks on the bezel
        for (double r = BEZEL_IN_R + 4; r < CASE_R - 3; r += 3) {
            g.setColor(((int) r) % 6 == 0 ? new Color(255, 255, 255, 16) : new Color(0, 0, 0, 16));
            g.setStroke(new BasicStroke(1f));
            g.draw(new Ellipse2D.Double(C - r, C - r, 2 * r, 2 * r));
        }

        // polished highlights: bright arc upper-left, dark arc lower-right
        double hlR = (CASE_R + BEZEL_IN_R) / 2;
        g.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(255, 255, 255, 215));
        g.draw(new Arc2D.Double(C - hlR, C - hlR, 2 * hlR, 2 * hlR, 110, 80, Arc2D.OPEN));
        g.setColor(new Color(0, 0, 0, 115));
        g.draw(new Arc2D.Double(C - hlR, C - hlR, 2 * hlR, 2 * hlR, -70, 80, Arc2D.OPEN));

        // outer case edge + inner bezel edge
        g.setStroke(new BasicStroke(3f));
        g.setColor(new Color(50, 52, 58));
        g.draw(new Ellipse2D.Double(C - CASE_R, C - CASE_R, 2 * CASE_R, 2 * CASE_R));
        g.setStroke(new BasicStroke(2f));
        g.setColor(new Color(70, 72, 80));
        g.draw(new Ellipse2D.Double(C - BEZEL_IN_R, C - BEZEL_IN_R, 2 * BEZEL_IN_R, 2 * BEZEL_IN_R));

        // anthracite rehaut (inner flange between bezel and dial)
        Area rehaut = new Area(new Ellipse2D.Double(C - BEZEL_IN_R, C - BEZEL_IN_R, 2 * BEZEL_IN_R, 2 * BEZEL_IN_R));
        rehaut.subtract(new Area(new Ellipse2D.Double(C - DIAL_R, C - DIAL_R, 2 * DIAL_R, 2 * DIAL_R)));
        g.setColor(new Color(44, 46, 52));
        g.fill(rehaut);
    }

    /** Silver sunray dial with vignette. */
    static void drawDial(Graphics2D g) {
        Ellipse2D dial = new Ellipse2D.Double(C - DIAL_R, C - DIAL_R, 2 * DIAL_R, 2 * DIAL_R);
        g.setColor(new Color(206, 208, 212));
        g.fill(dial);

        // sunray facets: fine radial wedges, brightness from light direction + alternating sparkle
        int n = 240;
        for (int i = 0; i < n; i++) {
            double a0 = i * 360.0 / n;
            double extent = 360.0 / n + 0.4; // slight overlap avoids seams
            double mid = Math.toRadians(a0 + extent / 2 - LIGHT_DEG);
            double b = 198 + 44 * Math.cos(mid) + ((i % 2 == 0) ? 7 : -7);
            int r = clamp((int) (b - 3));
            int gg = clamp((int) b);
            int bb = clamp((int) (b + 5));
            g.setColor(new Color(r, gg, bb));
            g.fill(new Arc2D.Double(C - DIAL_R, C - DIAL_R, 2 * DIAL_R, 2 * DIAL_R, a0, extent, Arc2D.PIE));
        }

        // vignette: darken the dial edge for depth
        RadialGradientPaint v = new RadialGradientPaint(
                new Point2D.Double(C, C), (float) DIAL_R,
                new float[]{0.62f, 1.0f},
                new Color[]{new Color(0, 0, 0, 0), new Color(0, 0, 0, 72)});
        g.setPaint(v);
        g.fill(dial);

        // dial edge line where it meets the rehaut
        g.setColor(new Color(30, 32, 38, 160));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(dial);
    }

    /** Printed minute track (hour positions are left to the applied markers). */
    static void drawMinuteTrack(Graphics2D g) {
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        g.setColor(new Color(92, 94, 100, 220));
        for (int m = 0; m < 60; m++) {
            if (m % 5 == 0) continue;
            double theta = Math.toRadians(m * 6 - 90);
            double cos = Math.cos(theta), sin = Math.sin(theta);
            g.draw(new Line2D.Double(C + 302 * cos, C + 302 * sin, C + 318 * cos, C + 318 * sin));
        }
    }

    /** Applied metal hour markers; double bar at 12. */
    static void drawAppliedIndices(Graphics2D g) {
        double rOut = 292, rIn = 252;
        for (int h = 0; h < 12; h++) {
            double theta = Math.toRadians(h * 30 - 90);
            if (h == 0) {
                drawMarker(g, theta, rIn, rOut, -11, 7.5); // two bars
                drawMarker(g, theta, rIn, rOut, 3.5, 7.5);
            } else {
                drawMarker(g, theta, rIn, rOut, -6, 12);
            }
        }
    }

    static void drawMarker(Graphics2D g, double theta, double rIn, double rOut, double yOff, double width) {
        // shadow (screen-space offset for consistent light direction)
        Graphics2D sg = (Graphics2D) g.create();
        sg.translate(C + 3, C + 5);
        sg.rotate(theta);
        sg.setColor(new Color(0, 0, 0, 90));
        sg.fill(new RoundRectangle2D.Double(rIn, yOff, rOut - rIn, width, 3, 3));
        sg.dispose();

        Graphics2D mg = (Graphics2D) g.create();
        mg.translate(C, C);
        mg.rotate(theta);

        // metallic cross-section: bright top edge -> dark bottom edge
        mg.setPaint(new GradientPaint(0, (float) yOff, new Color(250, 251, 253),
                0, (float) (yOff + width), new Color(118, 121, 128)));
        mg.fill(new RoundRectangle2D.Double(rIn, yOff, rOut - rIn, width, 3, 3));

        mg.setColor(new Color(48, 50, 56));
        mg.setStroke(new BasicStroke(1.4f));
        mg.draw(new RoundRectangle2D.Double(rIn, yOff, rOut - rIn, width, 3, 3));

        // top highlight line
        mg.setColor(new Color(255, 255, 255, 190));
        mg.setStroke(new BasicStroke(1.2f));
        mg.draw(new Line2D.Double(rIn + 2, yOff + 1.6, rOut - 2, yOff + 1.6));
        mg.dispose();
    }

    /** Brand-style dial text (no real brands/trademarks — spec assumption). */
    static void drawDialText(Graphics2D g) {
        Font f = new Font("SansSerif", Font.BOLD, 26);
        g.setFont(f);
        FontMetrics fm = g.getFontMetrics(f);
        String text = "PAIRING TIMER";
        double spacing = 4.5;
        double total = 0;
        for (char ch : text.toCharArray()) total += fm.charWidth(ch) + spacing;
        total -= spacing;
        double x = C - total / 2;
        double y = C - 122;
        g.setColor(new Color(255, 255, 255, 120));
        drawSpaced(g, text, x, y + 1.5, spacing);
        g.setColor(new Color(64, 66, 72));
        drawSpaced(g, text, x, y, spacing);
        // NOTE: no sub-text below center — the lower dial is reserved for the
        // live remaining-time readout drawn by SwissTheme (T019, FR-006).
    }

    /** Polished center cap — the pivot the live hand rotates around (003). */
    static void drawCenterCap(Graphics2D g) {
        double r = 17;
        RadialGradientPaint cap = new RadialGradientPaint(
                new Point2D.Double(C - 5, C - 6), (float) (r * 1.6),
                new float[]{0f, 1f},
                new Color[]{new Color(246, 247, 250), new Color(120, 124, 132)});
        g.setPaint(cap);
        g.fill(new Ellipse2D.Double(C - r, C - r, 2 * r, 2 * r));
        g.setColor(new Color(52, 54, 60));
        g.setStroke(new BasicStroke(1.6f));
        g.draw(new Ellipse2D.Double(C - r, C - r, 2 * r, 2 * r));
        g.setColor(new Color(255, 255, 255, 170));
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(C - r + 3, C - r + 3, 2 * r - 6, 2 * r - 6, 160, 70, Arc2D.OPEN));
    }

    /** Crystal: subtle specular highlights clipped to the case. */
    static void drawCrystal(Graphics2D g) {
        Graphics2D cg = (Graphics2D) g.create();
        cg.clip(new Ellipse2D.Double(C - CASE_R + 2, C - CASE_R + 2, 2 * CASE_R - 4, 2 * CASE_R - 4));

        // broad soft sheen upper-left
        RadialGradientPaint sheen = new RadialGradientPaint(
                new Point2D.Double(C - 130, C - 160), 330f,
                new float[]{0f, 1f},
                new Color[]{new Color(255, 255, 255, 60), new Color(255, 255, 255, 0)});
        cg.setPaint(sheen);
        cg.fill(new Ellipse2D.Double(C - 400, C - 410, 560, 470));

        // small hot spot
        RadialGradientPaint hot = new RadialGradientPaint(
                new Point2D.Double(C - 185, C - 220), 95f,
                new float[]{0f, 1f},
                new Color[]{new Color(255, 255, 255, 95), new Color(255, 255, 255, 0)});
        cg.setPaint(hot);
        cg.fill(new Ellipse2D.Double(C - 280, C - 315, 190, 190));

        // faint reflection streak lower-right on the bezel
        cg.setColor(new Color(255, 255, 255, 36));
        cg.setStroke(new BasicStroke(13f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        cg.draw(new Arc2D.Double(C - 362, C - 362, 724, 724, -30, 40, Arc2D.OPEN));

        cg.dispose();
    }

    /** Draw a string character-by-character with a fixed letter spacing. */
    static void drawSpaced(Graphics2D g, String text, double x, double y, double spacing) {
        double cx = x;
        FontMetrics fm = g.getFontMetrics();
        for (char ch : text.toCharArray()) {
            g.drawString(String.valueOf(ch), (float) cx, (float) y);
            cx += fm.charWidth(ch) + spacing;
        }
    }

    static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }
}
