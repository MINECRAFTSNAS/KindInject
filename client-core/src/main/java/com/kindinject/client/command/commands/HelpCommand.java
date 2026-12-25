package com.kindinject.client.command.commands;

import com.kindinject.client.Client;
import com.kindinject.client.command.Command;
import com.kindinject.client.util.ChatUtil;

import java.util.ArrayList;
import java.util.Arrays;

/** Structure follows Myau's HelpCommand (used with permission). */
public class HelpCommand extends Command {
    public HelpCommand() {
        super(new ArrayList<>(Arrays.asList("help", "commands")));
    }

    @Override
    public void runCommand(ArrayList<String> args) {
        ChatUtil.sendFormatted(String.format("%sCommands:&r", Client.CLIENT_NAME));
        for (Command command : Client.get().commands().commands) {
            if (!(command instanceof ModuleCommand)) {
                ChatUtil.sendFormatted(String.format("&7»&r .%s&r", String.join(" &7/&r .", command.names)));
            }
        }
        ChatUtil.sendFormatted("&7»&r .<module> [setting] [value]&r");
    }
}
