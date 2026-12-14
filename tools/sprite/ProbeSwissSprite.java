import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Pixel-probe verification of the Swiss-theme watch-dial sprite (no vision
 * available).
 *
 * <p>003-swiss-single-hand: the master must ship HANDS-FREE (research R1/R2,
 * data-model DM2, contract CS1 asset side). The absence proofs use colour
 * signatures calibrated against the generator's own output
 * ({@code tools/sprite/GenerateSwissSpriteMaster.java}):</p>
 * <ul>
 *   <li>blued-steel seconds hand (38,66,148)/(24,42,100) is blue-dominant
 *       with b-r &gt;= 76, while every dial element (sunray facets b-r &lt;= 8,
 *       vignette, crystal sheen, text, markers, cap gradient b-r &lt;= 12)
 *       stays neutral — so ANY b-r &gt; 35 pixel inside the dial disc is hand
 *       residue. Scanned over the WHOLE disc, not just the old needle axis.</li>
 *   <li>dauphine outlines (52,54,60) and hand shadows (0,0,0,70/55) composite
 *       to red &lt;= ~105, while the darkest legitimate dial pixel in the
 *       former-hand bands never drops below red 132 (upper-right facet 145
 *       darkened ~8% by the vignette at r=240). Bands: +/-20 px around the
 *       former 10:10 axes (hour 305 deg, minute 60 deg from 12), radii
 *       30..240, dial-text box skipped (legitimate dark print).</li>
 *   <li>any non-dial content: band pixels must stay opaque and near-neutral
 *       (dial facets deviate &lt;= 8 per channel, blued steel &gt;= 58).</li>
 * </ul>
 *
 * <p>Plus the invariants the live hand depends on (DM1/DM2): the centre cap
 * (pivot) is present with its dark outline ring, and the bezel/dial radii are
 * unchanged so the 002 ring geometry and the DM1 hand-tip ratio stay valid.</p>
 *
 * <p>Run: java tools/sprite/ProbeSwissSprite.java [png]
 * (default: the repo sprite under src/main/resources).</p>
 */
public class ProbeSwissSprite {

    static final int C = 512; // sprite center (1024x1024)
    static final int DIAL_R = 326;

