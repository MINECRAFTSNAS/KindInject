package net.minecraft.client.main;

import java.lang.reflect.*;
import java.util.*;

/** Simulated 1.21.11 client loop: tick (20/s) + frames, scripted RIGHT SHIFT, ESC and clicks. */
public class Main {
    static Object mc;
    static Method tick, gr, gui, kbPress, scrRender, scrBg, scrClick, scrKey;
    public static void main(String[] args) throws Exception {
        org.apache.logging.log4j.LogManager.getLogger("Minecraft").info("Setting user: Sim (fake 1.21.11 loop)");
        Class<?> gfj = Class.forName("gfj");
        Constructor<?> k = gfj.getDeclaredConstructor(); k.setAccessible(true);
        mc = k.newInstance();
        Field inst = gfj.getDeclaredField("I"); inst.setAccessible(true); inst.set(null, mc);
        long start = System.currentTimeMillis();
        int phase = 0;
        Object gez = Class.forName("gez").getDeclaredConstructor().newInstance();
        Class<?> girC = Class.forName("gir");
        while (true) {
            gfj.getMethod("x").invoke(mc);
            Object g = girC.getDeclaredConstructor().newInstance();
            call(mc, "gr", "b", gez);
            Object guiObj = field(mc, "gui");
            Method r = guiObj.getClass().getMethod("a", girC, gez.getClass()); r.setAccessible(true); r.invoke(guiObj, g, gez);
            Object screen = gfj.getField("x").get(mc);
            if (screen != null) {
                Method bg = find(screen.getClass(), "b", girC, int.class, int.class, float.class);
                bg.invoke(screen, g, 0, 0, 0f);
                Method rd = find(screen.getClass(), "a", girC, int.class, int.class, float.class);
                rd.invoke(screen, g, 0, 0, 0f);
            }
            long t = System.currentTimeMillis() - start;
            if (Boolean.getBoolean("sim.autopilot") || new java.io.File("sim.go").exists()) {
                if (phase == 0) { start = System.currentTimeMillis(); phase = 1; System.out.println("SIM autopilot started"); }
                else if (phase == 1 && t > 1000) { press(344); System.out.println("SIM pressed RIGHT SHIFT"); phase = 2; }
                else if (phase == 2 && t > 1500) {
                    System.out.println("SIM screen=" + (screen == null ? "null" : screen.getClass().getName()) + " fills=" + girC.getField("fills").get(g)
                            + " pauses=" + (screen == null ? "-" : find(screen.getClass(), "ba_").invoke(screen)));
                    List<?> texts = (List<?>) girC.getField("texts").get(g);
                    StringBuilder sb = new StringBuilder();
                    Object[] demo = null;
                    for (Object o : texts) { Object[] e = (Object[]) o; sb.append(e[0]).append(" | "); if (demo == null && "Demo Module".equals(e[0])) demo = e; }
                    System.out.println("SIM texts: " + sb);
                    if (demo != null && screen != null) {
                        Class<?> gzc = Class.forName("gzc");
                        Object ev = gzc.getConstructor(double.class, double.class, int.class).newInstance(((Integer) demo[1]) + 2.0, ((Integer) demo[2]) + 2.0, 0);
                        Method click = find(screen.getClass(), "a", gzc, boolean.class);
                        System.out.println("SIM click Demo Module consumed=" + click.invoke(screen, ev, false));
                    }
                    phase = 3;
                } else if (phase == 3 && t > 2000) {
                    List<?> texts = (List<?>) girC.getField("texts").get(g);
                    StringBuilder sb = new StringBuilder();
                    for (Object o : texts) sb.append(((Object[]) o)[0]).append(" | ");
                    System.out.println("SIM texts after click: " + sb);
                    // RIGHT SHIFT while the GUI is open goes to the screen's keyPressed
                    Object sc = gfj.getField("x").get(mc);
                    Method kp = find(sc.getClass(), "a", Class.forName("gzb"));
                    System.out.println("SIM keyPressed(RSHIFT) handled=" + kp.invoke(sc, Class.forName("gzb").getConstructor(int.class).newInstance(344)));
                    phase = 4;
                } else if (phase == 4 && t > 2600) {
                    System.out.println("SIM after close screen=" + gfj.getField("x").get(mc));
                    press(344); phase = 5;
                } else if (phase == 5 && t > 3200) {
                    Object sc = gfj.getField("x").get(mc);
                    System.out.println("SIM reopened screen=" + (sc == null ? null : sc.getClass().getName()));
                    Method kp = find(sc.getClass(), "a", Class.forName("gzb"));
                    System.out.println("SIM ESC handled=" + kp.invoke(sc, Class.forName("gzb").getConstructor(int.class).newInstance(256)) + " screen now=" + gfj.getField("x").get(mc));
                    phase = 6;
                    Object player = Class.forName("hnh").getConstructor().newInstance();
                    gfj.getField("s").set(mc, player);
                    Object conn = player.getClass().getField("b").get(player);
                    Method send = conn.getClass().getMethod("c", String.class);
                    for (String line : new String[]{".bind Sprint R", ".nope", "hello", "..."}) {
                        System.out.println("SIM chat input: " + line);
                        send.invoke(conn, line);
                    }
                    System.out.println("SIM DONE");
                }
            }
            Thread.sleep(50);
        }
    }
    static void press(int key) throws Exception {
        Object kb = field(mc, "kb");
        Method p = kb.getClass().getDeclaredMethod("press", int.class); p.setAccessible(true); p.invoke(kb, key);
    }
    static Object field(Object o, String n) throws Exception { Field f = o.getClass().getDeclaredField(n); f.setAccessible(true); return f.get(o); }
    static void call(Object o, String fieldName, String m, Object arg) throws Exception {
        Object t = field(o, fieldName);
        for (Method x : t.getClass().getDeclaredMethods()) if (x.getName().equals(m) && x.getParameterCount() == 1) { x.setAccessible(true); x.invoke(t, arg); }
    }
    static Method find(Class<?> c, String n, Class<?>... p) {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            try { Method m = k.getDeclaredMethod(n, p); m.setAccessible(true); return m; } catch (NoSuchMethodException e) { }
        }
        for (Class<?> i : c.getSuperclass().getSuperclass().getInterfaces()) {
            try { Method m = i.getDeclaredMethod(n, p); m.setAccessible(true); return m; } catch (NoSuchMethodException e) { }
        }
        throw new RuntimeException("no " + n);
    }
}
