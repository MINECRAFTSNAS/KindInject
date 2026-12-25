package com.kindinject.client.command.commands;

import com.kindinject.client.Client;
import com.kindinject.client.command.Command;
import com.kindinject.client.module.Module;
import com.kindinject.client.settings.BooleanSetting;
import com.kindinject.client.settings.ColorSetting;
import com.kindinject.client.settings.ModeSetting;
import com.kindinject.client.settings.NumberSetting;
import com.kindinject.client.settings.Setting;
import com.kindinject.client.util.ChatUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Structure follows Myau's ModuleCommand (used with permission): ".<module> [setting] [value]".
 * Myau collects module names when the command is built; KindInject loads modules after the
 * commands, so CommandManager hands any line that names a module to this command instead.
 * Setting names are matched without spaces and case ("Position X" -> positionx).
 */
public class ModuleCommand extends Command {
    public ModuleCommand() {
        super(new ArrayList<>());
    }

    @Override
    public void runCommand(ArrayList<String> args) {
        Module module = Client.get().modules().get(args.get(0));
        if (module == null) return;
        if (!module.isAvailable()) {
            ChatUtil.sendFormatted(String.format("%s%s is not available in this game&r", Client.CLIENT_NAME, module.getName()));
            return;
        }
        if (args.size() >= 2) {
            Setting<?> setting = findSetting(module, args.get(1));
            if (setting == null) {
                ChatUtil.sendFormatted(String.format("%s%s has no setting &o%s&r", Client.CLIENT_NAME, module.getName(), args.get(1)));
            } else if (args.size() < 3 && !(setting instanceof BooleanSetting)) {
                ChatUtil.sendFormatted(String.format("%s%s: &o%s&r is set to %s&r (%s)&r",
                        Client.CLIENT_NAME, module.getName(), setting.name(), formatValue(setting), valuePrompt(setting)));
            } else {
                String newValue = args.size() < 3 ? null : String.join(" ", args.subList(2, args.size()));
                if (parse(setting, newValue)) {
                    ChatUtil.sendFormatted(String.format("%s%s: &o%s&r has been set to %s&r",
                            Client.CLIENT_NAME, module.getName(), setting.name(), formatValue(setting)));
                } else {
                    ChatUtil.sendFormatted(String.format("%sInvalid value for setting &o%s&r (%s)&r",
                            Client.CLIENT_NAME, setting.name(), valuePrompt(setting)));
                }
            }
        } else {
            List<Setting<?>> settings = module.getSettings();
            if (settings.isEmpty()) {
                ChatUtil.sendFormatted(String.format("%s%s has no settings&r", Client.CLIENT_NAME, module.formatModule()));
                return;
            }
            ChatUtil.sendFormatted(String.format("%s%s:&r", Client.CLIENT_NAME, module.formatModule()));
            for (Setting<?> s : settings) {
                ChatUtil.sendFormatted(String.format("&7»&r %s: %s&r", s.name(), formatValue(s)));
            }
        }
    }

    private static String key(String name) {
        return name.replace(" ", "").toLowerCase(Locale.ROOT);
    }

    static Setting<?> findSetting(Module module, String name) {
        String k = key(name);
        for (Setting<?> s : module.getSettings()) {
            if (key(s.name()).equals(k)) return s;
        }
        return null;
    }

    /** Myau's Property.parseString: a boolean without a value flips; modes ignore case; "%" is dropped. */
    static boolean parse(Setting<?> setting, String value) {
        if (setting instanceof BooleanSetting) {
            if (value == null) { ((BooleanSetting) setting).toggle(); return true; }
            String v = value.trim();
            if (v.equalsIgnoreCase("on") || v.equals("1")) v = "true";
            if (v.equalsIgnoreCase("off") || v.equals("0")) v = "false";
            return setting.deserialize(v);
        }
        if (value == null) return false;
        String v = value.trim();
        if (setting instanceof ModeSetting) {
            for (String mode : ((ModeSetting) setting).modes()) {
                if (mode.equalsIgnoreCase(v)) return setting.deserialize(mode);
            }
            return false;
        }
        if (setting instanceof NumberSetting) {
            return setting.deserialize(v.replace("%", ""));
        }
        if (setting instanceof ColorSetting && !v.startsWith("#")) {
            v = "#" + v;
        }
        return setting.deserialize(v);
    }

    static String formatValue(Setting<?> s) {
        if (s instanceof BooleanSetting) return ((BooleanSetting) s).get() ? "&atrue" : "&cfalse";
        if (s instanceof NumberSetting) return "&b" + ((NumberSetting) s).display();
        if (s instanceof ModeSetting) return "&9" + s.serialize();
        return "&e" + s.serialize();
    }

    static String valuePrompt(Setting<?> s) {
        if (s instanceof BooleanSetting) return "true/false";
        if (s instanceof ModeSetting) return String.join("/", ((ModeSetting) s).modes());
        if (s instanceof NumberSetting) {
            NumberSetting n = (NumberSetting) s;
            return n.isInteger() ? String.format(Locale.ROOT, "%d-%d", (long) n.min(), (long) n.max())
                    : String.format(Locale.ROOT, "%s-%s", n.min(), n.max());
        }
        if (s instanceof ColorSetting) return "#AARRGGBB";
        return s.serialize();
    }
}
