package com.mb.emotcraft;

import com.mb.emotcraft.EmoteCacheManager.DiagnosticSummary;
import com.mb.emotcraft.EmoteCacheManager.EmoteEntry;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EmoteCacheManagerTest {

    @Test
    void filterListHidesNonMatchingEmotesAndMatchesCaseInsensitively() {
        List<EmoteEntry> entries = List.of(
                new EmoteEntry(null, "Wave", "KosmX", "Say hi", false, false, null),
                new EmoteEntry(null, "Backflip", "SPEmotes", "Flip", false, false, null),
                new EmoteEntry(null, "Ankha Dance", "AhRay", "Dance", false, false, null)
        );

        List<EmoteEntry> danceMatches = EmoteCacheManager.filterList(entries, "dance");
        assertEquals(1, danceMatches.size());
        assertEquals("Ankha Dance", danceMatches.get(0).displayName);

        List<EmoteEntry> authorMatches = EmoteCacheManager.filterList(entries, "kosmx");
        assertEquals(1, authorMatches.size());
        assertEquals("Wave", authorMatches.get(0).displayName);

        List<EmoteEntry> allMatches = EmoteCacheManager.filterList(entries, "   ");
        assertEquals(3, allMatches.size());
    }

    @Test
    void diagnosticsHidesBannerWhenAllDependenciesPresentAndNoBrokenEmotes() {
        DiagnosticSummary healthy = new DiagnosticSummary(false, false, 5, 0);
        assertFalse(healthy.hasIssues());
        assertNull(healthy.buildBannerMessage());

        DiagnosticSummary missingBendyNoBendyEmotes = new DiagnosticSummary(true, false, 0, 0);
        assertFalse(missingBendyNoBendyEmotes.hasIssues());
        assertNull(missingBendyNoBendyEmotes.buildBannerMessage());
    }

    @Test
    void diagnosticsShowsClearBannerWhenDependenciesMissingOrJointsBroken() {
        DiagnosticSummary missingBoth = new DiagnosticSummary(true, true, 3, 2);
        assertTrue(missingBoth.hasIssues());
        String msg = missingBoth.buildBannerMessage();
        assertNotNull(msg);
        assertTrue(msg.contains("PlayerAnimator"));
        assertTrue(msg.contains("BendyLib"));
        assertTrue(msg.contains("2 emote(s)"));
    }
}
