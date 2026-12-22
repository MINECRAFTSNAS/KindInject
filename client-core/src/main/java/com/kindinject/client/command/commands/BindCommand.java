package com.kindinject.client.command.commands;

import com.kindinject.client.Client;
import com.kindinject.client.command.Command;
import com.kindinject.client.input.Keys;
import com.kindinject.client.module.Module;
import com.kindinject.client.util.ChatUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Follows Myau's BindCommand (used with permission). Keyboard keys only; no mouse binds yet. */
public class BindCommand extends Command {
    public BindCommand() {
        super(new ArrayList<>(Arrays.asList("bind", "b")));
    }

    @Override
    public void runCommand(ArrayList<String> args) {
        if (args.size() < 3) {
            if (args.size() == 2 && (args.get(1).equalsIgnoreCase("l") || args.get(1).equalsIgnoreCase("list"))) {
                List<Module> modules = Client.get().modules().all().stream()
                        .filter(module -> module.getKeyBind() != Keys.NONE)
                        .collect(Collectors.toList());
                if (modules.isEmpty()) {
                    ChatUtil.sendFormatted(String.format("%sNo binds&r", Client.CLIENT_NAME));
                } else {
                    ChatUtil.sendFormatted(String.format("%sBinds:&r", Client.CLIENT_NAME));
                    for (Module module : modules) {
                        ChatUtil.sendFormatted(String.format("%s»&r %s&r", module.isHidden() ? "&8" : "&7", module.formatModule()));
                    }
                }
            } else {
                String cmd = args.get(0).toLowerCase(Locale.ROOT);
                ChatUtil.sendFormatted(String.format(
                        "%sUsage: .%s <&omodule&r> <&okey&r>&r | .%s <&omodule&r> &onone&r | .%s &olist&r",
                        Client.CLIENT_NAME, cmd, cmd, cmd));
            }
            return;
        }

        String keyInput = args.get(2).toUpperCase(Locale.ROOT);
        int keyIndex;
        if (keyInput.equals("NONE") || keyInput.equals("NULL")) {
            keyIndex = Keys.NONE;
        } else {
            keyIndex = Keys.parse(keyInput);
            if (!Keys.bindable(keyIndex)) {
                ChatUtil.sendFormatted(String.format("%sUnknown key (&o%s&r)&r", Client.CLIENT_NAME, args.get(2)));
                return;
            }
        }

        if (!args.get(1).equals("*")) {
            Module module = Client.get().modules().get(args.get(1));
            if (module == null) {
                ChatUtil.sendFormatted(String.format("%sModule not found (&o%s&r)&r", Client.CLIENT_NAME, args.get(1)));
                return;
            }
            module.setKeyBind(keyIndex);
            if (keyIndex == Keys.NONE) {
                ChatUtil.sendFormatted(String.format("%sUnbind &o%s&r", Client.CLIENT_NAME, module.getName()));
            } else {
                ChatUtil.sendFormatted(String.format("%sBound &o%s&r to &l[%s]&r", Client.CLIENT_NAME, module.getName(), Keys.name(keyIndex)));
            }
        } else {
            for (Module module : Client.get().modules().all()) {
                module.setKeyBind(keyIndex);
            }
            if (keyIndex == Keys.NONE) {
                ChatUtil.sendFormatted(String.format("%sUnbind all modules&r", Client.CLIENT_NAME));
            } else {
                ChatUtil.sendFormatted(String.format("%sBind all modules to &l[%s]&r", Client.CLIENT_NAME, Keys.name(keyIndex)));
            }
        }
        Client.get().config().save();
    }
}