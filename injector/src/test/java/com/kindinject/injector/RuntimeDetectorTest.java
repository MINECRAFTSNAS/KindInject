package com.kindinject.injector;

import com.kindinject.common.GameVersion;
import com.kindinject.injector.process.MinecraftProcess;
import com.kindinject.injector.process.Redactor;
import com.kindinject.injector.process.RuntimeDetector;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RuntimeDetectorTest {
    private final RuntimeDetector d = new RuntimeDetector(f -> true);

    private static Map<String, String> props(String javaVersion, String command, String cp) {
        Map<String, String> p = new HashMap<>();
        p.put("java.version", javaVersion);
        p.put("java.home", "C:\\Java");
        p.put("java.vm.name", "OpenJDK 64-Bit Server VM");
        p.put("sun.java.command", command);
        p.put("java.class.path", cp);
        p.put("user.dir", "C:\\Users\\a\\AppData\\Roaming\\.minecraft");
        return p;
    }

    private MinecraftProcess run(String java, String cmd, String cp) {
        return d.analyze(new RuntimeDetector.JvmFacts(100, "javaw.exe", "C:\\Java\\bin\\javaw.exe", cmd, props(java, cmd, cp), null));
    }

    static final String CMD189 = "net.minecraft.client.main.Main --username Steve --version 1.8.9 --gameDir C:\\mc --assetsDir C:\\mc\\assets --assetIndex 1.8 --uuid 0123 --accessToken SECRET123 --userProperties {}";
    static final String CP189 = "C:\\mc\\libraries\\lwjgl.jar;C:\\mc\\versions\\1.8.9\\1.8.9.jar";

    @Test
    void vanilla189OnJava8() {
        MinecraftProcess p = run("1.8.0_51", CMD189, CP189);
        assertTrue(p.minecraft());
        assertTrue(p.supported(), p.problems().toString());
        assertEquals(GameVersion.V1_8_9, p.version());
        assertEquals("Vanilla", p.loader());
        assertEquals(8, p.javaMajor());
        assertEquals("C:\\mc", p.gameDir());
        assertFalse(p.commandLine().contains("SECRET123"), "access token must be redacted");
    }

    @Test
    void vanilla12111OnJava21() {
        String cmd = "net.minecraft.client.main.Main --username Alex --version 1.21.11 --gameDir /home/a/.minecraft --assetIndex 29 --accessToken t";
        MinecraftProcess p = run("21.0.7", cmd, "/home/a/.minecraft/versions/1.21.11/1.21.11.jar:/x/log4j.jar");
        assertTrue(p.supported(), p.problems().toString());
        assertEquals(GameVersion.V1_21_11, p.version());
        assertEquals(21, p.javaMajor());
    }

    @Test
    void nameAloneIsNeverMinecraft() {
        MinecraftProcess p = run("21", "org.gradle.launcher.daemon.bootstrap.GradleDaemon 8.10", "/gradle/lib.jar");
        assertFalse(p.minecraft());
        MinecraftProcess q = run("21", "com.example.Main --minecraft-like", "/minecraft-tools.jar");
        assertFalse(q.minecraft());
    }

    @Test
    void unsupportedVersionLoaderAndJava() {
        assertFalse(run("1.8.0_51", CMD189.replace("1.8.9", "1.12.2"), CP189.replace("1.8.9", "1.12.2")).supported());
        MinecraftProcess fabric = run("21.0.7", "net.fabricmc.loader.impl.launch.knot.KnotClient --version fabric-loader-0.17-1.21.11 --assetIndex 29 --gameDir /mc",
                "/mc/libraries/fabric-loader-0.17.jar:/mc/versions/1.21.11/1.21.11.jar");
        assertTrue(fabric.minecraft());
        assertFalse(fabric.supported());
        assertEquals("Fabric", fabric.loader());
        MinecraftProcess j17 = run("17.0.2", CMD189, CP189);
        assertFalse(j17.supported());
        assertTrue(j17.problems().stream().anyMatch(s -> s.contains("Java 8")));
    }

    @Test
    void redactsSecrets() {
        assertEquals("a --accessToken <redacted> b", Redactor.redact("a --accessToken eyJhbGci b"));
        assertEquals("-Dauth.token=<redacted> x", Redactor.redact("-Dauth.token=abc x"));
    }

    @Test
    void javaMajorParsing() {
        assertEquals(8, RuntimeDetector.javaMajor("1.8.0_412"));
        assertEquals(21, RuntimeDetector.javaMajor("21.0.7"));
        assertEquals(17, RuntimeDetector.javaMajor("17"));
    }
}
