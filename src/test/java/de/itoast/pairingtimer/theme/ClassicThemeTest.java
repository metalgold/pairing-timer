package de.itoast.pairingtimer.theme;

import de.itoast.pairingtimer.AngleTimer;
import de.itoast.pairingtimer.PiePainter;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * T012 — proves the Classic theme is the frozen original design
 * (FR-004, contract C2) and never touches the timer (FR-007).
 *
 * <p>The freeze proof is pixel identity: for the same fake timer, bounds
 * and remaining-time string, {@link ClassicTheme} must render exactly the
 * same pixels as calling {@link PiePainter#draw} directly — the code path
 * the panel used before the themes feature existed.</p>
 */
public class ClassicThemeTest {

    /** Read-only fake that records every interface call. */
    static class RecordingTimer implements AngleTimer {
        final List<String> calls = new ArrayList<>();
        private final double angle;
        private final int seconds;

        RecordingTimer(double angle, int seconds) {
            this.angle = angle;
            this.seconds = seconds;
        }

        @Override
        public double getAngle() {
            calls.add("getAngle");
            return angle;
        }

        @Override
        public int getSecondsLeft() {
            calls.add("getSecondsLeft");
            return seconds;
        }

        @Override
        public void determineColorAccordingToRemainingTime(Graphics2D graphics2D) {
            calls.add("determineColor");
            // mirrors PairingTimer warning semantics
            graphics2D.setColor(seconds <= 10 && seconds % 2 == 0 ? Color.red : Color.gray);
        }

        @Override
        public void start() {
            calls.add("start");
        }

        @Override
        public void cancel() {
            calls.add("cancel");
        }

        @Override
        public boolean isCancelled() {
            calls.add("isCancelled");
            return false;
        }

        @Override
        public AngleTimer resume() {
            calls.add("resume");
            return this;
        }
    }

    private static BufferedImage render(Theme theme, AngleTimer timer, Rectangle bounds, String remaining) {
        BufferedImage img = new BufferedImage(bounds.width, bounds.height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        theme.draw(g, timer, bounds, remaining);
        g.dispose();
        return img;
    }

    @Test
    void classicThemeRendersPixelIdenticalToPiePainter() {
        Rectangle[] boundsCases = {
                new Rectangle(0, 0, 640, 400),   // wide
                new Rectangle(0, 0, 400, 640),   // tall
                new Rectangle(0, 0, 400, 400),   // square
                new Rectangle(10, 20, 301, 199), // offset, odd sizes
        };
        double[] angles = {0, 45.5, 90, 359};
        ClassicTheme classic = new ClassicTheme();
        PiePainter painter = new PiePainter();

        for (Rectangle bounds : boundsCases) {
            for (double angle : angles) {
                BufferedImage viaTheme = render(classic, new RecordingTimer(angle, 120), bounds, "2m");
                BufferedImage viaPainter = new BufferedImage(bounds.width, bounds.height, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = viaPainter.createGraphics();
                painter.draw(g, new RecordingTimer(angle, 120), bounds, "2m");
                g.dispose();
                assertEquals(renderHash(viaPainter), renderHash(viaTheme),
                        "ClassicTheme must be pixel-identical to PiePainter for " + bounds + " @ " + angle);
            }
        }
    }

    @Test
    void classicThemeActuallyDrawsThePieAndReadout() {
        // not a blank canvas: pie pixels + white readout must be present
        BufferedImage img = render(new ClassicTheme(), new RecordingTimer(90, 120),
                new Rectangle(0, 0, 400, 400), "1m30s");
        int bright = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int rgb = img.getRGB(x, y);
                int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
                if (r > 100 && g > 100 && b > 100) bright++;
            }
        }
        assertTrue(bright > 500, "expected pie and readout pixels, found " + bright);
    }

    @Test
    void remainingTimeStringReachesThePainter() {
        // different strings must produce different output — proves pass-through
        Rectangle bounds = new Rectangle(0, 0, 400, 400);
        BufferedImage a = render(new ClassicTheme(), new RecordingTimer(90, 120), bounds, "7m33s");
        BufferedImage b = render(new ClassicTheme(), new RecordingTimer(90, 120), bounds, "9h");
        assertNotEquals(renderHash(a), renderHash(b), "remaining-time string must affect rendering");
    }

    @Test
    void classicThemeNeverMutatesTheTimer() {
        RecordingTimer timer = new RecordingTimer(180, 7);
        render(new ClassicTheme(), timer, new Rectangle(0, 0, 400, 400), "3m");
        for (String call : timer.calls) {
            assertFalse(call.equals("start") || call.equals("cancel") || call.equals("resume")
                            || call.equals("isCancelled"),
                    "ClassicTheme must not invoke mutating lifecycle calls, saw: " + timer.calls);
        }
        assertTrue(timer.calls.contains("getAngle"), "timer angle must be read");
        assertTrue(timer.calls.contains("determineColor"), "warning colors must come from the timer");
    }

    /** Cheap structural fingerprint: dimensions + full RGB scan. */
    private static String renderHash(BufferedImage img) {
        StringBuilder sb = new StringBuilder();
        sb.append(img.getWidth()).append('x').append(img.getHeight());
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                sb.append(Integer.toHexString(img.getRGB(x, y)));
            }
        }
        return sb.toString();
    }
}
