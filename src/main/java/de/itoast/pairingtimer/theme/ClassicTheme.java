package de.itoast.pairingtimer.theme;

import de.itoast.pairingtimer.AngleTimer;
import de.itoast.pairingtimer.PiePainter;

import java.awt.Graphics2D;
import java.awt.Rectangle;

/**
 * The Classic theme: the app's original pie-chart presentation, frozen
 * exactly as it was before the themes feature (FR-004, research D5/R2).
 *
 * <p>This class holds a single {@link PiePainter} and delegates
 * {@link #draw(Graphics2D, AngleTimer, Rectangle, String)} to it with the
 * same arguments the panel used to pass directly (including the
 * remaining-time string, which the original design already rendered), so
 * the rendered pixels are byte-identical to the pre-themes design
 * (contract C2). The painter's self-managed {@code create()/dispose()}
 * copy keeps the antialiasing behaviour unchanged.</p>
 */
public class ClassicTheme implements Theme {

    private final PiePainter painter = new PiePainter();

    @Override
    public void draw(Graphics2D g2, AngleTimer angleTimer, Rectangle rectangle, String remainingTime) {
        painter.draw(g2, angleTimer, rectangle, remainingTime);
    }
}
