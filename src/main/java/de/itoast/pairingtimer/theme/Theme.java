package de.itoast.pairingtimer.theme;

import de.itoast.pairingtimer.AngleTimer;

import java.awt.Graphics2D;
import java.awt.Rectangle;

/**
 * Renders one frame of the timer in a specific visual presentation.
 *
 * <p>The rendering seam consumed by {@code TimerPanel} (research R1,
 * data-model D1): the panel holds exactly one current {@code Theme} and
 * {@code setTheme(Theme)} swaps it and repaints. Implementations:
 * {@code ClassicTheme} (the frozen existing design) and {@code SwissTheme}
 * (photo-realistic Swiss wristwatch).</p>
 *
 * <p>Contracts (data-model D1):</p>
 * <ul>
 *   <li><b>Pure rendering</b> — {@link #draw} MUST NOT mutate the given
 *       {@link AngleTimer} or any other state (FR-007). Themes read timer
 *       data ({@code getAngle()}, warning colors) only.</li>
 *   <li><b>Headless safety</b> — implementations MUST be safe to construct
 *       and draw without a display (Constitution IV), keeping every theme
 *       testable against a plain {@code BufferedImage}.</li>
 * </ul>
 */
public interface Theme {

    /**
     * Renders one frame of the timer in this theme's presentation.
     *
     * @param g2            the graphics context to draw into
     * @param timer         the timer to read state from — strictly read-only
     * @param bounds        the panel bounds the frame fills
     * @param remainingTime the human-readable remaining time ({@code TimeUtil} value)
     */
    void draw(Graphics2D g2, AngleTimer timer, Rectangle bounds, String remainingTime);
}