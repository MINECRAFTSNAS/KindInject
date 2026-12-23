package com.kindinject.injector.process;

import com.kindinject.common.GameVersion;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Decides whether a JVM is a Minecraft client and which version / runtime / loader it uses, from
 * facts read out of the JVM itself (system properties via the attach API) and its command line.
 * Pure logic: unit tested without any process.
 */
public final class RuntimeDetector {

    /** Raw facts about one JVM. */
    public record JvmFacts(long pid, String processName, String executable, String displayName,
                           Map<String, String> systemProperties, String osCommandLine) {}

    private static final String[][] MAIN_CLASSES = {
            { "net.minecraft.client.main.Main", "Vanilla" },
            { "net.minecraft.launchwrapper.Launch", "LaunchWrapper" },
            { "net.fabricmc.loader.impl.launch.knot.KnotClient", "Fabric" },
            { "net.fabricmc.loader.launch.knot.KnotClient", "Fabric" },
            { "org.quiltmc.loader.impl.launch.knot.KnotClient", "Quilt" },
            { "cpw.mods.bootstraplauncher.BootstrapLauncher", "Forge/NeoForge" },
            { "cpw.mods.modlauncher.Launcher", "Forge" },
    };

    private static final Pattern VERSION_ARG = Pattern.compile("--version\\s+(\"[^\"]+\"|\\S+)");
    private static final Pattern FML_MC_ARG = Pattern.compile("--fml\\.mcVersion\\s+(\\S+)");
    private static final Pattern NEOFORGE_ID = Pattern.compile("^neoforge-(\\d+)\\.(\\d+)\\..*");
    /** Loaders KindInject injects into: vanilla, OptiFine standalone (LaunchWrapper) and Forge/NeoForge. */
    public static final java.util.Set<String> SUPPORTED_LOADERS = java.util.Set.of(
            "Vanilla", "LaunchWrapper", "OptiFine (LaunchWrapper)", "Forge", "Forge/NeoForge", "NeoForge");
    private static final Pattern GAMEDIR_ARG = Pattern.compile("--gameDir\\s+(\"[^\"]+\"|\\S+)");
    private static final Pattern CLIENT_JAR = Pattern.compile("[/\\\\]versions[/\\\\]([^/\\\\]+)[/\\\\]\\1\\.jar", Pattern.CASE_INSENSITIVE);

    private final Predicate<File> dirExists;

    public RuntimeDetector() { this(File::isDirectory); }

    public RuntimeDetector(Predicate<File> dirExists) { this.dirExists = dirExists; }

