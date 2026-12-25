package com.kindinject.modules.render;

import com.kindinject.client.Client;
import com.kindinject.client.game.GameBridge;
import com.kindinject.client.util.ColorUtil;
import com.kindinject.client.module.Category;
import com.kindinject.client.module.Module;
import com.kindinject.client.settings.*;
import com.kindinject.clickgui.GuiRenderer;

import java.awt.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class HUD extends Module {
    private List<Module> activeModules = new ArrayList<>();

    public final ModeSetting colorMode = addSetting(new ModeSetting("Color", "Custom1", "Custom1", "Custom12", "Custom123", "RAINBOW").dropdown());//ModeProperty change
    public final ModeSetting positionx = addSetting(new ModeSetting("Position X", "Left", "Left", "Right"));
    public final ModeSetting positiony = addSetting(new ModeSetting("Position Y", "Top", "Top", "BOTTOM"));

    public final BooleanSetting showBar = addSetting(new BooleanSetting("Bar", true));//BooleanProperty change
    public final BooleanSetting shadow = addSetting(new BooleanSetting("Shadow", true));
    public final BooleanSetting suffixes = addSetting(new BooleanSetting("Suffixes", true));
    public final BooleanSetting lowerCase = addSetting(new BooleanSetting("Lower Case", false));

    public final NumberSetting scale = addSetting(new NumberSetting("Scale", 1.0, 0.5, 1.5, 0.05));//FloatProperty change
    public final NumberSetting colorspeed = addSetting(new NumberSetting("Color Speed", 1, 0.5, 1.5, 0.05));

    public final NumberSetting offsetx = addSetting(new NumberSetting("Offset X", 2, 0, 255, 1));//IntProperty change
    public final NumberSetting offsety = addSetting(new NumberSetting("Offset Y", 2, 0, 255, 1));

    public final NumberSetting colorSaturation = addSetting(new NumberSetting("Color Saturation", 50, 0, 100, 1)); //PercentProperty change
    public final NumberSetting colorBrightness = addSetting(new NumberSetting("Color Brightness", 100, 0, 100, 1));
    public final NumberSetting background = addSetting(new NumberSetting("Background", 25, 0, 100, 1));

    public final ColorSetting custom1 = addSetting(new ColorSetting("Custom Color 1", 0xFFFFFFFF, false));
    public final ColorSetting custom2 = addSetting(new ColorSetting("Custom Color 2", 0xFFFFFFFF, false));
    public final ColorSetting custom3 = addSetting(new ColorSetting("Custom Color 3", 0xFFFFFFFF, false));


    public HUD() {
        super("HUD", "Shows enabled modules", Category.RENDER, true);
    }

    private String getModuleName(Module module) {
        String name = module.getName();
        return lowerCase.get() ? name.toLowerCase(Locale.ROOT) : name;
    }

    private String[] getModuleSuffix(Module module) {
        String[] suffix = module.getSuffix();
        if (lowerCase.get()) {
            for (int i = 0; i < suffix.length; i++) {
                suffix[i] = suffix[i].toLowerCase(Locale.ROOT);
            }
        }
        return suffix;
    }

    private int calculateStringWidth(GuiRenderer r, String name, String[] suffix) {
        int width = r.textWidth(name);
        if (suffixes.get()){
            for (String s : suffix){
                width += 3 + r.textWidth(s);
            }
        }
        return width;
    }

    private int getModuleWidth(GuiRenderer r, Module module){
        return calculateStringWidth(r, getModuleName(module), getModuleSuffix(module));
    }

    private void updateActiveModules(GuiRenderer r) {
        activeModules = Client.get().modules().all().stream()
                .filter(module -> module.isEnabled() && !module.isHidden())
                .sorted(Comparator.comparingInt((Module m) -> getModuleWidth(r, m))
                .reversed()).collect(Collectors.toList());
    }

    @Override
    public void onRender2D(Object renderer) {
        if (!(renderer instanceof GuiRenderer)) return;
        GuiRenderer r = (GuiRenderer) renderer;
        GameBridge bridge = Client.get().gameBridge();
        if (bridge != null && bridge.isDebugScreenOpen()) return; // Myau: hide while F3 is open
        updateActiveModules(r);
        if (activeModules.isEmpty()) return;

        boolean left = "Left".equals(positionx.get());
        boolean top = "Top".equals(positiony.get());
        boolean sh = shadow.get();
        float s = r.supportsTransform() ? scale.get().floatValue() : 1.0F;

        float screenW = r.screenWidth() / s, screenH = r.screenHeight() / s;
        float h = r.fontHeight() - 1.0F;
        float x = offsetx.get().floatValue() / s + 1.0F + (showBar.get() ? (sh ? 2.0F : 1.0F) : 0.0F);
        float y = offsety.get().floatValue() / s + 1.0F;
        if (!left) x = screenW - x;
        if (!top) y = screenH - y - h;

        int bg = Math.round(background.get().floatValue() * 2.55F) << 24;
        long now = System.currentTimeMillis();
        long offset = 0L;

        r.begin();
        r.pushTransform(0, 0, s);
        try {
            for (Module m : activeModules) {
                String name = getModuleName(m);
                String[] suffix = getModuleSuffix(m);
                float tw = calculateStringWidth(r, name, suffix) - (sh ? 0 : 1);
                int color = getColor(now, offset).getRGB();
                boolean first = offset == 0L;
                float textX = left ? x : x - tw;
                float padTop = top ? (first ? 1 : 0) : (sh ? 1 : 0);
                float padBottom = top ? (sh ? 1 : 0) : (first ? 1 : 0);

                if (background.get() > 0) {
                    rect(r, textX - 1, y - padTop, textX + tw + 1, y + h + padBottom, bg);
                }

                if (showBar.get()) {
                    float bx = left ? x - (sh ? 3 : 2) : x + 1;
                    rect(r, bx, y - padTop, bx + 1, y + h + padBottom, color);
                    if (sh) {
                        int dark = (color & 0xFCFCFC) >> 2 | color & 0xFF000000;
                        rect(r, bx + 1, y - padTop, bx + 2, y + h + padBottom, dark);
                    }
                }

                float ty = y + (!sh && !top ? 1 : 0);
                r.text(name, Math.round(textX), Math.round(ty), color, sh);
                if (suffixes.get() && suffix.length > 0) {
                    float sx = textX + r.textWidth(name) + 3;
                    for (String str : suffix) {
                        r.text(str, Math.round(sx), Math.round(ty), 0xFFAAAAAA, sh);
                        sx += r.textWidth(str) + (sh ? 3 : 2);
                    }
                }

                y += (h + (sh ? 1 : 0)) * (top ? 1 : -1);
                offset++;
            }
        } finally {
            r.popTransform();
            r.end();
        }
    }

    private static void rect(GuiRenderer r, float x1, float y1, float x2, float y2, int argb) {
        r.rect(Math.round(x1), Math.round(y1), Math.round(x2), Math.round(y2), argb);
    }


    private float getColorCycle(long time, long offset) {
        long speed = (long) (3000.0 / Math.pow(colorspeed.get(), 3.0));
        return 1.0F - (float) (Math.abs(time - offset * 300L) % speed) / (float) speed;
    }

    public Color getColor(long time) {
        return getColor(time, 0L);
    }

    public Color getColor(long time, long offset) {
        Color color = Color.WHITE;
        switch (colorMode.get()) {
            case "RAINBOW":
                color = ColorUtil.fromHSB(getColorCycle(time, offset), 1.0F, 1.0F);
                break;
            case "Custom1":
                color = new Color(custom1.get());
                break;
            case "Custom12": {
                double cycle = getColorCycle(time, offset);
                float t = (float) (2.0 * Math.abs(cycle - Math.floor(cycle + 0.5)));
                color = ColorUtil.interpolate(t, new Color(custom1.get()), new Color(custom2.get()));
                break;
            }
            case "Custom123": {
                double cycle = getColorCycle(time, offset);
                float t = (float) (2.0 * Math.abs(cycle - Math.floor(cycle + 0.5)));
                if (t <= 0.5F) {
                    color = ColorUtil.interpolate(t * 2.0F, new Color(custom1.get()), new Color(custom2.get()));
                } else {
                    color = ColorUtil.interpolate((t - 0.5F) * 2.0F, new Color(custom2.get()), new Color(custom3.get()));
                }
                break;
            }
        }
        float[] hsb = Color.RGBtoHSB(color.getRed(), color.getGreen(), color.getBlue(), null);
        return Color.getHSBColor(hsb[0],
                hsb[1] * colorSaturation.get().floatValue() / 100F,
                hsb[2] * colorBrightness.get().floatValue() / 100F);
    }

    @Override
    public void onEnable() {}

    @Override
    public void onDisable() {}
}