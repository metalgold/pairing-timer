package de.itoast.pairingtimer;

import de.itoast.pairingtimer.theme.ThemeCatalog;
import de.itoast.pairingtimer.theme.ThemeSettings;

public class App {

    public static void main(String[] args) throws InterruptedException {
        loadUIWith(TimerConfiguration.configure(args));
    }

    private static void loadUIWith(TimerConfiguration timerConfiguration) {
        TimerPanel timerPanel = new TimerPanel(timerConfiguration);
        // Startup theme resolution (T016, contract C5): the saved
        // preference is applied before the frame is shown. load() is
        // tolerant (missing/unknown/corrupt value or unreadable store ->
        // Classic, never throws) and resolve() never returns null, so no
        // error path exists here (FR-009, SC-007).
        timerPanel.setTheme(new ThemeCatalog().resolve(ThemeSettings.forApp().load()));
        new TimerFrame(timerPanel, timerConfiguration);
    }

}
