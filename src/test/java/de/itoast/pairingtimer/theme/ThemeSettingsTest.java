package de.itoast.pairingtimer.theme;

import org.junit.jupiter.api.Test;

import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

public class ThemeSettingsTest {

    private final Preferences node = mock(Preferences.class);
    private final ThemeSettings themeSettings = new ThemeSettings(node);

    @Test
    public void shouldRoundTripClassic() {
        themeSettings.save(ThemeId.CLASSIC);
        verify(node).put(ThemeSettings.KEY, "classic");

        given(node.get(ThemeSettings.KEY, null)).willReturn("classic");
        assertEquals(ThemeId.CLASSIC, themeSettings.load());
    }

    @Test
    public void shouldRoundTripSwiss() {
        themeSettings.save(ThemeId.SWISS);
        verify(node).put(ThemeSettings.KEY, "swiss");

        given(node.get(ThemeSettings.KEY, null)).willReturn("swiss");
        assertEquals(ThemeId.SWISS, themeSettings.load());
    }

    @Test
    public void shouldReturnClassicWhenValueIsMissing() {
        given(node.get(ThemeSettings.KEY, null)).willReturn(null);
        assertEquals(ThemeId.CLASSIC, themeSettings.load());
    }

    @Test
    public void shouldReturnClassicWhenValueIsCorrupt() {
        given(node.get(ThemeSettings.KEY, null)).willReturn("banana");
        assertEquals(ThemeId.CLASSIC, themeSettings.load());
    }

    @Test
    public void shouldReturnClassicWhenBackingStoreIsUnreadable() {
        given(node.get(ThemeSettings.KEY, null)).willThrow(new IllegalStateException("unreadable"));
        assertEquals(ThemeId.CLASSIC, themeSettings.load());
    }

    @Test
    public void shouldNotThrowWhenSaveFails() {
        doThrow(new IllegalStateException("unwritable")).when(node).put(ThemeSettings.KEY, "swiss");
        assertDoesNotThrow(() -> themeSettings.save(ThemeId.SWISS));
    }
}