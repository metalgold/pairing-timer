package de.itoast.pairingtimer.theme;

/**
 * Test-only bridge exposing the package-private seam of
 * {@link ThemeCatalog}/{@link SwissTheme} to tests in other packages
 * (e.g. {@code ThemeSwitchingTest} in the root package).
 */
public final class ThemeTestSupport {

    private ThemeTestSupport() {
    }

    /** A catalog whose Swiss sprite cannot be read (C6 fallback path). */
    public static ThemeCatalog catalogWithUnavailableSwiss() {
        return new ThemeCatalog(new SwissTheme(null));
    }
}
