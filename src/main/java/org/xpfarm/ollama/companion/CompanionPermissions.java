package org.xpfarm.ollama.companion;

import org.bukkit.permissions.Permissible;

/** The one permission every companion interaction checks: craft, summon, right-click, dialog, ask. */
public final class CompanionPermissions {

    public static final String USE = "ollama.llama.use";

    private CompanionPermissions() {}

    public static boolean canUse(Permissible who) {
        return who != null && who.hasPermission(USE);
    }
}
