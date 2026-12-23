package dev.reelmeter;

// Only accept transitions from the Reels pager or a demonstrably vertical full-screen list.
final class Swipe {
    static boolean accepted(String id, boolean reelsPager, boolean fullPage, boolean verticalList,
                            boolean horizontalList, int dx, int dy) {
        if (id.contains("carousel") || id.contains("sidecar") || id.contains("horizontal")
                || id.contains("photo_pager") || id.contains("image_pager")) return false;
        if (dx != 0 && Math.abs((long)dx) >= Math.abs((long)dy)) return false;
        if (horizontalList && dy == 0) return false;
        return reelsPager || (fullPage && (dy != 0 || verticalList));
    }
}
