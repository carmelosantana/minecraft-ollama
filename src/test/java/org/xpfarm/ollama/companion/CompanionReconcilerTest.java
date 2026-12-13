package org.xpfarm.ollama.companion;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.xpfarm.ollama.companion.CompanionReconciler.Dismiss;
import org.xpfarm.ollama.companion.CompanionReconciler.Verdict;

final class CompanionReconcilerTest {

    private final UUID llama = UUID.randomUUID();

    @Test
    void dismissWithoutACompanionGrantsNothing() {
        // The 0.4.0 bug: /llama dismiss returned a charm even with no binding (infinite charms).
        assertEquals(Dismiss.NO_COMPANION, CompanionReconciler.dismiss(null, false, false));
        assertEquals(Dismiss.NO_COMPANION, CompanionReconciler.dismiss(null, false, true));
    }

    @Test
    void dismissReturnsTheCharmOnlyForALoadedCompanion() {
        assertEquals(Dismiss.RETURN_CHARM, CompanionReconciler.dismiss(llama, true, false));
    }

    @Test
    void dismissOfAnUnloadedCompanionNeverReturnsACharm() {
        assertEquals(Dismiss.OUT_OF_REACH, CompanionReconciler.dismiss(llama, false, false));
        assertEquals(Dismiss.ABANDON, CompanionReconciler.dismiss(llama, false, true));
    }

    @Test
    void loadKeepsTheBoundCompanion() {
        assertEquals(Verdict.KEEP, CompanionReconciler.onLoad(llama, true, llama));
    }

    @Test
    void loadRemovesALeftoverWhoseOwnerIsBoundElsewhereOrNowhere() {
        assertEquals(Verdict.REMOVE, CompanionReconciler.onLoad(llama, true, UUID.randomUUID()));
        assertEquals(Verdict.REMOVE, CompanionReconciler.onLoad(llama, true, null));
    }

    @Test
    void loadKeepsEverythingWhileTheOwnerIsOffline() {
        assertEquals(Verdict.KEEP, CompanionReconciler.onLoad(llama, false, null));
    }
}