    public MinecraftProcess analyze(JvmFacts f) {
        Map<String, String> p = f.systemProperties();
        List<String> evidence = new ArrayList<>();
        List<String> problems = new ArrayList<>();

        String command = first(p.get("sun.java.command"), f.displayName(), "");
        String full = (f.osCommandLine() != null && !f.osCommandLine().isBlank()) ? f.osCommandLine() : command;
        String classPath = p.getOrDefault("java.class.path", "");
        String mainClass = command.isBlank() ? "" : command.split("\\s+")[0];

        // 1. main class
        String loader = null;
        for (String[] m : MAIN_CLASSES) {
            if (mainClass.equals(m[0])) { loader = m[1]; evidence.add("main class " + m[0]); break; }
        }
        // 2. client jar on the class path / version argument
        String jarVersion = null;
        Matcher cj = CLIENT_JAR.matcher(classPath);
        if (cj.find()) { jarVersion = cj.group(1); evidence.add("client jar versions/" + jarVersion + "/" + jarVersion + ".jar on class path"); }
        String argVersion = arg(VERSION_ARG, command, full);
        if (argVersion != null) evidence.add("--version " + argVersion);
        String fmlVersion = arg(FML_MC_ARG, command, full);
        if (fmlVersion != null) evidence.add("--fml.mcVersion " + fmlVersion);
        String gameDir = arg(GAMEDIR_ARG, command, full);
        if (gameDir != null && gameDir.startsWith("\"")) gameDir = gameDir.substring(1, gameDir.length() - 1);
        if (gameDir == null) gameDir = p.get("user.dir");
        else evidence.add("--gameDir");
        boolean gameDirOk = gameDir != null && dirExists.test(new File(gameDir));
        if (gameDir != null && command.contains("--gameDir") && gameDirOk) evidence.add("game directory exists");

        // 3. loader refinement from class path
        String cpl = classPath.toLowerCase();
        if (cpl.contains("fabric-loader")) loader = "Fabric";
        else if (cpl.contains("neoforge")) loader = "NeoForge";
        else if (cpl.contains("forge") || cpl.contains("fml")) loader = "Forge";
        else if ("LaunchWrapper".equals(loader) && cpl.contains("optifine")) loader = "OptiFine (LaunchWrapper)";

        boolean mainHint = loader != null;
        boolean jarHint = jarVersion != null;
        boolean argHint = argVersion != null && (command.contains("--assetIndex") || command.contains("--accessToken"));
        int strong = (mainHint ? 1 : 0) + (jarHint ? 1 : 0) + (argHint ? 1 : 0);
        boolean minecraft = strong >= 2; // never on the executable name alone
        if (!minecraft && (mainHint || jarHint)) problems.add("Only one Minecraft indicator found; not treated as Minecraft");

        String versionId = fmlVersion != null ? fmlVersion : jarVersion != null ? jarVersion : argVersion;
        if (versionId != null && versionId.startsWith("\"")) versionId = versionId.substring(1, versionId.length() - 1);
        if (versionId != null) {
            Matcher nf = NEOFORGE_ID.matcher(versionId); // NeoForge profiles: neoforge-21.11.x = Minecraft 1.21.11
            if (nf.matches()) versionId = "1." + nf.group(1) + "." + nf.group(2);
        }
        GameVersion version = resolveVersion(versionId);
        if (version == GameVersion.UNKNOWN && versionId != null) {
            // custom profile names such as "1.8.9-OptiFine_HD_U_M5" keep the base version first
            for (GameVersion v : GameVersion.values()) {
                if (v.supported() && versionId.startsWith(v.id() + "-")) { version = v; if (loader == null || loader.equals("Vanilla")) loader = "Modified (" + versionId + ")"; }
            }
        }

        String javaVersion = p.getOrDefault("java.version", "?");
        int javaMajor = javaMajor(javaVersion);
        if (minecraft) {
            if (version == GameVersion.UNKNOWN) problems.add("Minecraft version " + versionId + " is not supported (supported: 1.8.9, 1.21.11)");
            if (loader != null && !SUPPORTED_LOADERS.contains(loader) && !loader.startsWith("Modified ("))
                problems.add("Loader " + loader + " is not supported (supported: vanilla, OptiFine, Forge)");
            if (version == GameVersion.V1_8_9 && javaMajor != 8) problems.add("1.8.9 normally runs on Java 8; this JVM is Java " + javaMajor);
            if (version == GameVersion.V1_21_11 && javaMajor < 21) problems.add("1.21.11 requires Java 21+; this JVM is Java " + javaMajor);
            if (!gameDirOk) problems.add("Game directory not found: " + gameDir);
            String vm = p.getOrDefault("java.vm.name", "");
            if (vm.contains("OpenJ9") || vm.contains("J9")) problems.add("OpenJ9 VM: attach is untested");
        }
        boolean supported = minecraft && problems.isEmpty();
        return new MinecraftProcess(f.pid(), f.processName(), f.executable(), javaVersion, javaMajor,
                p.get("java.home"), p.get("java.vm.name"), mainClass, Redactor.redact(full), gameDir, versionId,
                supported ? version : (minecraft ? version : GameVersion.UNKNOWN), loader == null ? "Unknown" : loader,
                minecraft, supported, evidence, problems);
    }

    public static GameVersion resolveVersion(String id) { return GameVersion.fromId(id); }

    public static int javaMajor(String v) {
        if (v == null) return 0;
        if (v.startsWith("1.")) v = v.substring(2);
        int i = 0;
        while (i < v.length() && Character.isDigit(v.charAt(i))) i++;
        try { return Integer.parseInt(v.substring(0, i)); } catch (NumberFormatException e) { return 0; }
    }

    private static String arg(Pattern pat, String a, String b) {
        for (String s : new String[] { a, b }) {
            if (s == null) continue;
            Matcher m = pat.matcher(s);
            if (m.find()) return m.group(1);
        }
        return null;
    }

    private static String first(String... s) {
        for (String x : s) if (x != null && !x.isBlank()) return x;
        return null;
    }
}
