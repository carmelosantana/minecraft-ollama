package org.xpfarm.ollama.commands;

import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Decides whether a model-generated command may be offered for execution.
 *
 * <p>Order: normalise the model output to one command line, then refuse anything on the built-in
 * deny list or {@code commands.blocked_commands}, then — when {@code commands.allowed_commands} is
 * non-empty — refuse anything not on it. Command names are compared after stripping a leading
 * slash and any namespace, so {@code /minecraft:op} is checked as {@code op}.
 */
public final class CommandPolicy {

    /**
     * Always refused, whatever the config says: server control, permission changes, and wrappers
     * that run another command (which would sidestep a first-token check).
     */
    public static final Set<String> ALWAYS_BLOCKED = Set.of(
            "op", "deop", "stop", "restart", "reload", "rl", "execute", "sudo", "whitelist",
            "pardon", "pardon-ip", "ban-ip", "save-off", "lp", "luckperms", "pex", "permissions",
            "plugman", "ollama", "llama");

    /** Longest command line we will offer; vanilla chat caps commands at 256 characters. */
    public static final int MAX_LENGTH = 256;

    public record Decision(boolean allowed, String command, String reason) {
        static Decision allow(String command) {
            return new Decision(true, command, null);
        }

        static Decision deny(String command, String reason) {
            return new Decision(false, command, reason);
        }
    }

    private CommandPolicy() {}

    public static Decision evaluate(String raw, Collection<String> allowed, Collection<String> blocked) {
        String line = normalizeLine(raw);
        if (line.isEmpty()) {
            return Decision.deny(line, "the model did not return a command");
        }
        if (line.indexOf('\n') >= 0 || line.indexOf('\r') >= 0) {
            return Decision.deny(line, "the model returned more than one line");
        }
        if (line.length() > MAX_LENGTH) {
            return Decision.deny(line, "the command is too long");
        }
        String name = commandName(line);
        if (ALWAYS_BLOCKED.contains(name) || normalizeNames(blocked).contains(name)) {
            return Decision.deny(line, "'" + name + "' is blocked");
        }
        Set<String> allow = normalizeNames(allowed);
        if (!allow.isEmpty() && !allow.contains(name)) {
            return Decision.deny(line, "'" + name + "' is not in commands.allowed_commands");
        }
        return Decision.allow(line);
    }

    /** Trims, removes a Markdown code fence or backticks, and strips leading slashes. */
    public static String normalizeLine(String raw) {
        if (raw == null) {
            return "";
        }
        String s = raw.strip();
        if (s.startsWith("```")) {
            int firstNewline = s.indexOf('\n');
            s = firstNewline < 0 ? s.substring(3) : s.substring(firstNewline + 1);
            if (s.endsWith("```")) {
                s = s.substring(0, s.length() - 3);
            }
            s = s.strip();
        }
        while (s.length() >= 2 && s.startsWith("`") && s.endsWith("`")) {
            s = s.substring(1, s.length() - 1).strip();
        }
        while (s.startsWith("/")) {
            s = s.substring(1).strip();
        }
        return s;
    }

    /** First token, lower-cased, without a leading slash or namespace ({@code minecraft:op} → {@code op}). */
    public static String commandName(String line) {
        String first = line.strip().split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        while (first.startsWith("/")) {
            first = first.substring(1);
        }
        int colon = first.lastIndexOf(':');
        return colon >= 0 ? first.substring(colon + 1) : first;
    }

    private static Set<String> normalizeNames(Collection<String> names) {
        if (names == null) {
            return Set.of();
        }
        return names.stream()
                .filter(n -> n != null && !n.isBlank())
                .map(CommandPolicy::commandName)
                .collect(Collectors.toUnmodifiableSet());
    }
}
