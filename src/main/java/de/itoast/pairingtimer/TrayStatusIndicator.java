package de.itoast.pairingtimer;

import java.awt.AWTException;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * The OS status-area indicator (007 contract C1, T007): the app's single
 * presence in the platform tray — macOS menu bar, Windows notification area,
 * or an XEmbed Linux tray (research R1). Composes the four foundational
 * classes: {@link TimerStateResolver} (C3) derives the state,
 * {@link TrayIconRenderer} (C4) renders the glyph, {@link SystemTrayProbe}
 * (C2) answers availability, and this class owns the lifecycle, the popup,
 * and the tooltip.
 *
 * <p>All platform contact goes through injected seams — the availability
 * {@link BooleanSupplier} and the panel itself — so unit tests drive the
 * whole class on a headless JVM without ever touching the real
 * {@link SystemTray} (Constitution Principle IV, tasks.md path conventions).
 *
 * <p>Lifecycle (C1, C5):</p>
 * <ul>
 *   <li>{@link #start()} creates and adds the icon. When the availability
 *       supplier says {@code false} it is a silent no-op — no icon, no
 *       exception, no partial state (FR-007). Any unexpected failure while
 *       building or adding the icon degrades the same way.</li>
 *   <li>{@link #stop()} removes the icon from the tray; calling it twice is
 *       safe (C5 I1 — idempotent, never throws).</li>
 *   <li>{@link #isRunning()} answers whether {@code start()} actually added
 *       an icon; {@code TimerFrame} uses this to pick between
 *       {@code HIDE_ON_CLOSE} and {@code EXIT_ON_CLOSE} (contract C6).</li>
 * </ul>
 *
 * <p>Popup menu (C1, FR-005, Story 2 Option B): exactly three items, in
 * order — the start/pause toggle, restore main window, exit app. No other
 * item exists; full menu parity with the main window is never added (I3).
 * The toggle item delegates to {@link TimerPanel#toggle()} — the identical
 * code path as the window's Settings button (research R5) — and its label
 * always mirrors {@link TimerPanel#getToggleText()}, never a duplicated
 * string.</p>
 *
 * <p>Updates are push-based (C7, research R4): {@link #onStateChanged()}
 * re-resolves the state from the panel's <em>current</em> timer object (the
 * state is never cached — {@code resume()} replaces the instance, I4),
 * re-reads the <em>current</em> theme (008 C5 — a mid-run switch rides this
 * same path), re-renders the icon, and refreshes tooltip and toggle label.
 * Nothing is ever scheduled or polled: once the sequence reaches
 * {@link TimerState#ENDED} the timer stops ticking, so no further refresh
 * work happens on its own — and a call that does arrive (e.g. after a
 * restart) still re-resolves, so the indicator can never drift out of sync.</p>
 *
 * <p>Tooltip (FR-009, C1): the current remaining time via
 * {@link TimeUtil#remainingTimeToString(int)}, read fresh on every refresh.
 * At 0 seconds that formats to the empty string, which is rendered as an
 * empty tooltip — never {@code "null"}, never a crash.</p>
 *
 * <p>Exit ordering (C5, T019): the exit action runs {@link #stop()} to
 * completion <em>before</em> the {@code exitRequested} callback fires (the
 * app wires {@code System.exit(0)} there) — icon removal first, process exit
 * last, because the AWT EDT is non-daemon (research R5).</p>
 */
public class TrayStatusIndicator {

    /** Label of the restore item (spec FR-005 action 2; quickstart). */
    static final String RESTORE_LABEL = "Show window";

    /** Label of the exit item (spec FR-005 action 3; quickstart). */
    static final String EXIT_LABEL = "Exit";

    private final TimerPanel panel;
    private final BooleanSupplier availability;
    private final int size;

    /** Non-null only between a successful {@link #start()} and {@link #stop()}. */
    private SystemTray tray;
    private TrayIcon trayIcon;
    /** The popup's toggle item, kept label-synced from {@link TimerPanel#getToggleText()}. */
    private MenuItem toggleMenuItem;
    private boolean running;

    /** Observational hook fired after the internal toggle completed (see {@link #handleToggle()}). */
    private Runnable toggleRequested;
    /** Target of the restore item; the app wires this to {@code TimerFrame.restore()} (T015). */
    private Runnable restoreRequested;
    /** Target of the exit item; the app wires {@code System.exit(0)} here (T019). */
    private Runnable exitRequested;

    /**
     * @param panel        the timer panel whose state the indicator mirrors (never mutated directly)
     * @param availability the injected availability seam (C2 probe in production); {@code false} degrades
     *                     every indicator action to a silent no-op (FR-007)
     * @param size         the icon edge length in pixels; must be positive
     * @throws IllegalArgumentException if {@code size} is not positive
     * @throws NullPointerException     if {@code panel} or {@code availability} is {@code null}
     */
    public TrayStatusIndicator(TimerPanel panel, BooleanSupplier availability, int size) {
        this.panel = Objects.requireNonNull(panel, "panel");
        this.availability = Objects.requireNonNull(availability, "availability");
        if (size <= 0) {
            throw new IllegalArgumentException("icon size must be positive, got " + size);
        }
        this.size = size;
    }

    // ------------------------------------------------------------------
    // Lifecycle (C1, C5)
    // ------------------------------------------------------------------

    /**
     * Creates the tray icon — image, tooltip, and three-item popup — and adds
     * it to the system tray with image autosizing disabled and the render
     * size compensated for the desktop's UI scale, so the host blits exactly
     * {@code size × size} device pixels into its slot (contract C1 pixel
     * mapping, platform note). Silent no-op when {@code availability.get()}
     * is {@code false} (FR-007); any failure while building or adding the
     * icon degrades the same way: no icon, no exception, no partial state.
     * Calling this on an already-running indicator is a no-op.
     */
    public void start() {
        if (running || !availability.getAsBoolean()) {
            return;
        }
        try {
            TimerState state = resolveState();
            BufferedImage image = TrayIconRenderer.render(panel.getTheme(), state, angleDegrees(),
                    effectiveIconSize(size));
            PopupMenu popup = buildPopupMenu();
            TrayIcon icon = new TrayIcon(image, tooltipFor(), popup);
            // Pixel mapping (contract C1, platform notes): two JDK behaviors
            // would otherwise magnify and clip the glyph on XEmbed hosts —
            // the default autosize stretches the image onto the fixed 24×24
            // tray canvas, and the tray canvas's Graphics carries a
            // sun.java2d.uiScale transform that blits the image again at
            // uiScale× size. Disabling autosize plus rendering at
            // size/uiScale (see effectiveIconSize) makes the host draw the
            // image at exactly size×size device pixels.
            icon.setImageAutoSize(false);
            SystemTray systemTray = SystemTray.getSystemTray();
            systemTray.add(icon);
            // Only commit state once the icon is really in the tray — no partial state.
            this.tray = systemTray;
            this.trayIcon = icon;
            this.toggleMenuItem = popup.getItem(0);
            this.running = true;
        } catch (AWTException | RuntimeException e) {
            // Degrade silently (C2/FR-007): HeadlessException, unsupported-desktop
            // errors, and tray-add failures all land here. No icon, no exception.
        }
    }

    /**
     * Removes the icon from the tray. Idempotent (C5 I1): repeated calls never
     * throw, and calls on a never-started or already-stopped indicator are
     * no-ops. After this returns, {@link #onStateChanged()} does nothing.
     */
    public void stop() {
        TrayIcon icon = this.trayIcon;
        SystemTray systemTray = this.tray;
        this.trayIcon = null;
        this.tray = null;
        this.toggleMenuItem = null;
        this.running = false;
        if (icon != null && systemTray != null) {
            try {
                systemTray.remove(icon);
            } catch (RuntimeException e) {
                // C5 I1: stop() never throws, even if the tray is already gone.
            }
        }
    }

    /**
     * {@code true} only if {@link #start()} actually added an icon.
     * {@code TimerFrame} consults this to choose {@code HIDE_ON_CLOSE}
     * (indicator present) versus {@code EXIT_ON_CLOSE} (degraded, C6).
     */
    public boolean isRunning() {
        return running;
    }

    // ------------------------------------------------------------------
    // Update propagation (C7, research R4)
    // ------------------------------------------------------------------

    /**
     * Push-based refresh: re-resolves the state from the panel's current timer
     * object (never cached — I4), re-reads the active theme and the countdown
     * angle fresh (data-model Entity 2 / Entity 1 — nothing that can go stale
     * exists, contract C5 I1), re-renders the icon, and refreshes tooltip and
     * toggle label. Invoked on every timer transition (user toggle, automatic
     * phase change, restart, configuration change — and, via the repaint hook,
     * every theme switch). Does nothing when the indicator is not running.
     *
     * <p>Nothing is scheduled or polled: after {@link TimerState#ENDED} the
     * timer stops ticking, so no refresh work happens on its own (C7); a call
     * that does arrive still re-resolves, so a restart after ENDED is reflected.
     * Callers off the EDT should dispatch via {@code SwingUtilities.invokeLater}
     * (the app's repaint hook does — T010).</p>
     *
     * <p>The image update is guarded (008 C7): a platform {@link TrayIcon}
     * that rejects frequent {@code setImage} calls with a {@link
     * RuntimeException} keeps the <em>previous</em> icon — no user-visible
     * error, no EDT crash — while the tooltip and toggle label stay in sync.
     * This extends 007's silent-degradation pattern from creation time
     * ({@link #start()}) to refresh time.</p>
     */
    public void onStateChanged() {
        if (!running) {
            return;
        }
        try {
            trayIcon.setImage(TrayIconRenderer.render(panel.getTheme(), resolveState(), angleDegrees(),
                    effectiveIconSize(size)));
        } catch (RuntimeException e) {
            // Passive/active degradation (C7 I1/I2): the host kept the
            // previous image — nothing to do, nothing to report.
        }
        trayIcon.setToolTip(tooltipFor());
        syncToggleLabel();
    }

    // ------------------------------------------------------------------
    // Popup menu (C1: exactly three actions, in this order)
    // ------------------------------------------------------------------

    /**
     * One popup-menu entry: its label and its dispatch target. The production
     * {@link #buildPopupMenu()} maps these one-to-one onto real
     * {@link MenuItem}s, and the headless tests assert against the very same
     * model — structure, order, labels, and dispatch — without constructing
     * any AWT component.
     */
    record MenuEntry(String label, Runnable action) {
    }

    /**
     * The popup menu as data: exactly three entries, in contract order —
     * (1) start/pause toggle labelled from the panel, (2) restore main window,
     * (3) exit app (C1, I3, FR-005). Single source of truth for both the real
     * menu and the headless tests.
     */
    List<MenuEntry> menuEntries() {
        return List.of(
                new MenuEntry(panel.getToggleText(), this::handleToggle),
                new MenuEntry(RESTORE_LABEL, this::handleRestore),
                new MenuEntry(EXIT_LABEL, this::handleExit));
    }

    private PopupMenu buildPopupMenu() {
        PopupMenu popup = new PopupMenu();
        for (MenuEntry entry : menuEntries()) {
            MenuItem item = new MenuItem(entry.label());
            item.addActionListener(e -> entry.action().run());
            popup.add(item);
        }
        return popup;
    }

    // ------------------------------------------------------------------
    // Action handlers (T014, T015, T019)
    // ------------------------------------------------------------------

    /**
     * Toggle item: delegates to {@link TimerPanel#toggle()} — the identical
     * code path as the window's Settings button, never duplicated logic
     * (research R5, T014) — then refreshes icon, tooltip, and menu label.
     * The {@code toggleRequested} callback (if set) fires afterwards as an
     * observational hook for the caller.
     */
    void handleToggle() {
        panel.toggle();
        onStateChanged();
        if (toggleRequested != null) {
            toggleRequested.run();
        }
    }

    /**
     * Restore item: invokes the injected restore callback, which the app wires
     * to {@code TimerFrame.restore()} (C6, T015). Without a callback this is a
     * no-op — the indicator never assumes frame ownership.
     */
    void handleRestore() {
        if (restoreRequested != null) {
            restoreRequested.run();
        }
    }

    /**
     * Exit item (C5, T019): runs {@link #stop()} to completion — icon removed
     * from the tray first — and only then invokes the exit callback (the app
     * wires {@code System.exit(0)} there). Exit happens only through this
     * guarded action; no other code path calls {@code System.exit}.
     */
    void handleExit() {
        stop();
        if (exitRequested != null) {
            exitRequested.run();
        }
    }

    // ------------------------------------------------------------------
    // Callbacks exposed to the caller (T007)
    // ------------------------------------------------------------------

    /** Sets the observational callback fired after an internal toggle (see {@link #handleToggle()}). */
    public void setToggleRequested(Runnable callback) {
        this.toggleRequested = callback;
    }

    /** Sets the restore item's target (app wires {@code TimerFrame.restore()}, T015). */
    public void setRestoreRequested(Runnable callback) {
        this.restoreRequested = callback;
    }

    /** Sets the exit item's target (app wires {@code System.exit(0)}, T019). Runs only after {@link #stop()}. */
    public void setExitRequested(Runnable callback) {
        this.exitRequested = callback;
    }

    // ------------------------------------------------------------------
    // Internals
    // ------------------------------------------------------------------

    /** Re-resolves from the panel's current timer + configuration — never cached (C7 I2, C1 I4). */
    private TimerState resolveState() {
        return TimerStateResolver.resolve(panel.getTimer(), panel.getTimerConfiguration());
    }

    /**
     * The countdown angle, re-read fresh from the panel's current timer on
     * every refresh (data-model Entity 1 — never cached; there is no
     * icon-side animation state, contract C8 I2, so drift is structurally
     * impossible). A {@code null} timer resolves to STOPPED (contract C3),
     * whose resting glyph ignores the angle anyway — 0.0 is passed there.
     */
    private double angleDegrees() {
        AngleTimer timer = panel.getTimer();
        return timer == null ? 0.0 : timer.getAngle();
    }

    /**
     * The edge length the icon image must be rendered at so the tray host
     * blits it at exactly {@code size × size} device pixels (contract C1
     * pixel mapping, platform notes).
     *
     * <p>On HiDPI desktops {@code App.applyHiDpiScale()} sets
     * {@code sun.java2d.uiScale} (2 on this 192-DPI GNOME/XWayland host),
     * and the JDK's tray canvas paints through a Canvas {@code Graphics}
     * that carries that scale as its default transform:
     * {@code IconCanvas.paint()} blits the image-sized buffer through the
     * transform, so a {@code size × size} image lands as
     * {@code size×scale × size×scale} device pixels and gets clipped by the
     * host's fixed 16×16 slot — the observed 2×-zoomed, cropped glyph.
     * Rendering at {@code size / scale} pre-compensates: the transform
     * scales it back to exactly {@code size × size} device pixels.</p>
     *
     * <p>The property is set before any AWT class loads, so it is stable by
     * the time the indicator runs; reading it per render keeps this function
     * stateless and testable. Missing, unparsable, or below 1 all mean scale
     * 1 (rendering unchanged); the result is always at least 1 pixel.</p>
     */
    static int effectiveIconSize(int size) {
        int scale = 1;
        String raw = System.getProperty("sun.java2d.uiScale");
        if (raw != null) {
            try {
                scale = Math.max(1, Integer.parseInt(raw.trim()));
            } catch (NumberFormatException ignored) {
                scale = 1;
            }
        }
        return Math.max(1, size / scale);
    }

    /**
     * FR-009 tooltip: the remaining time read fresh (never cached, R4).
     * {@code TimeUtil} returns the empty string at 0 seconds, which is
     * rendered as an empty tooltip — never {@code "null"}, never a crash (C1).
     */
    private String tooltipFor() {
        AngleTimer timer = panel.getTimer();
        if (timer == null) {
            return "";
        }
        return TimeUtil.remainingTimeToString(timer.getSecondsLeft());
    }

    /** Mirrors the panel's live toggle text onto the real menu item (C1: never a duplicated string). */
    private void syncToggleLabel() {
        if (toggleMenuItem != null) {
            toggleMenuItem.setLabel(panel.getToggleText());
        }
    }

    /**
     * Test seam (Constitution IV): installs an externally created tray icon
     * and marks the indicator running, so the full refresh path can be driven
     * with a mocked {@link TrayIcon} on a headless JVM. Production code never
     * calls this — {@link #start()} is the only entry point that touches the
     * real tray.
     */
    void installIcon(TrayIcon icon) {
        this.trayIcon = icon;
        this.running = true;
    }
}