package com.kindinject.client.command.commands;

import com.kindinject.client.Client;
import com.kindinject.client.command.Command;
import com.kindinject.client.module.Module;
import com.kindinject.client.util.ChatUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;

/** Structure follows Myau's ToggleCommand (used with permission). */
public class ToggleCommand extends Command {
    public ToggleCommand() {
        super(new ArrayList<>(Arrays.asList("toggle", "t")));
    }

    @Override
    public void runCommand(ArrayList<String> args) {
        if (args.size() < 2) {
            ChatUtil.sendFormatted(String.format("%sUsage: .%s <&omodule&r> [on|off]&r", Client.CLIENT_NAME, args.get(0).toLowerCase(Locale.ROOT)));
            return;
        }
        Module module = Client.get().modules().get(args.get(1));
        if (module == null) {
            ChatUtil.sendFormatted(String.format("%sModule not found (&o%s&r)&r", Client.CLIENT_NAME, args.get(1)));
            return;
        }
        if (!module.isAvailable()) {
            ChatUtil.sendFormatted(String.format("%s%s is not available in this game&r", Client.CLIENT_NAME, module.getName()));
            return;
        }
        boolean changed = true;
        if (args.size() >= 3) {
            String v = args.get(2);
            if (v.equalsIgnoreCase("true") || v.equalsIgnoreCase("on") || v.equals("1")) {
                changed = !module.isEnabled();
            } else if (v.equalsIgnoreCase("false") || v.equalsIgnoreCase("off") || v.equals("0")) {
                changed = module.isEnabled();
            }
        }
        if (changed && module.toggle()) {
            ChatUtil.sendFormatted(String.format("%s%s: %s&r", Client.CLIENT_NAME, module.getName(), module.isEnabled() ? "&a&lON" : "&c&lOFF"));
        }
    }
}
