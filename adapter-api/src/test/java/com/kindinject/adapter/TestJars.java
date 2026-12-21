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

    /**
     * Loads {@code bytes} as class {@code internalName} in a fresh class loader that serves every
     * other class from the real client jar (plus the game libraries listed in
     * {@code <mc dir>/libs-<version>.txt}, one path per line or ':'-separated, when present) and
     * initializes it, so the JVM's own verifier runs on the stack map frames. ASM's analyzer
     * recomputes frames and cannot find frame errors; this can.
     *
     * @return null when the class verified, otherwise the (non verification) problem that stopped
     *         the check, e.g. a missing library; a VerifyError is rethrown as an AssertionError.
     */
    public static Throwable jvmVerify(File jar, String version, final String internalName, final byte[] bytes) throws IOException {
        java.util.List<java.net.URL> urls = new java.util.ArrayList<>();
        File libs = new File(dir(), "libs-" + version + ".txt");
        if (libs.isFile()) {
            for (String p : new String(java.nio.file.Files.readAllBytes(libs.toPath()), "UTF-8").split("[:\\n]")) {
                if (!p.trim().isEmpty() && new File(p.trim()).isFile()) urls.add(new File(p.trim()).toURI().toURL());
            }
        }
        final ZipFile z = new ZipFile(jar);
        ClassLoader libLoader = new java.net.URLClassLoader(urls.toArray(new java.net.URL[0]), TestJars.class.getClassLoader());
        ClassLoader l = new ClassLoader(libLoader) {
            @Override
            protected Class<?> loadClass(String n, boolean resolve) throws ClassNotFoundException {
                synchronized (getClassLoadingLock(n)) {
                    Class<?> c = findLoadedClass(n);
                    if (c == null) {
                        String in = n.replace('.', '/');
                        byte[] b = null;
                        if (in.equals(internalName)) b = bytes;
                        else if (!in.startsWith("java/") && !in.startsWith("com/kindinject/")) {
                            ZipEntry e = z.getEntry(in + ".class");
                            if (e != null) {
                                try (InputStream is = z.getInputStream(e)) { b = is.readAllBytes(); }
                                catch (IOException ex) { throw new ClassNotFoundException(n, ex); }
                            }
                        }
                        c = b != null ? defineClass(n, b, 0, b.length) : super.loadClass(n, false);
                    }
                    if (resolve) resolveClass(c);
                    return c;
                }
            }
        };
        try {
            Class.forName(internalName.replace('/', '.'), true, l);
            return null;
        } catch (VerifyError e) {
            throw new AssertionError("JVM rejected " + internalName + ": " + e.getMessage(), e);
        } catch (Throwable t) {
            // verification passed if the failure happened during <clinit>
            if (t instanceof ExceptionInInitializerError) return null;
            return new Exception(t + " (" + urls.size() + " game libraries from " + libs + ")", t);
        } finally {
            z.close();
        }
    }

    public static MethodNode method(ClassNode cn, String name, String desc) {
        for (MethodNode m : cn.methods) if (m.name.equals(name) && m.desc.equals(desc)) return m;
        return null;
    }
}
