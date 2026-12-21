package com.kindinject.modules.other;

import com.kindinject.client.ClientLogger;
import com.kindinject.client.input.Keys;
import com.kindinject.client.module.Category;
import com.kindinject.client.module.Module;
import com.kindinject.client.settings.BooleanSetting;
import com.kindinject.client.settings.ColorSetting;
import com.kindinject.client.settings.KeybindSetting;
import com.kindinject.client.settings.ModeSetting;
import com.kindinject.client.settings.NumberSetting;
import com.kindinject.client.settings.Setting;

/**
 * Demo module with one setting of every kind the ClickGUI supports (toggle, slider, integer and
 * decimal input, dropdown, mode selector, color picker, keybind). It has no gameplay effect; each
 * change is written to the client log, which proves the GUI edits the real Setting objects.
 */
public final class SettingsShowcaseModule extends Module {
    public final BooleanSetting showLabel = addSetting(new BooleanSetting("Show Label", true));
    public final NumberSetting opacity = addSetting(new NumberSetting("Opacity", 80, 0, 100, 1));
    public final NumberSetting count = addSetting(new NumberSetting("Count", 8, 0, 64, 1).input());
    public final NumberSetting scale = addSetting(new NumberSetting("Scale", 1.25, 0.5, 3.0, 0.05).input());
    public final ModeSetting layout = addSetting(new ModeSetting("Layout", "Comfortable", "Compact", "Comfortable", "Spacious").dropdown());
    public final ModeSetting style = addSetting(new ModeSetting("Style", "Glass", "Flat", "Glass", "Outline"));
    public final ColorSetting color = addSetting(new ColorSetting("Accent Color", 0xFFA855F7, true));
    public final KeybindSetting actionKey = addSetting(new KeybindSetting("Action Key", Keys.NONE));

    public SettingsShowcaseModule(final ClientLogger log) {
        super("Settings Showcase", "Every settings control in one place", Category.OTHER);
        for (Setting<?> s : getSettings()) {
            s.addListener(new Setting.ChangeListener() {
                public void changed(Setting<?> setting) {
                    log.debug("Settings Showcase: " + setting.name() + " = " + setting.serialize());
                }
            });
        }
    }

    @Override public boolean isDemo() { return true; }
    @Override public String iconId() { return "gear"; }
    @Override public void onEnable() {}
    @Override public void onDisable() {}
}
