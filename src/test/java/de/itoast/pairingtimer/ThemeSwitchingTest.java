package de.itoast.pairingtimer;

import de.itoast.pairingtimer.menus.ThemeMenuItem;
import de.itoast.pairingtimer.theme.ClassicTheme;
import de.itoast.pairingtimer.theme.SwissTheme;
import de.itoast.pairingtimer.theme.ThemeCatalog;
import de.itoast.pairingtimer.theme.ThemeId;
import de.itoast.pairingtimer.theme.ThemeSettings;
import de.itoast.pairingtimer.theme.ThemeTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * T014 — the "switching never interrupts a session" guarantee
 * (contract C4, FR-003/FR-007): swapping themes on a live panel leaves
 * the running timer object untouched — same instance, same countdown,
 * same angle — while the rendering changes. Also the C6 fallback
 * behavior through the full menu path.
 *
 * <p>Runs headless: the assertions are on object identity and state,
 * never on pixels.</p>
 */
public class ThemeSwitchingTest {

    private TimerConfiguration timerConfiguration;
    private TimerPanel timerPanel;
    private ThemeCatalog themeCatalog;

    @BeforeEach
    void setUp() {
        timerConfiguration = new TimerConfiguration();
        timerPanel = new TimerPanel(timerConfiguration);
        themeCatalog = new ThemeCatalog();
    }

    @AfterEach
    void tearDown() {
        // stop any java.util.Timer thread started by a test
        if (!timerPanel.getTimer().isCancelled()) {
            timerPanel.getTimer().cancel();
        }
    }

    @Test
    void switchingThemeDoesNotReplaceTheTimer() {
        // C4: the running timer object is never swapped out
        AngleTimer before = timerPanel.getTimer();
        timerPanel.setTheme(themeCatalog.resolve(ThemeId.SWISS));
        AngleTimer after = timerPanel.getTimer();
        assertSame(before, after, "theme switching must not restart or replace the timer");
    }

    @Test
    void switchingThemeKeepsTheCountdownRunning() {
        // C4/FR-003: a running countdown keeps counting through the swap.
        // PairingTimer starts cancelled; toggle() resumes it (same as the
        // app's start path).
        timerPanel.toggle();
        AngleTimer running = timerPanel.getTimer();
        int secondsBefore = running.getSecondsLeft();
        assertEquals(timerConfiguration.getPairingDuration(), secondsBefore);

        timerPanel.setTheme(themeCatalog.resolve(ThemeId.SWISS));

        // no restart(): same timer instance, countdown not reset by the swap
        assertSame(running, timerPanel.getTimer(), "theme switching must not restart the timer");
        assertEquals(secondsBefore, running.getSecondsLeft());
    }

    @Test
    void switchingThemeKeepsConfigurationAndListener() {
        // C4: theme switching bypasses the configuration-change path —
        // the panel keeps its configuration object and does not notify.
        ConfiguationChangeListener marker = () -> {
            throw new AssertionError("theme switching must never notify the config listener");
        };
        timerConfiguration.setConfiguationChangeListener(marker);

        timerPanel.setTheme(themeCatalog.resolve(ThemeId.SWISS));
        timerPanel.setTheme(themeCatalog.resolve(ThemeId.CLASSIC));

        assertSame(timerConfiguration, timerPanel.getTimerConfiguration());
    }

    @Test
    void renderingChangesBetweenThemes() {
        // FR-005 + C3: the active presentation actually changes
        ClassicTheme classic = (ClassicTheme) timerPanel.getTheme();
        timerPanel.setTheme(themeCatalog.resolve(ThemeId.SWISS));
        assertInstanceOf(SwissTheme.class, timerPanel.getTheme());
        assertNotSame(classic, timerPanel.getTheme());

        timerPanel.setTheme(themeCatalog.resolve(ThemeId.CLASSIC));
        assertInstanceOf(ClassicTheme.class, timerPanel.getTheme());
        // classic is the pure-code theme — always the same instance from the catalog
        assertSame(themeCatalog.resolve(ThemeId.CLASSIC), timerPanel.getTheme());
    }

    @Test
    void menuPathSelectsAndAppliesTheme() {
        // FR-001/FR-003 via the menu item path: action applies, check follows;
        // T015: the selection is persisted (best-effort save of the id).
        ThemeSettings settings = mock(ThemeSettings.class);
        var classicItem = new ThemeMenuItem(ThemeId.CLASSIC, timerPanel, themeCatalog, settings);
        var swissItem = new ThemeMenuItem(ThemeId.SWISS, timerPanel, themeCatalog, settings);

        assertTrue(classicItem.isSelected(), "Classic is checked by default");
        assertFalse(swissItem.isSelected());

        swissItem.doClick();
        assertInstanceOf(SwissTheme.class, timerPanel.getTheme());
        assertTrue(swissItem.isSelected(), "Swiss is checked after selection");
        assertFalse(classicItem.isSelected());
        verify(settings).save(ThemeId.SWISS);

        classicItem.doClick();
        assertInstanceOf(ClassicTheme.class, timerPanel.getTheme());
        assertTrue(classicItem.isSelected());
        assertFalse(swissItem.isSelected());
        verify(settings).save(ThemeId.CLASSIC);
    }

    @Test
    void swissMenuItemFallsBackToClassicWhenSpriteMissing() {
        // C6 through the menu path: an unavailable sprite resolves to
        // Classic, and the menu check reflects what is actually rendered.
        // The user's choice is still persisted (the fallback is a render
        // concern, not a preference one).
        ThemeCatalog broken = ThemeTestSupport.catalogWithUnavailableSwiss();
        ThemeSettings settings = mock(ThemeSettings.class);
        var swissItem = new ThemeMenuItem(ThemeId.SWISS, timerPanel, broken, settings);

        swissItem.doClick();

        assertInstanceOf(ClassicTheme.class, timerPanel.getTheme());
        assertTrue(swissItem.isSelected(), "Swiss item stays checked because the panel renders Classic — the fallback");
        verify(settings).save(ThemeId.SWISS);
    }
}
