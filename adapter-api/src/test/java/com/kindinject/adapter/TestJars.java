package com.kindinject.adapter;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicValue;
import org.objectweb.asm.tree.analysis.BasicVerifier;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Access to the real client jars (kindinject.mc.dir) for bytecode-level tests. */
public final class TestJars {
    private TestJars() {}

    public static File dir() { return new File(System.getProperty("kindinject.mc.dir", "../mc")); }

    public static File jar(String version) { return new File(dir(), version + "-client.jar"); }

    public static byte[] classBytes(File jar, String internalName) throws IOException {
        try (ZipFile z = new ZipFile(jar)) {
            ZipEntry e = z.getEntry(internalName + ".class");
            if (e == null) throw new IOException(internalName + " not in " + jar);
            try (InputStream in = z.getInputStream(e)) {
                ByteArrayOutputStream o = new ByteArrayOutputStream();
                byte[] b = new byte[8192];
                int n;
                while ((n = in.read(b)) > 0) o.write(b, 0, n);
                return o.toByteArray();
            }
        }
    }

    public static ClassNode node(byte[] bytes) {
        ClassNode cn = new ClassNode();
        new ClassReader(bytes).accept(cn, 0);
        return cn;
    }

    /** Runs ASM's data-flow verifier over every method; throws on a stack/local type error. */
    public static void verify(byte[] bytes) throws AnalyzerException {
        ClassNode cn = node(bytes);
        for (MethodNode m : cn.methods) {
            if ((m.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0) continue;
            new Analyzer<BasicValue>(new BasicVerifier()).analyze(cn.name, m);
        }
    }

    public static MethodNode method(ClassNode cn, String name, String desc) {
        for (MethodNode m : cn.methods) if (m.name.equals(name) && m.desc.equals(desc)) return m;
        return null;
    }
}
