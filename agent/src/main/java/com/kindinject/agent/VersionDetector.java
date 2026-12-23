package com.kindinject.agent;

import com.kindinject.adapter.RuntimeNames;
import com.kindinject.common.GameVersion;

import java.io.InputStream;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the live Minecraft class inside the JVM and decides which version it is and which names
 * its classes carry, from the runtime itself:
 * <ul>
 *   <li>obfuscated main class shape ({@code ave}/{@code gfj}): vanilla, or OptiFine standalone
 *       through LaunchWrapper; version from version.json (1.21.11) or the jar location (1.8.9)</li>
 *   <li>{@code net.minecraft.client.Minecraft} with {@code func_71410_x()}: Forge 1.8.9 (SRG names)</li>
 *   <li>{@code net.minecraft.client.Minecraft} with {@code getInstance()}: Forge/NeoForge on a
 *       Mojang-names runtime; version from SharedConstants or version.json</li>
 * </ul>
 * Fabric and Quilt (intermediary names) are not supported.
 */
public final class VersionDetector {

    public static final class Detection {
        public GameVersion version = GameVersion.UNKNOWN;
        public RuntimeNames names = RuntimeNames.OBFUSCATED;
        public Class<?> minecraftClass;
        public String loader = "Vanilla";
        public String evidence = "";
        public String problem;
    }

    static final String[][] LOADER_MARKERS = {
            { "net.fabricmc.loader.impl.FabricLoaderImpl", "Fabric" },
            { "org.quiltmc.loader.impl.QuiltLoaderImpl", "Quilt" },
            { "net.neoforged.fml.loading.FMLLoader", "NeoForge" },
            { "net.minecraftforge.fml.loading.FMLLoader", "Forge" },
            { "net.minecraftforge.fml.common.Loader", "Forge (FML 1.8.9)" },
            { "net.minecraft.launchwrapper.Launch", "LaunchWrapper" },
            { "optifine.Installer", "OptiFine" },
            { "optifine.OptiFineTweaker", "OptiFine" },
            { "optifine.OptiFineForgeTweaker", "OptiFine" },
            { "optifine.OptiFineClassTransformer", "OptiFine" },
            { "optifine.OptiFineTransformationService", "OptiFine" },
            { "net.optifine.Config", "OptiFine" },
            { "net.optifine.reflect.Reflector", "OptiFine" },
    };

    private VersionDetector() {}

    public static Detection detect(Instrumentation inst, String hint) {
        List<String> loaders = new ArrayList<String>();
        Class<?> obf189 = null, obf12111 = null, named = null;
        for (Class<?> c : inst.getAllLoadedClasses()) {
            String n = c.getName();
            for (String[] m : LOADER_MARKERS) if (n.equals(m[0]) && !loaders.contains(m[1])) loaders.add(m[1]);
            if (n.equals("ave") && hasStaticSelfGetter(c, "A")) obf189 = c;
            else if (n.equals("gfj") && hasStaticSelfGetter(c, "V")) obf12111 = c;
            else if (n.equals("net.minecraft.client.Minecraft")
                    && (hasStaticSelfGetter(c, "func_71410_x") || hasStaticSelfGetter(c, "getInstance"))
                    && (named == null || rank(c) > rank(named))) named = c;
        }
        return decide(loaders, obf189, obf12111, named, hint);
    }

