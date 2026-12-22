package net.minecraft.client.main;
import java.lang.reflect.*;
import java.util.*;
public class Main {
    public static void main(String[] args) throws Exception {
        org.apache.logging.log4j.LogManager.getLogger().info("Setting user: Sim (fake 1.8.9 loop)");
        Class<?> ave = Class.forName("ave");
        Object mc = ave.newInstance();
        Field fi = ave.getDeclaredField("I"); fi.setAccessible(true); fi.set(null, mc);
        Field avoF = ave.getDeclaredField("q"); avoF.setAccessible(true);
        Field entF = ave.getDeclaredField("ent"); entF.setAccessible(true);
        Class<?> kb = Class.forName("org.lwjgl.input.Keyboard");
        Method push = kb.getMethod("push", int.class);
        long start = 0; int phase = 0;
        while (true) {
            ave.getMethod("s").invoke(mc);
            Object ent = entF.get(mc); ent.getClass().getMethod("a", int.class, float.class, long.class).invoke(ent, 2, 0f, 0L);
            Object gi = avoF.get(mc); gi.getClass().getMethod("a", float.class).invoke(gi, 0f);
            Object screen = ave.getField("m").get(mc);
            Object font = ave.getField("k").get(mc);
            List<?> texts = (List<?>) font.getClass().getField("texts").get(font);
            texts.clear();
            if (screen != null) screen.getClass().getMethod("a", int.class, int.class, float.class).invoke(screen, 0, 0, 0f);
            if (new java.io.File("sim.go").exists()) {
                long t = System.currentTimeMillis();
                if (phase == 0) { start = t; phase = 1; System.out.println("SIM autopilot started"); }
                long e = t - start;
                if (phase == 1 && e > 800) { push.invoke(null, 54); phase = 2; System.out.println("SIM pressed RIGHT SHIFT"); }
                else if (phase == 2 && e > 1400) {
                    StringBuilder sb = new StringBuilder(); Object[] demo = null;
                    for (Object o : texts) { Object[] x = (Object[]) o; sb.append(x[0]).append(" | "); if (demo == null && "Demo Module".equals(x[0])) demo = x; }
                    System.out.println("SIM screen=" + (screen == null ? null : screen.getClass().getName()) + " superclass=" + (screen == null ? null : screen.getClass().getSuperclass().getName()));
                    System.out.println("SIM texts: " + sb + " rects=" + Class.forName("avp").getField("fills").get(null));
                    if (demo != null) screen.getClass().getMethod("click", int.class, int.class, int.class).invoke(screen, (Integer) demo[1] + 2, (Integer) demo[2] + 2, 0);
                    phase = 3;
                } else if (phase == 3 && e > 1900) {
                    StringBuilder sb = new StringBuilder();
                    for (Object o : texts) sb.append(((Object[]) o)[0]).append(" | ");
                    System.out.println("SIM texts after click: " + sb);
                    push.invoke(null, 54); phase = 4; System.out.println("SIM pressed RIGHT SHIFT (screen open)");
                } else if (phase == 4 && e > 2500) {
                    System.out.println("SIM screen after close=" + ave.getField("m").get(mc));
                    push.invoke(null, 54); phase = 5;
                } else if (phase == 5 && e > 3100) {
                    System.out.println("SIM reopened=" + ave.getField("m").get(mc).getClass().getName());
                    push.invoke(null, 1); phase = 6;
                } else if (phase == 6 && e > 3500) {
                    System.out.println("SIM after ESC screen=" + ave.getField("m").get(mc));
                    Object player = Class.forName("bew").newInstance();
                    ave.getField("h").set(mc, player);
                    Method send = player.getClass().getMethod("e", String.class);
                    for (String line : new String[]{".bind Sprint R", ".nope", "hello", "..."}) {
                        System.out.println("SIM chat input: " + line);
                        send.invoke(player, line);
                    }
                    System.out.println("SIM DONE"); phase = 7;
                }
            }
            Thread.sleep(50);
        }
    }
}
