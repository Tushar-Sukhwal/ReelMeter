package dev.reelmeter;

// Only accept transitions from the Reels pager or a demonstrably vertical full-screen list.
final class Swipe {
    static boolean panel(String id) {
        return id.contains("comments_panel") || id.contains("engagement_panel") || id.contains("comment_list") || id.contains("comments_recycler")
                || id.contains("comment_composer") || id.contains("comment_thread")
                || id.contains("comment_edit_text") || id.contains("share_sheet")
                || id.contains("share_to_direct") || id.contains("direct_share")
                || id.contains("bottom_sheet_container");
    }

    // Inline actions are not open sheets. They still cannot be swipe sources.
    static boolean inlineControl(String id) {
        return id.endsWith("_button") || id.endsWith("_icon") ||
                id.equals("clips_viewer_direct_share") || id.equals("clips_viewer_share_to_direct");
    }

    static boolean accepted(String id, boolean reelsPager, boolean fullPage, boolean verticalList,
                            boolean horizontalList, int dx, int dy) {
        if (panel(id) || id.contains("carousel") || id.contains("sidecar") || id.contains("horizontal")
                || id.contains("photo_pager") || id.contains("image_pager")) return false;
        if (dx != 0 && Math.abs((long)dx) >= Math.abs((long)dy)) return false;
        if (horizontalList) return false;
        return reelsPager || (fullPage && (dy != 0 || verticalList));
    }
}
