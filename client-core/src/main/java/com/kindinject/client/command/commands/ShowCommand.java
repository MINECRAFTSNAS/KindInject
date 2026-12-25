package com.kindinject.client.command.commands;

import com.kindinject.client.Client;
import com.kindinject.client.command.Command;
import com.kindinject.client.module.Module;
import com.kindinject.client.util.ChatUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;

/** Structure follows Myau's ShowCommand (used with permission). */
public class ShowCommand extends Command {
    public ShowCommand() {
        super(new ArrayList<>(Arrays.asList("show", "s", "unhide")));
    }

    @Override
    public void runCommand(ArrayList<String> args) {
        if (args.size() < 2) {
            ChatUtil.sendFormatted(String.format("%sUsage: .%s <&omodule&r|*>&r", Client.CLIENT_NAME, args.get(0).toLowerCase(Locale.ROOT)));
        } else if (!args.get(1).equals("*")) {
            Module module = Client.get().modules().get(args.get(1));
            if (module == null) {
                ChatUtil.sendFormatted(String.format("%sModule &o%s&r not found&r", Client.CLIENT_NAME, args.get(1)));
            } else if (module.isHidden() == false) {
                ChatUtil.sendFormatted(String.format("%s&o%s&r is not hidden in HUD&r", Client.CLIENT_NAME, module.getName()));
            } else {
                module.setHidden(false);
                ChatUtil.sendFormatted(String.format("%s&o%s&r is no longer hidden in HUD&r", Client.CLIENT_NAME, module.getName()));
            }
        } else {
            for (Module module : Client.get().modules().all()) {
                module.setHidden(false);
            }
            ChatUtil.sendFormatted(String.format("%sAll modules are no longer hidden in HUD&r", Client.CLIENT_NAME));
        }
    }
}
