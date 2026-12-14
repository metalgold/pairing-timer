package de.itoast.pairingtimer.menus;

import de.itoast.pairingtimer.TimerPanel;
import de.itoast.pairingtimer.theme.ThemeCatalog;
import de.itoast.pairingtimer.theme.ThemeId;

import javax.swing.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Objects;

/**
 * One entry of the Theme menu (data-model D7, research R6): a
 * {@code JRadioButtonMenuItem} that applies its theme to the panel on
 * selection. Mirrors the {@link PauseDurationMenuItem} pattern —
 * {@code getText()}/{@code isSelected()} are overridden and the action
 * listener is wired in the constructor.
 *
 * <p>The action is purely visual (contract C4/R5): it resolves the theme
 * through the {@link ThemeCatalog} and calls {@link TimerPanel#setTheme},
 * which repaints. It NEVER calls {@code restart()} or the
 * {@code ConfiguationChangeListener} path, so a running countdown keeps
 * going untouched (FR-003/FR-007). Persistence ({@code ThemeSettings.save})
 * is added on top by US2 task T015.</p>
 */
public class ThemeMenuItem extends JRadioButtonMenuItem {

    private final ThemeId themeId;
    private final TimerPanel timerPanel;
    private final ThemeCatalog themeCatalog;

    public ThemeMenuItem(final ThemeId themeId, final TimerPanel timerPanel, final ThemeCatalog themeCatalog) {
        this.themeId = Objects.requireNonNull(themeId, "themeId");
        this.timerPanel = Objects.requireNonNull(timerPanel, "timerPanel");
        this.themeCatalog = Objects.requireNonNull(themeCatalog, "themeCatalog");
        addActionListener(createAction());
    }

    @Override
    public String getText() {
        // Null guard: Swing calls getText() during super() construction,
        // before this.themeId is assigned.
        return themeId == null ? "" : themeId.getDisplayName();
    }

    /**
     * True iff this item's theme is the panel's current theme (FR-011).
     *
     * <p>Compares the resolved presentation's class rather than instance
     * identity: the panel's theme may have been applied from a different
     * catalog instance (startup resolution in {@code App} vs. this menu),
     * yet be exactly the same presentation — including the C6 fallback
     * where an unavailable Swiss resolves to Classic.</p>
     */
    @Override
    public boolean isSelected() {
        // Null guard: Swing calls isSelected() during super() construction,
        // before the fields are assigned; fall back to the model state then.
        if (timerPanel == null || themeCatalog == null) {
            return super.isSelected();
        }
        return timerPanel.getTheme().getClass() == themeCatalog.resolve(themeId).getClass();
    }

    private ActionListener createAction() {
        return new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                // Rendering-only swap + repaint; never restart() (C4).
                timerPanel.setTheme(themeCatalog.resolve(themeId));
            }
        };
    }
}
