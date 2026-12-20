package com.kindinject.agent;

import com.kindinject.common.GameVersion;

import java.io.InputStream;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the live Minecraft class inside the JVM and decides which version it is from the runtime
 * itself: the obfuscated main class shape, version.json in the client jar (1.21.11) or the jar
 * location (1.8.9, which has no version.json), and loader marker classes.
 */
public final class VersionDetector {

    public static final class Detection {
        public GameVersion version = GameVersion.UNKNOWN;
        public Class<?> minecraftClass;
        public String loader = "Vanilla";
        public String evidence = "";
        public String problem;
    }

    private static final String[][] LOADER_MARKERS = {
            { "net.fabricmc.loader.impl.FabricLoaderImpl", "Fabric" },
            { "org.quiltmc.loader.impl.QuiltLoaderImpl", "Quilt" },
            { "net.neoforged.fml.loading.FMLLoader", "NeoForge" },
            { "net.minecraftforge.fml.loading.FMLLoader", "Forge" },
            { "net.minecraftforge.fml.common.Loader", "Forge (FML 1.8.9)" },
            { "net.minecraft.launchwrapper.Launch", "LaunchWrapper" },
            { "optifine.Installer", "OptiFine" },
    };

    private VersionDetector() {}

    public static Detection detect(Instrumentation inst, String hint) {
        Detection d = new Detection();
        List<String> loaders = new ArrayList<String>();
        Class<?> obf189 = null, obf12111 = null, named = null;
        for (Class<?> c : inst.getAllLoadedClasses()) {
            String n = c.getName();
            for (String[] m : LOADER_MARKERS) if (n.equals(m[0]) && !loaders.contains(m[1])) loaders.add(m[1]);
            if (n.equals("ave") && hasStaticSelfGetter(c, "A")) obf189 = c;
            else if (n.equals("gfj") && hasStaticSelfGetter(c, "V")) obf12111 = c;
            else if (n.equals("net.minecraft.client.Minecraft")) named = c;
        }
        if (!loaders.isEmpty()) d.loader = join(loaders);

        if (obf12111 != null) {
            String id = readVersionJson(obf12111.getClassLoader());
            d.minecraftClass = obf12111;
            d.evidence = "class gfj with static gfj V(); version.json id=" + id;
            if ("1.21.11".equals(id)) d.version = GameVersion.V1_21_11;
            else d.problem = "Obfuscated class layout matches 1.21.11 but version.json says " + id;
        } else if (obf189 != null) {
            d.minecraftClass = obf189;
            String loc = location(obf189);
            d.evidence = "class ave with static ave A(); code source " + loc;
            if (loc != null && loc.contains("1.8.9")) d.version = GameVersion.V1_8_9;
            else if ("1.8.9".equals(hint)) { d.version = GameVersion.V1_8_9; d.evidence += " (jar name has no version; injector command line says 1.8.9)"; }
            else d.problem = "Obfuscated class ave found but the client jar could not be confirmed as 1.8.9 (" + loc + ")";
        } else if (named != null) {
            d.minecraftClass = named;
            d.problem = "Minecraft runs with deobfuscated runtime names (" + d.loader + "). Only the obfuscated vanilla client is supported in this phase.";
        } else {
            d.problem = "No Minecraft client class is loaded in this JVM yet";
        }
        if (d.problem == null && !loaders.isEmpty()) {
            d.problem = "Mod loader detected (" + d.loader + "). Runtime names differ from vanilla; this loader is not supported yet.";
        }
        return d;
    }

    private static boolean hasStaticSelfGetter(Class<?> c, String name) {
        try {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getName().equals(name) && Modifier.isStatic(m.getModifiers()) && m.getParameterTypes().length == 0 && m.getReturnType() == c) return true;
            }
        } catch (Throwable ignored) {
            // class not linkable
        }
        return false;
    }

    static String readVersionJson(ClassLoader cl) {
        try {
            URL u = cl == null ? ClassLoader.getSystemResource("version.json") : cl.getResource("version.json");
            if (u == null) return null;
            InputStream in = u.openStream();
            try {
                byte[] buf = new byte[8192];
                int n, total = 0;
                StringBuilder sb = new StringBuilder();
                while ((n = in.read(buf)) > 0 && total < 65536) { sb.append(new String(buf, 0, n, StandardCharsets.UTF_8)); total += n; }
                return parseVersionId(sb.toString());
            } finally {
                in.close();
            }
        } catch (Exception e) {
            return null;
        }
    }

    static String parseVersionId(String json) {
        Matcher m = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }

    private static String location(Class<?> c) {
        try {
            return String.valueOf(c.getProtectionDomain().getCodeSource().getLocation());
        } catch (Throwable t) {
            return null;
        }
    }

    private static String join(List<String> l) {
        StringBuilder sb = new StringBuilder();
        for (String s : l) { if (sb.length() > 0) sb.append(", "); sb.append(s); }
        return sb.toString();
    }
}
