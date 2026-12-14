package de.itoast.pairingtimer.theme;

/**
 * Stable identifiers of the available themes, used for persistence and menu
 * wiring (data-model D2).
 *
 * <p>Ids are lowercase ASCII and are the only persisted value (key
 * {@code selectedTheme}, D3/D8). Display names are UI strings and are never
 * persisted.</p>
 */
public enum ThemeId {

    /** The existing design, frozen (FR-004); the default on first launch or invalid value. */
    CLASSIC("classic", "Classic"),

    /** Photo-realistic Swiss wristwatch presentation (FR-005). */
    SWISS("swiss", "Swiss");

    private final String id;
    private final String displayName;

    ThemeId(String id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    /** The stable, persisted identifier of this theme (lowercase ASCII). */
    public String getId() {
        return id;
    }

    /** The human-readable menu label of this theme. */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * Tolerantly resolves a stored or user-supplied value to a theme (D2).
     *
     * <p>Exact id match returns the corresponding constant; anything else —
     * {@code null}, empty, unknown, or wrong case (handled as unknown) —
     * returns {@link #CLASSIC} (FR-009/FR-010). Never throws.</p>
     *
     * @param value the raw value, e.g. read from {@code java.util.prefs}
     * @return the matching theme, or {@code CLASSIC} for any non-exact match
     */
    public static ThemeId fromString(String value) {
        if (value != null) {
            for (ThemeId themeId : values()) {
                if (themeId.id.equals(value)) {
                    return themeId;
                }
            }
        }
        return CLASSIC;
    }
}