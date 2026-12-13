package org.xpfarm.ollama.companion;

import java.util.UUID;

/**
 * Decides what to do with an owner-tagged companion llama when its chunk loads, and what
 * {@code /llama dismiss} may do with a binding.
 *
 * <p>The player's stored binding is authoritative. A companion that loads while its owner is online
 * and is not the entity that owner is bound to is a leftover (a duplicate from before 0.4.1, or one
 * the owner abandoned) and is removed. While the owner is offline their binding cannot be read, so
 * the entity is kept until a later load.
 */
public final class CompanionReconciler {

    public enum Verdict { KEEP, REMOVE }

    public enum Dismiss { NO_COMPANION, RETURN_CHARM, OUT_OF_REACH, ABANDON }

    private CompanionReconciler() {}

    public static Verdict onLoad(UUID entityId, boolean ownerOnline, UUID ownerBinding) {
        if (!ownerOnline) {
            return Verdict.KEEP;
        }
        return entityId.equals(ownerBinding) ? Verdict.KEEP : Verdict.REMOVE;
    }

    /**
     * @param bound the player's bound companion UUID, or null
     * @param resolvedLive whether that UUID resolves to a loaded, live llama the player owns
     * @param abandon whether the player asked to release an out-of-reach companion
     */
    public static Dismiss dismiss(UUID bound, boolean resolvedLive, boolean abandon) {
        if (bound == null) {
            return Dismiss.NO_COMPANION;
        }
        if (resolvedLive) {
            return Dismiss.RETURN_CHARM;
        }
        // The chunk may simply be unloaded. Returning a charm here would duplicate the companion,
        // so the only options are to go back to it or to release it without a charm.
        return abandon ? Dismiss.ABANDON : Dismiss.OUT_OF_REACH;
    }
}
