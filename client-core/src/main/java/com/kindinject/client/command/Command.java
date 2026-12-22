package com.kindinject.client.command;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** A client command typed in chat with the "." prefix, such as ".toggle Sprint". */
public abstract class Command {
    private final List<String> names;
    private final String usage;

    /**
     * @param usage shown when the command is used wrongly, such as "toggle <module>"
     * @param names the first name is the main one, the rest are aliases
     */
    protected Command(String usage, String... names) {
        if (names.length == 0) throw new IllegalArgumentException("A command needs at least one name");
        this.usage = usage;
        this.names = Collections.unmodifiableList(Arrays.asList(names));
    }

    public List<String> getNames() { return names; }
    public String getName() { return names.get(0); }
    public String getUsage() { return usage; }

    /** @param args the words after the command name; may be empty */
    public abstract void runCommand(List<String> args);
}