    static int failures = 0;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok) failures++;
    }

    static int alpha(int rgb) { return (rgb >>> 24) & 0xff; }
    static int red(int rgb) { return (rgb >> 16) & 0xff; }
    static int green(int rgb) { return (rgb >> 8) & 0xff; }
    static int blue(int rgb) { return rgb & 0xff; }

    /** True for blued-steel hand pixels (seconds-hand signature). */
    static boolean isBlued(int rgb) {
        return alpha(rgb) > 150 && blue(rgb) - red(rgb) > 35 && blue(rgb) - green(rgb) > 20;
    }

    /** True for dark hand residue: dauphine outline or hand shadow. */
    static boolean isDarkResidue(int rgb) {
        return alpha(rgb) > 150 && red(rgb) < 120;
    }

    /** True for content that is not dial: transparent or chromatic. */
    static boolean isNonDial(int rgb) {
        return alpha(rgb) < 200
                || Math.abs(red(rgb) - green(rgb)) > 25
                || Math.abs(green(rgb) - blue(rgb)) > 25;
    }

    /**
     * Scan a band of +/-20 px perpendicular width around the hand axis at
     * {@code degFrom12} (clockwise from 12 o'clock), radii 30..240 — the
     * region the old dauphine hands occupied (kept clear of the dial text,
     * applied markers at r>=252 and the minute track at r>=302). Asserts no
     * blued, dark-residue or non-dial pixels. The dial-text box
     * (x 360..660, y 355..405) is skipped: the printed "PAIRING TIMER" is
     * legitimate dark dial content.
     */
    static void checkAxisHandsFree(BufferedImage img, double degFrom12, String label) {
        double rad = Math.toRadians(degFrom12);
        double dx = Math.sin(rad), dy = -Math.cos(rad);   // screen direction
        double px = -dy, py = dx;                          // perpendicular
        int blued = 0, dark = 0, nonDial = 0, sampled = 0;
        for (int r = 30; r <= 240; r += 2) {
            for (int p = -20; p <= 20; p += 2) {
                int x = (int) Math.round(C + r * dx + p * px);
                int y = (int) Math.round(C + r * dy + p * py);
                if (x >= 360 && x <= 660 && y >= 355 && y <= 405) continue; // dial text
                int rgb = img.getRGB(x, y);
                sampled++;
                if (isBlued(rgb)) blued++;
                if (isDarkResidue(rgb)) dark++;
                if (isNonDial(rgb)) nonDial++;
            }
        }
        check(label + " hand axis free of blued-steel pixels", blued == 0);
        check(label + " hand axis free of outline/shadow pixels (" + sampled + " px sampled)", dark == 0);
        check(label + " hand axis shows opaque near-neutral dial only", nonDial == 0);
    }

    public static void main(String[] args) throws Exception {
        BufferedImage img = ImageIO.read(new File(args.length > 0 ? args[0]
                : "src/main/resources/de/itoast/pairingtimer/theme/swiss/watch-dial.png"));
        int w = img.getWidth(), h = img.getHeight();
        check("sprite is 1024x1024", w == 1024 && h == 1024);

        int[] corner = {img.getRGB(2, 2), img.getRGB(w - 3, 2), img.getRGB(2, h - 3), img.getRGB(w - 3, h - 3)};
        boolean cornersTransparent = true;
        for (int rgb : corner) if (alpha(rgb) != 0) cornersTransparent = false;
        check("corners transparent (strap fades, shadow contained)", cornersTransparent);

        // dial surface at 3 o'clock (radius 200): light grayish silver sunray
        int c = img.getRGB(712, 512);
        check("dial opaque", alpha(c) == 255);
        check("dial is silver sunray (r~g~b, >120)",
                Math.abs(red(c) - green(c)) < 40 && Math.abs(green(c) - blue(c)) < 40 && red(c) > 120);

        // bezel band at radius ~360 (between BEZEL_IN_R=334 and CASE_R=390), upper-left lit
        int bx = 512 + (int) (360 * Math.cos(Math.toRadians(-135)));
        int by = 512 + (int) (360 * Math.sin(Math.toRadians(-135)));
        int b = img.getRGB(bx, by);
        check("bezel upper-left bright metal (r>140)", alpha(b) > 0 && red(b) > 140);

        // bezel metal reaches r=385 upper-left (CASE_R=390 unchanged)
        int b2 = img.getRGB(240, 240); // r ~ 385 at 225 deg
        check("bezel metal present at r~385 (CASE_R=390)", red(b2) > 150);

        // rehaut anthracite (44,46,52) at r=330 lower-right — pins BEZEL_IN_R=334
        int rehaut = img.getRGB(745, 745);
        check("rehaut anthracite dark at r=330 lower-right (BEZEL_IN_R=334)",
                alpha(rehaut) > 200 && red(rehaut) < 80);

        // dial sunray still present at r=320 lower-right — pins DIAL_R=326
        int dialEdge = img.getRGB(738, 738);
        check("dial texture present at r=320 lower-right (DIAL_R=326)",
                alpha(dialEdge) > 200 && red(dialEdge) > 100);

        // strap at bottom center: x=512, y=900 should be leather (alpha>0, dark)
        int s = img.getRGB(512, 900);
        check("strap present at bottom center (alpha>40, dark)", alpha(s) > 40 && red(s) < 90);

        // lug tip zone above the case: (387, 80) is inside the top-left lug, outside case/strap
        int l = img.getRGB(387, 80);
        check("lug opaque above case", alpha(l) > 200);

        // crown at 3 o'clock: x = 512 + 390 + 12 = 914, y = 512
        int k = img.getRGB(914, 512);
        check("crown opaque at 3 o'clock", alpha(k) > 200);

        // (a) NO blued steel anywhere in the dial disc — the old seconds hand
        // was blued (b-r >= 76); no dial element exceeds b-r = 12. This covers
        // the whole disc incl. the r 18..70 gap around the centre cap.
        int bluedDial = 0, dialSamples = 0;
        for (int y = C - DIAL_R; y <= C + DIAL_R; y += 2) {
            for (int x = C - DIAL_R; x <= C + DIAL_R; x += 2) {
                double dx = x - C, dy = y - C;
                if (dx * dx + dy * dy > DIAL_R * DIAL_R) continue;
                dialSamples++;
                if (isBlued(img.getRGB(x, y))) bluedDial++;
            }
        }
        check("whole dial disc free of blued steel (" + dialSamples + " px sampled)", bluedDial == 0);

        // (b) no hands on the former 10:10 axes (hour 305 deg, minute 60 deg from 12)
        checkAxisHandsFree(img, 305, "hour");
        checkAxisHandsFree(img, 60, "minute");

        // (c) centre cap (the live hand's pivot, DM1) still present: bright
        // dome + dark near-neutral outline ring (stroke (52,54,60) at r=17,
        // antialiased blends reach red ~96..110 — scanned as a ring, not a
        // single pixel).
        int capCenter = img.getRGB(512, 512);
        check("center cap bright at dial center", red(capCenter) > 180);
        int capHot = img.getRGB(507, 506);
        check("center cap highlight hot spot", red(capHot) > 180);
        int rim = 0, rimSamples = 0;
        for (int r = 15; r <= 19; r++) {
            for (int a = 0; a < 360; a += 15) {
                double ar = Math.toRadians(a);
                int x = (int) Math.round(C + r * Math.sin(ar));
                int y = (int) Math.round(C - r * Math.cos(ar));
                int rgb = img.getRGB(x, y);
                rimSamples++;
                if (alpha(rgb) > 200 && red(rgb) < 120
                        && Math.abs(red(rgb) - green(rgb)) < 15
                        && Math.abs(red(rgb) - blue(rgb)) < 15) rim++;
            }
        }
        check("center cap outline ring present (" + rim + "/" + rimSamples + " rim px)", rim >= 12);

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILURES");
        System.exit(failures == 0 ? 0 : 1);
    }
}