    static Detection decide(List<String> loaders, Class<?> obf189, Class<?> obf12111, Class<?> named, String hint) {
        Detection d = new Detection();
        if (!loaders.isEmpty()) d.loader = join(loaders);
        if (loaders.contains("Fabric") || loaders.contains("Quilt")) {
            d.minecraftClass = obf12111 != null ? obf12111 : obf189 != null ? obf189 : named;
            d.problem = "Mod loader detected (" + d.loader + "). Fabric/Quilt run with intermediary names; KindInject supports vanilla, OptiFine and Forge.";
            return d;
        }

        if (obf12111 != null) {
            d.minecraftClass = obf12111;
            String id = readVersionJson(obf12111.getClassLoader());
            d.evidence = "class gfj with static gfj V(); version.json id=" + id;
            if ("1.21.11".equals(id)) d.version = GameVersion.V1_21_11;
            else if (id == null && "1.21.11".equals(hint)) { d.version = GameVersion.V1_21_11; d.evidence += " (no version.json visible; injector command line says 1.21.11)"; }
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
            if (hasStaticSelfGetter(named, "func_71410_x")) {
                d.names = RuntimeNames.SRG;
                String mc = forge189McVersion(named.getClassLoader());
                d.evidence = "class net.minecraft.client.Minecraft with SRG names (func_71410_x); ForgeVersion.mcVersion=" + mc;
                if ("1.8.9".equals(mc) || (mc == null && "1.8.9".equals(hint))) d.version = GameVersion.V1_8_9;
                else d.problem = "Forge with SRG names found, but for Minecraft " + mc + " (only 1.8.9 is supported)";
            } else {
                d.names = RuntimeNames.MOJANG;
                String id = mojangVersionId(named.getClassLoader());
                d.evidence = "class net.minecraft.client.Minecraft with Mojang names (getInstance); game version " + id;
                if ("1.21.11".equals(id) || (id == null && "1.21.11".equals(hint))) d.version = GameVersion.V1_21_11;
                else d.problem = "Minecraft with Mojang runtime names found, but version " + id + " (only 1.21.11 is supported)";
            }
        } else {
            d.problem = "No Minecraft client class is loaded in this JVM yet";
        }
        return d;
    }

    /**
     * Forge 1.21.11 can have a second, never-started copy of the Minecraft class on the plain
     * application class loader (the vanilla jar is on the launcher class path too). The running game
     * is the copy in Forge's named "minecraft" module / its own class loader.
     */
    static int rank(Class<?> c) {
        int r = 0;
        try {
            Object module = Class.class.getMethod("getModule").invoke(c);
            if ((Boolean) module.getClass().getMethod("isNamed").invoke(module)) r += 2;
        } catch (Throwable ignored) {
            // Java 8: no modules
        }
        if (c.getClassLoader() != null && c.getClassLoader() != ClassLoader.getSystemClassLoader()) r += 1;
        return r;
    }

    static boolean hasStaticSelfGetter(Class<?> c, String name) {
        try {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getName().equals(name) && Modifier.isStatic(m.getModifiers()) && m.getParameterTypes().length == 0 && m.getReturnType() == c) return true;
            }
        } catch (Throwable ignored) {
            // class not linkable
        }
        return false;
    }

    /** net.minecraftforge.common.ForgeVersion.mcVersion (static final String "1.8.9"). */
    private static String forge189McVersion(ClassLoader cl) {
        try {
            Field f = Class.forName("net.minecraftforge.common.ForgeVersion", false, cl).getField("mcVersion");
            return String.valueOf(f.get(null));
        } catch (Throwable t) {
            return null;
        }
    }

    /** SharedConstants.getCurrentVersion() (name()/id()), then version.json. */
    private static String mojangVersionId(ClassLoader cl) {
        try {
            Class<?> sc = Class.forName("net.minecraft.SharedConstants", false, cl);
            Object v = sc.getMethod("getCurrentVersion").invoke(null);
            if (v != null) {
                for (String n : new String[] { "name", "id", "getName", "getId" }) {
                    try {
                        Object r = v.getClass().getMethod(n).invoke(v);
                        if (r instanceof String && ((String) r).matches("\\d+\\.\\d+(\\.\\d+)?")) return (String) r;
                    } catch (NoSuchMethodException ignored) {
                        // try the next accessor name
                    }
                }
            }
        } catch (Throwable ignored) {
            // fall back to version.json
        }
        return readVersionJson(cl);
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
