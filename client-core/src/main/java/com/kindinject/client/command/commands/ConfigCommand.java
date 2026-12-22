package com.kindinject.client.command.commands;

import com.kindinject.client.Client;
import com.kindinject.client.command.Command;
import com.kindinject.client.config.ConfigManager;
import com.kindinject.client.util.ChatUtil;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * .config load|save <name> | list | folder | reset. Follows Myau's ConfigCommand (used with
 * permission). Configs live in &lt;gameDir&gt;/kindinject/config/&lt;name&gt;.json.
 */
public class ConfigCommand extends Command {
    public ConfigCommand() {
        super(new ArrayList<>(Arrays.asList("config", "cfg", "c")));
    }

    @Override
    public void runCommand(ArrayList<String> args) {
        ConfigManager config = Client.get().config();
        String dir = config.directory().getPath();
        if (args.size() < 2) {
            String command = args.get(0).toLowerCase(Locale.ROOT);
            ChatUtil.sendFormatted(String.format(
                    "%sUsage: .%s &oload&r/&osave&r <&oname&r> | .%s &olist&r | .%s &ofolder&r | .%s &oreset&r",
                    Client.CLIENT_NAME, command, command, command, command));
            return;
        }
        String subCommand = args.get(1);
        if (subCommand.equalsIgnoreCase("l")) {
            subCommand = args.size() < 3 ? "list" : "load";
        }
        switch (subCommand.toLowerCase(Locale.ROOT)) {
            case "load":
            case "reload":
                if (args.size() < 3) {
                    ChatUtil.sendFormatted(String.format(
                            "%sMissing config name (use '&odefault&r' or '&o!&r' to load default config)&r", Client.CLIENT_NAME));
                    return;
                }
                report(config.load(args.get(2)), "Loaded config &o" + config.active() + "&r");
                return;
            case "s":
            case "save":
                report(args.size() < 3 ? config.save() : config.save(args.get(2)), "Saved config &o" + config.active() + "&r");
                return;
            case "list":
                List<String> configs = config.list();
                if (configs.isEmpty()) {
                    ChatUtil.sendFormatted(String.format("%sNo configs found (&o%s&r)&r", Client.CLIENT_NAME, dir));
                    return;
                }
                ChatUtil.sendFormatted(String.format("%sConfigs:&r", Client.CLIENT_NAME));
                for (String name : configs) {
                    boolean current = name.equals(config.active());
                    ChatUtil.sendFormatted(String.format("&7»&r &o%s&r%s", name, current ? " &a(active)&r" : ""));
                }
                return;
            case "f":
            case "folder":
            case "dir":
            case "directory":
                openFolder(config.directory());
                return;
            case "reset":
                report(config.reset(), "Reset all modules to defaults (not saved; use &o.config save&r)");
                return;
            default:
                ChatUtil.sendFormatted(String.format("%sInvalid argument (&o%s&r)&r", Client.CLIENT_NAME, args.get(1)));
        }
    }

    private static void report(ConfigManager.Result r, String okText) {
        if (!r.ok) {
            ChatUtil.sendFormatted(String.format("%s&c%s&r", Client.CLIENT_NAME, r.message));
            return;
        }
        if (r.problems.isEmpty()) {
            ChatUtil.sendFormatted(Client.CLIENT_NAME + okText);
        } else {
            ChatUtil.sendFormatted(String.format("%s%s&r", Client.CLIENT_NAME, r.message));
            for (String p : r.problems) ChatUtil.sendFormatted("&7»&r &e" + p + "&r");
        }
    }

    /** Opens the folder in the system file manager; the game often runs headless, so no AWT. */
    private static void openFolder(final File folder) {
        if (!folder.isDirectory()) folder.mkdirs();
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String[] cmd = os.contains("win") ? new String[]{"explorer.exe", folder.getAbsolutePath()}
                : os.contains("mac") ? new String[]{"open", folder.getAbsolutePath()}
                : new String[]{"xdg-open", folder.getAbsolutePath()};
        try {
            new ProcessBuilder(cmd).start();
            ChatUtil.sendFormatted(String.format("%sOpened (&o%s&r)&r", Client.CLIENT_NAME, folder.getAbsolutePath()));
        } catch (Exception e) {
            ChatUtil.sendFormatted(String.format("%sFailed to open (&o%s&r)&r", Client.CLIENT_NAME, folder.getAbsolutePath()));
        }
    }
}
