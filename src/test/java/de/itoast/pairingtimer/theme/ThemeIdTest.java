package de.itoast.pairingtimer.theme;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ThemeIdTest {

    @Test
    public void shouldMapIdsAndDisplayNames() {
        assertEquals("classic", ThemeId.CLASSIC.getId());
        assertEquals("Classic", ThemeId.CLASSIC.getDisplayName());
        assertEquals("swiss", ThemeId.SWISS.getId());
        assertEquals("Swiss", ThemeId.SWISS.getDisplayName());
    }

    @Test
    public void shouldUseLowercaseAsciiIds() {
        for (ThemeId themeId : ThemeId.values()) {
            assertTrue(themeId.getId().matches("[a-z]+"),
                    "id must be lowercase ASCII: " + themeId.getId());
        }
    }

    @Test
    public void shouldResolveExactIds() {
        assertEquals(ThemeId.CLASSIC, ThemeId.fromString("classic"));
        assertEquals(ThemeId.SWISS, ThemeId.fromString("swiss"));
    }

    @Test
    public void shouldFallBackToClassicForNull() {
        assertEquals(ThemeId.CLASSIC, ThemeId.fromString(null));
    }

    @Test
    public void shouldFallBackToClassicForEmptyString() {
        assertEquals(ThemeId.CLASSIC, ThemeId.fromString(""));
    }

    @Test
    public void shouldFallBackToClassicForUnknownValue() {
        assertEquals(ThemeId.CLASSIC, ThemeId.fromString("banana"));
        assertEquals(ThemeId.CLASSIC, ThemeId.fromString(" classic"));
    }

    @Test
    public void shouldFallBackToClassicForWrongCase() {
        assertEquals(ThemeId.CLASSIC, ThemeId.fromString("CLASSIC"));
        assertEquals(ThemeId.CLASSIC, ThemeId.fromString("Swiss"));
        assertEquals(ThemeId.CLASSIC, ThemeId.fromString("SWISS"));
    }
}