package de.itoast.pairingtimer.theme;

import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * T013 — the catalog contract (data-model D4, contracts C6): menu order,
 * resolution guarantees, and the Swiss-unavailable fallback.
 */
public class ThemeCatalogTest {

    @Test
    void listHoldsExactlyClassicThenSwiss() {
        // FR-002: exactly these two themes, in this order
        assertEquals(List.of(ThemeId.CLASSIC, ThemeId.SWISS), new ThemeCatalog().list());
    }

    @Test
    void classicAlwaysResolves() {
        ThemeCatalog catalog = new ThemeCatalog();
        assertInstanceOf(ClassicTheme.class, catalog.resolve(ThemeId.CLASSIC));
    }

    @Test
    void swissResolvesWhenSpriteAvailable() {
        ThemeCatalog catalog = new ThemeCatalog();
        // the bundled sprite ships with the build, so Swiss is available
        assertTrue(catalog.isSwissAvailable(), "bundled watch-dial.png must load");
        assertInstanceOf(SwissTheme.class, catalog.resolve(ThemeId.SWISS));
    }

    @Test
    void unavailableSwissFallsBackToClassic() {
        // R7 test seam: a Swiss theme whose sprite cannot be read
        ThemeCatalog catalog = new ThemeCatalog(new SwissTheme(null));
        assertFalse(catalog.isSwissAvailable());

        Theme resolved = catalog.resolve(ThemeId.SWISS);
        assertNotNull(resolved);
        assertInstanceOf(ClassicTheme.class, resolved);
        assertInstanceOf(ClassicTheme.class, catalog.resolve(ThemeId.CLASSIC));
    }

    @Test
    void resolveIsStableAcrossCalls() {
        ThemeCatalog catalog = new ThemeCatalog();
        assertSame(catalog.resolve(ThemeId.CLASSIC), catalog.resolve(ThemeId.CLASSIC));
        assertSame(catalog.resolve(ThemeId.SWISS), catalog.resolve(ThemeId.SWISS));
    }

    @Test
    void resolveNeverReturnsNullNorThrows() {
        ThemeCatalog unavailable = new ThemeCatalog(new SwissTheme(null));
        for (ThemeId id : ThemeId.values()) {
            assertNotNull(unavailable.resolve(id));
            assertNotNull(new ThemeCatalog().resolve(id));
        }
        // even a null id degrades to Classic instead of throwing (D4 tolerance)
        assertNotNull(unavailable.resolve(null));
    }
}
