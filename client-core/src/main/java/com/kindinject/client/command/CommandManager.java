package com.kindinject.client.command;

import com.kindinject.client.util.ChatUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Holds the client commands and runs the one a chat line names. */
public final class CommandManager {
    public static final String PREFIX = ".";

    private final List<Command> commands = new ArrayList<Command>();

    public void register(Command command) {
        for (String name : command.getNames()) {
            if (find(name) != null) throw new IllegalArgumentException("Command name already used: " + name);
        }
        commands.add(command);
    }

    public List<Command> getCommands() { return Collections.unmodifiableList(commands); }

    /** Finds a command by its name or an alias, ignoring case. */
    public Command find(String name) {
        for (Command c : commands) {
            for (String n : c.getNames()) {
                if (n.equalsIgnoreCase(name)) return c;
            }
        }
        return null;
    }

    /** True when the chat line is meant for the command system and must not reach the server. */
    public static boolean isCommand(String message) {
        return message != null && message.startsWith(PREFIX);
    }

    /**
     * Runs the command in a chat line such as ".toggle Sprint".
     * @return true when the line was a command line (handled or not), so the caller cancels sending it
     */
    public boolean handleCommand(String message) {
        if (!isCommand(message)) return false;
        String body = message.substring(PREFIX.length()).trim();
        if (body.isEmpty()) {
            ChatUtil.sendFormatted("&cType a command after \"" + PREFIX + "\", for example " + PREFIX + "list");
            return true;
        }
        List<String> words = new ArrayList<String>(Arrays.asList(body.split("\\s+")));
        String name = words.remove(0).toLowerCase(Locale.ROOT);
        Command command = find(name);
        if (command == null) {
            ChatUtil.sendFormatted("&cUnknown command: " + name);
            return true;
        }
        try {
            command.runCommand(words);
        } catch (RuntimeException e) {
            ChatUtil.sendFormatted("&cUsage: " + PREFIX + command.getUsage());
        }
        return true;
    }
}
