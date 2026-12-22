package com.kindinject.client.command;

import java.util.ArrayList;

/** Structure follows Myau's Command (used with permission). */
public abstract class Command {
    public final ArrayList<String> names;

    public Command(ArrayList<String> arrayList) {
        this.names = arrayList;
    }

    /** @param args the whole line split on spaces; args.get(0) is the command name as typed */
    public abstract void runCommand(ArrayList<String> args);
}
