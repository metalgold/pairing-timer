package de.itoast.pairingtimer.theme;

import java.util.List;

/**
 * Ordered registry of the available themes — the single source for menu
 * order and theme resolution (data-model D4, research R1/R6; FR-002,
 * FR-010).
 *
 * <p>Guarantees (contract C6, D4):</p>
 * <ul>
 *   <li>{@link #list()} yields exactly the two themes in menu order:
 *       {@code Classic}, {@code Swiss};</li>
 *   <li>{@link #resolve(ThemeId)} never returns {@code null} and never
 *       throws for a valid id;</li>
 *   <li>the Swiss sprite availability probe runs once at construction
 *       (classloader lookup, {@code ImageIO.read} result non-null) and
 *       its result is cached — when the asset is missing or corrupt,
 *       {@code resolve(SWISS)} falls back to the Classic theme instead of
 *       failing (FR-010, SC-007). Classic is always available (pure code,
 *       no assets).</li>
 * </ul>
 */
public class ThemeCatalog {

    /** Menu order per FR-002 — exactly these two, Classic first. */
    private static final List<ThemeId> MENU_ORDER = List.of(ThemeId.CLASSIC, ThemeId.SWISS);

    private final Theme classic = new ClassicTheme();
    private final SwissTheme swiss;

    /** Cached availability probe result (C6 contributor rule). */
    private final boolean swissAvailable;

    /** Probes the bundled sprite once and caches the result. */
    public ThemeCatalog() {
        this(new SwissTheme());
    }

    /** Test seam (R7): inject a Swiss theme whose sprite cannot be read. */
    ThemeCatalog(SwissTheme swiss) {
        this.swiss = swiss;
        this.swissAvailable = swiss != null && swiss.isAvailable();
    }

    /**
     * The themes in menu order: {@code Classic}, {@code Swiss}
     * (FR-002 — exactly these two).
     */
    public List<ThemeId> list() {
        return MENU_ORDER;
    }

    /**
     * The theme instance for {@code id}. When Swiss was requested but its
     * sprite is unavailable, the Classic theme is returned instead
     * (FR-010, contract C6). Never {@code null}, never throws; a
     * {@code null} id resolves to Classic like every unknown value.
     */
    public Theme resolve(ThemeId id) {
        if (id == ThemeId.SWISS && swissAvailable) {
            return swiss;
        }
        return classic;
    }

    /** True iff the Swiss sprite could be loaded (cached probe input). */
    public boolean isSwissAvailable() {
        return swissAvailable;
    }
}
