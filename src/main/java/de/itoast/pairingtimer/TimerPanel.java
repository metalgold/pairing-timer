package de.itoast.pairingtimer;

import de.itoast.pairingtimer.theme.ClassicTheme;
import de.itoast.pairingtimer.theme.Theme;

import javax.swing.*;
import java.awt.*;
import java.util.Objects;

public class TimerPanel extends JPanel {
    private Theme theme = new ClassicTheme();
    private AngleTimer timer;
    private TimerConfiguration timerConfiguration;

    public TimerPanel(final TimerConfiguration timerConfiguration) {
        this.timerConfiguration = timerConfiguration;
        timer = new PairingTimer(timerConfiguration, this);
        this.setLayout(new BorderLayout());
        this.setDoubleBuffered(true);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        theme.draw((Graphics2D) graphics, timer, this.getBounds(), TimeUtil.remainingTimeToString(timer.getSecondsLeft()));
    }

    /**
     * Swaps the rendering theme and repaints (research R1/R5, contract C4).
     * Purely visual: the running {@link AngleTimer} is never touched — no
     * {@code restart()}, no configuration-change notification (FR-003/FR-007).
     */
    public void setTheme(Theme theme) {
        this.theme = Objects.requireNonNull(theme, "theme");
        repaint();
    }

    /** The currently active rendering theme. */
    public Theme getTheme() {
        return theme;
    }

    public void setTimer(AngleTimer timer) {
        this.timer = timer;
    }

    /** The timer currently driving this panel (read for tests/inspection). */
    public AngleTimer getTimer() {
        return timer;
    }

    /** The configuration this panel was created with (read for tests/inspection). */
    public TimerConfiguration getTimerConfiguration() {
        return timerConfiguration;
    }

    public void toggle() {
        if (this.timer.isCancelled()) {
            this.timer = timer.resume();
        } else {
            this.timer.cancel();
        }
    }

    public String getToggleText() {
        return this.timer.isCancelled() ? "Start timer" : "Stop timer";
    }

    public void restart() {
        if (this.timer.isCancelled()) {
            this.timer = new PairingTimer(timerConfiguration, this);
        } else {
            this.timer.cancel();
            this.timer = new PairingTimer(timerConfiguration, this);
            this.timer.start();
        }
    }
}
