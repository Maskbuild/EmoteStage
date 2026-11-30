package com.mb.emotcraft;

import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import io.github.kosmx.emotes.main.EmoteHolder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Caches, pre-indexes, and validates Emotecraft's loaded emotes for fast search and low-overhead rendering.
 */
public final class EmoteCacheManager {

    public static final class EmoteEntry {
        public final EmoteHolder holder;
        public final String displayName;
        public final String author;
        public final String description;
        public final String searchKey;
        public final boolean usesBendyLimbs;
        public final boolean hasBrokenJoints;
        public final String warningReason;

        public EmoteEntry(
                EmoteHolder holder,
                String displayName,
                String author,
                String description,
                boolean usesBendyLimbs,
                boolean hasBrokenJoints,
                String warningReason
        ) {
            this.holder = holder;
            this.displayName = displayName;
            this.author = author;
            this.description = description;
            this.searchKey = (displayName + "\0" + author).toLowerCase(Locale.ROOT);
            this.usesBendyLimbs = usesBendyLimbs;
            this.hasBrokenJoints = hasBrokenJoints;
            this.warningReason = warningReason;
        }

        public boolean hasWarning() {
            return warningReason != null && !warningReason.isEmpty();
        }
    }

    public static final class DiagnosticSummary {
        public final boolean missingBendyLib;
        public final boolean missingPlayerAnimator;
        public final int bendyEmoteCount;
        public final int brokenEmoteCount;

        public DiagnosticSummary(boolean missingBendyLib, boolean missingPlayerAnimator, int bendyEmoteCount, int brokenEmoteCount) {
            this.missingBendyLib = missingBendyLib;
            this.missingPlayerAnimator = missingPlayerAnimator;
            this.bendyEmoteCount = bendyEmoteCount;
            this.brokenEmoteCount = brokenEmoteCount;
        }

        public boolean hasIssues() {
            return missingPlayerAnimator
                    || (missingBendyLib && bendyEmoteCount > 0)
                    || brokenEmoteCount > 0;
        }

        public String buildBannerMessage() {
            if (!hasIssues()) {
                return null;
            }
            List<String> parts = new ArrayList<>();
            if (missingPlayerAnimator) {
                parts.add("PlayerAnimator not detected");
            }
            if (missingBendyLib && bendyEmoteCount > 0) {
                parts.add("BendyLib missing (" + bendyEmoteCount + " bendy emotes affected)");
            }
            if (brokenEmoteCount > 0) {
                parts.add(brokenEmoteCount + " emote(s) have invalid/broken joints");
            }
            return "Warning: " + String.join(" | ", parts);
        }
    }

    private static final List<EmoteEntry> CACHED_ENTRIES = new ArrayList<>();
    private static DiagnosticSummary diagnostics = new DiagnosticSummary(false, false, 0, 0);
    private static int lastIndexedSourceSize = -1;

    private EmoteCacheManager() {}

    public static void rebuildIndexIfNeeded() {
        if (lastIndexedSourceSize == EmoteHolder.list.size() && !CACHED_ENTRIES.isEmpty()) {
            return;
        }
        rebuildIndex();
    }

    public static void rebuildIndex() {
        lastIndexedSourceSize = EmoteHolder.list.size();
        CACHED_ENTRIES.clear();

        boolean bendyLoaded = MbEmotcraftClient.isBendyLibLoaded();
        boolean playerAnimLoaded = MbEmotcraftClient.isPlayerAnimatorLoaded();

        int bendyCount = 0;
        int brokenCount = 0;

        for (EmoteHolder holder : EmoteHolder.list.values()) {
            if (holder == null) continue;

            String name = holder.name != null ? holder.name.getString() : "Unknown";
            String author = holder.author != null ? holder.author.getString() : "";
            String desc = holder.description != null ? holder.description.getString() : "";

            KeyframeAnimation anim = holder.getEmote();
            boolean usesBendy = false;
            boolean broken = false;
            String warning = null;

            if (anim == null || anim.endTick <= 0 || anim.getBodyParts() == null || anim.getBodyParts().isEmpty()) {
                broken = true;
                brokenCount++;
                warning = "Broken/empty animation data";
            } else {
                usesBendy = detectBendyUsage(anim);
                if (usesBendy) {
                    bendyCount++;
                    if (!bendyLoaded) {
                        warning = "Requires BendyLib for bendy joints";
                    }
                }
                if (!playerAnimLoaded && warning == null) {
                    warning = "Requires PlayerAnimator";
                }
            }

            CACHED_ENTRIES.add(new EmoteEntry(holder, name, author, desc, usesBendy, broken, warning));
        }

        CACHED_ENTRIES.sort(Comparator.comparing(e -> e.displayName.toLowerCase(Locale.ROOT)));
        diagnostics = new DiagnosticSummary(!bendyLoaded, !playerAnimLoaded, bendyCount, brokenCount);
    }

    private static boolean detectBendyUsage(KeyframeAnimation anim) {
        for (var entry : anim.getBodyParts().entrySet()) {
            var part = entry.getValue();
            if (part != null && part.bend != null && !part.bend.getKeyFrames().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public static List<EmoteEntry> filter(String query) {
        return filterList(CACHED_ENTRIES, query);
    }

    /**
     * Pure helper for unit testing and fast filtering without Minecraft runtime dependencies.
     */
    public static List<EmoteEntry> filterList(List<EmoteEntry> source, String query) {
        if (query == null || query.isBlank()) {
            return new ArrayList<>(source);
        }
        String needle = query.trim().toLowerCase(Locale.ROOT);
        List<EmoteEntry> result = new ArrayList<>(source.size());
        for (EmoteEntry entry : source) {
            if (entry.searchKey.contains(needle)) {
                result.add(entry);
            }
        }
        return result;
    }

    public static DiagnosticSummary getDiagnostics() {
        return diagnostics;
    }

    public static int getTotalCount() {
        return CACHED_ENTRIES.size();
    }
}
