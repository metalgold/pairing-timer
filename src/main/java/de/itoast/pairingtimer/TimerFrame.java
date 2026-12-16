package de.itoast.pairingtimer;

import de.itoast.pairingtimer.menus.MaxPairingSessionsBeforePauseMenuItem;
import de.itoast.pairingtimer.menus.MaxPairingSessionsMenuItem;
import de.itoast.pairingtimer.menus.PairingDurationMenuItem;
import de.itoast.pairingtimer.menus.PauseDurationMenuItem;
import de.itoast.pairingtimer.menus.ThemeMenuItem;
import de.itoast.pairingtimer.theme.ThemeCatalog;
import de.itoast.pairingtimer.theme.ThemeId;
import de.itoast.pairingtimer.theme.ThemeSettings;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

public class TimerFrame extends JFrame implements ConfiguationChangeListener {
    private final TimerPanel timerPanel;
    private TimerConfiguration timerConfiguration;
    /** The window actually shown to the user (the outer JFrame is never displayed). */
    private final JFrame frame;
    private final ThemeCatalog themeCatalog = new ThemeCatalog();
    private final ThemeSettings themeSettings = ThemeSettings.forApp();

    /**
     * @param indicator the tray status indicator, or {@code null} when the tray
     *                  is unavailable (contract C6): with {@code null} — or an
     *                  indicator that never made it into the tray — the frame
     *                  keeps today's {@code EXIT_ON_CLOSE} behaviour (the
     *                  FR-007 degradation path, invariant I1).
     */
    public TimerFrame(final TimerPanel timerPanel, TimerConfiguration timerConfiguration,
                      TrayStatusIndicator indicator) throws HeadlessException {
        timerConfiguration.setConfiguationChangeListener(this);
        this.timerConfiguration = timerConfiguration;
        this.frame = new JFrame("Pairing Timer");
        frame.setMinimumSize(new Dimension(400, 400));
        frame.getSize().setSize(400, 400);
        frame.setResizable(true);
        frame.setDefaultCloseOperation(closeOperationFor(indicator));
        frame.setLayout(new BorderLayout());
        this.timerPanel = timerPanel;
        this.timerPanel.setSize(400, 400);
        frame.add(this.timerPanel, BorderLayout.CENTER);

        addMenuBarTo(frame);

        frame.pack();
        frame.setVisible(true);
        frame.setLocationRelativeTo(null);
        frame.setAlwaysOnTop(true);
    }

    /**
     * Close operation per contract C6: {@code HIDE_ON_CLOSE} only when a tray
     * indicator was created successfully (the app then lives on in the tray —
     * Story 3, FR-006); otherwise the original {@code EXIT_ON_CLOSE}.
     */
    static int closeOperationFor(TrayStatusIndicator indicator) {
        return indicator != null && indicator.isRunning()
                ? WindowConstants.HIDE_ON_CLOSE
                : WindowConstants.EXIT_ON_CLOSE;
    }

    /**
     * Shows and focuses the main window again (contract C6, T015): the tray's
     * "Show window" action targets this. The frame is hidden — not disposed —
     * while the indicator keeps the app alive, and it is always-on-top, so all
     * three steps are required for a reliable restore (research R5).
     */
    public void restore() {
        frame.setVisible(true);
        frame.toFront();
        frame.setState(Frame.NORMAL);
    }

    /**
     * The window shown to the user (package-private test seam: the close
     * operation and {@link #restore()} act on it; production code never needs
     * it — the app holds the {@code TimerFrame} reference).
     */
    JFrame window() {
        return frame;
    }

    private void addMenuBarTo(JFrame frame) {
        JMenuBar menuBar = new JMenuBar();
        addSettingsMenuTo(menuBar);
        addThemeMenuTo(menuBar);
        frame.setJMenuBar(menuBar);
    }

    /**
     * Top-level Theme menu, sibling of Settings (research R6, contract C1):
     * one {@link ThemeMenuItem} per catalog entry in menu order
     * (Classic, Swiss — FR-002) inside a {@code ButtonGroup}; the active
     * theme is checked via the item's live {@code isSelected()} (FR-011)
     * and selection applies immediately (FR-003). The Settings menu above
     * stays untouched (C1 regression guard).
     */
    private void addThemeMenuTo(JMenuBar menuBar) {
        JMenu theme = new JMenu("Theme");
        ButtonGroup group = new ButtonGroup();
        for (ThemeId themeId : themeCatalog.list()) {
            ThemeMenuItem item = new ThemeMenuItem(themeId, timerPanel, themeCatalog, themeSettings);
            group.add(item);
            theme.add(item);
        }
        menuBar.add(theme);
    }

    private void addSettingsMenuTo(JMenuBar menuBar) {
        JMenu settings = new JMenu("Settings");

        final JMenuItem menuItem;
        menuItem = new JMenuItem("Start timer");
        ActionListener action = new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                timerPanel.toggle();
                menuItem.setText(timerPanel.getToggleText());
            }
        };

        menuItem.addActionListener(action);
        menuItem.setEnabled(true);
        settings.add(menuItem);


        addPairingDurationSection(settings);
        addPauseDurationSection(settings);
        addPauseSection(settings);
        addMaxPairingSessionsSection(settings);
        menuBar.add(settings);
    }

    private void addMaxPairingSessionsSection(JMenu settings) {
        settings.add(new JSeparator());
        settings.add(new JLabel("Max Pairing sessions..."));

        ButtonGroup group = new ButtonGroup();

        MaxPairingSessionsMenuItem item = new MaxPairingSessionsMenuItem(timerConfiguration);
        group.add(item);
        settings.add(item);

        for (int i=1;i<=6;i++) {
            item = new MaxPairingSessionsMenuItem(i, timerConfiguration);
            group.add(item);
            settings.add(item);
        }

    }

    private void addPauseSection(JMenu settings) {
        settings.add(new JSeparator());
        settings.add(new JLabel("Pause after..."));

        ButtonGroup group = new ButtonGroup();

        for (int i=1;i<=6;i++) {
            MaxPairingSessionsBeforePauseMenuItem item = new MaxPairingSessionsBeforePauseMenuItem(i, timerConfiguration);
            group.add(item);
            settings.add(item);
        }

    }

    private void addPauseDurationSection(JMenu settings) {
        settings.add(new JSeparator());
        settings.add(new JLabel("Pause duration"));

        ButtonGroup group = new ButtonGroup();

        for (int i = 1; i <= 5; i++) {
            PauseDurationMenuItem item = new PauseDurationMenuItem(i * 5, timerConfiguration);
            settings.add(item);
            group.add(item);
        }
    }

    private void addPairingDurationSection(JMenu settings) {
        settings.add(new JSeparator());
        settings.add(new JLabel("Pairing duration"));

        int[] minutes = {10, 15, 20, 25};


        ButtonGroup group = new ButtonGroup();

        for (int minute : minutes) {
            PairingDurationMenuItem menuItem = new PairingDurationMenuItem(minute, timerConfiguration);
            settings.add(menuItem);
            group.add(menuItem);
        }
    }

    @Override
    public void notifyAboutConfigurationChange() {
        timerPanel.restart();
    }
}
