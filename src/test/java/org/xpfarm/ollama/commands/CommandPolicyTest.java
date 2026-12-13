package org.xpfarm.ollama.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

final class CommandPolicyTest {

    private static final List<String> BLOCKED = List.of("stop", "op", "ban", "kick");

    @Test
    void namespacedAndSlashedCommandsAreCheckedByTheirBareName() {
        // Before 0.4.1 "minecraft:op" or "/op" slipped past the exact first-token denylist.
        assertFalse(CommandPolicy.evaluate("minecraft:op Steve", List.of(), BLOCKED).allowed());
        assertFalse(CommandPolicy.evaluate("/op Steve", List.of(), BLOCKED).allowed());
        assertFalse(CommandPolicy.evaluate("  /Minecraft:BAN Steve", List.of(), BLOCKED).allowed());
    }

    @Test
    void builtInDenyListAppliesEvenWithAnEmptyConfig() {
        assertFalse(CommandPolicy.evaluate("execute as @a run op Steve", List.of(), List.of()).allowed());
        assertFalse(CommandPolicy.evaluate("op Steve", List.of(), List.of()).allowed());
        assertFalse(CommandPolicy.evaluate("ollama run something", List.of(), List.of()).allowed());
    }

    @Test
    void allowListIsEnforcedWhenSet() {
        List<String> allowed = List.of("give", "/time");
        assertTrue(CommandPolicy.evaluate("give Steve diamond 1", allowed, BLOCKED).allowed());
        assertTrue(CommandPolicy.evaluate("minecraft:time set day", allowed, BLOCKED).allowed());
        CommandPolicy.Decision denied = CommandPolicy.evaluate("weather clear", allowed, BLOCKED);
        assertFalse(denied.allowed());
        assertTrue(denied.reason().contains("allowed_commands"));
    }

    @Test
    void blockedWinsOverAllowed() {
        assertFalse(CommandPolicy.evaluate("kick Steve", List.of("kick"), BLOCKED).allowed());
    }

    @Test
    void normalisesFencesBackticksAndSlashes() {
        assertEquals("give Steve bread", CommandPolicy.normalizeLine("```\n/give Steve bread\n```"));
        assertEquals("give Steve bread", CommandPolicy.normalizeLine("```mcfunction\ngive Steve bread```"));
        assertEquals("time set day", CommandPolicy.normalizeLine("`/time set day`"));
        assertEquals("give Steve bread",
                CommandPolicy.evaluate("/give Steve bread", List.of(), BLOCKED).command());
    }

    @Test
    void refusesEmptyMultiLineAndOverlongOutput() {
        assertFalse(CommandPolicy.evaluate("", List.of(), BLOCKED).allowed());
        assertFalse(CommandPolicy.evaluate(null, List.of(), BLOCKED).allowed());
        assertFalse(CommandPolicy.evaluate("give a b\nop Steve", List.of(), BLOCKED).allowed());
        assertFalse(CommandPolicy.evaluate("say " + "x".repeat(300), List.of(), BLOCKED).allowed());
    }

    @Test
    void commandNameStripsNamespace() {
        assertEquals("op", CommandPolicy.commandName("minecraft:op Steve"));
        assertEquals("give", CommandPolicy.commandName("/GIVE Steve"));
    }
}
