package moriz.orangesunshine.item;

/**
 * The tab count of a printed blotter sheet (FS 6.1). It has no Minecraft imports, so JUnit loads it.
 *
 * <p>A sheet has {@link #FULL} tabs in a 4x4 grid. The model {@code <id>_tabs_<n>} shows exactly the
 * {@code n} tabs left, one visible square per tab (owner, 2026-12-03). Each tear removes one square:
 * bottom-right first, row by row right-to-left, bottom row upward. So {@code n} tabs are the first
 * {@code n} squares in reading order.
 */
public final class BlotterTabs {
    /** The tabs of a new sheet. */
    public static final int FULL = 16;

    private BlotterTabs() {
    }

    /** The model suffix {@code _tabs_<tabsLeft>} for 1 to {@link #FULL} tabs left. */
    public static String modelSuffix(int tabsLeft) {
        if (tabsLeft < 1 || tabsLeft > FULL) {
            throw new IllegalArgumentException("a sheet model shows 1 to " + FULL + " tabs, not " + tabsLeft);
        }
        return "_tabs_" + tabsLeft;
    }
}
