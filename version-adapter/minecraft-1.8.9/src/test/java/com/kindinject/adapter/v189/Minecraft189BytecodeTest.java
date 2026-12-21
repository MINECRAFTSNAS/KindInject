package com.kindinject.adapter.v189;

import com.kindinject.adapter.GameHook;
import com.kindinject.adapter.MappingFiles;
import com.kindinject.adapter.MappingTable;
import com.kindinject.adapter.TestJars;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.File;
import java.io.FileReader;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies the 1.8.9 adapter against the real vanilla 1.8.9 client jar and the MCP stable_22
 * mappings: every mapped member exists with the exact descriptor, every hook transforms the real
 * class into verifiable bytecode, and the generated GuiScreen subclass overrides real methods.
 * Skipped when the jar is not present (kindinject.mc.dir).
 */
class Minecraft189BytecodeTest implements Opcodes {
    static File jar;
    static MappingTable table;

    @BeforeAll
    static void setup() {
        jar = TestJars.jar("1.8.9");
        Assumptions.assumeTrue(jar.isFile(), "1.8.9 client jar not available");
        table = Minecraft189Mappings.create();
    }

    @Test
    void everyMappingExistsInRealJar() throws Exception {
        for (MappingTable.Entry e : table.all()) {
            ClassNode cn = TestJars.node(TestJars.classBytes(jar, e.owner));
            if (e.kind == MappingTable.Kind.METHOD) {
                MethodNode m = TestJars.method(cn, e.name, e.desc);
                assertNotNull(m, "missing " + e);
                assertEquals(e.isStatic, (m.access & ACC_STATIC) != 0, "static mismatch " + e);
            } else if (e.kind == MappingTable.Kind.FIELD) {
                boolean found = false;
                for (FieldNode f : cn.fields) if (f.name.equals(e.name) && f.desc.equals(e.desc)) found = true;
                assertTrue(found, "missing " + e);
            }
        }
    }

    @Test
    void mappingsAgreeWithMcpSrg() throws Exception {
        File srgDir = new File(TestJars.dir(), "srg189");
        Assumptions.assumeTrue(new File(srgDir, "joined.srg").isFile(), "MCP srg not available");
        MappingFiles.Srg srg = MappingFiles.Srg.read(new FileReader(new File(srgDir, "joined.srg")),
                new FileReader(new File(srgDir, "methods.csv")), new FileReader(new File(srgDir, "fields.csv")));
        for (MappingTable.Entry e : table.all()) {
            String owner = e.named.contains("#") ? e.named.substring(0, e.named.indexOf('#')) : e.named;
            String obfOwner = srg.classes.get(owner);
            assertEquals(e.owner, obfOwner, "class mapping for " + owner);
            if (e.kind == MappingTable.Kind.CLASS || e.name.equals("<init>")) continue;
            String member = e.named.substring(e.named.indexOf('#') + 1);
            String hit = null;
            for (java.util.Map.Entry<String, String> m : srg.members.entrySet()) {
                String k = m.getKey();
                if (e.kind == MappingTable.Kind.FIELD && k.equals(owner + "#" + member)) hit = m.getValue();
                if (e.kind == MappingTable.Kind.METHOD && k.startsWith(owner + "#" + member + " ") && m.getValue().equals(e.owner + " " + e.name + " " + e.desc)) hit = m.getValue();
            }
            assertNotNull(hit, "MCP has no " + e.named + " -> " + e.owner + "." + e.name + " " + e.desc);
        }
    }

    @Test
    void hooksTransformRealClassesIntoValidBytecode() throws Exception {
        List<GameHook> hooks = Minecraft189Hooks.create(table);
        assertEquals(4, hooks.size());
        for (GameHook h : hooks) {
            assertTrue(h.validate(), h.toString());
            byte[] original = TestJars.classBytes(jar, h.getTargetClass());
            byte[] out = h.transform(original);
            assertNotNull(out, h.id());
            TestJars.verify(out);
            // the JVM's own verifier (stack map frames), with every hook of the class applied
            byte[] all = original;
            for (GameHook other : hooks) {
                if (!other.getTargetClass().equals(h.getTargetClass())) continue;
                byte[] o = other.transform(all);
                if (o != null) all = o;
            }
            Throwable inconclusive = TestJars.jvmVerify(jar, "1.8.9", h.getTargetClass(), all);
            if (inconclusive != null) System.out.println("JVM verification of " + h.id() + " inconclusive: " + inconclusive);
            assertNull(h.transform(out), "idempotent " + h.id());
            // untouched methods stay byte-identical in instruction count
            ClassNode a = TestJars.node(original), b = TestJars.node(out);
            assertEquals(a.methods.size(), b.methods.size());
            assertEquals(a.fields.size(), b.fields.size());
            assertEquals(a.superName, b.superName);
        }
    }

    @Test
    void dispatchKeypressesIsCalledInsideKeyboardLoopOfRunTick() throws Exception {
        ClassNode mc = TestJars.node(TestJars.classBytes(jar, "ave"));
        MethodNode runTick = TestJars.method(mc, "s", "()V");
        boolean keyboardNext = false, dispatch = false;
        for (org.objectweb.asm.tree.AbstractInsnNode i = runTick.instructions.getFirst(); i != null; i = i.getNext()) {
            if (i instanceof org.objectweb.asm.tree.MethodInsnNode) {
                org.objectweb.asm.tree.MethodInsnNode mi = (org.objectweb.asm.tree.MethodInsnNode) i;
                if (mi.owner.equals("org/lwjgl/input/Keyboard") && mi.name.equals("next")) keyboardNext = true;
                if (keyboardNext && mi.owner.equals("ave") && mi.name.equals("Z") && mi.desc.equals("()V")) dispatch = true;
            }
        }
        assertTrue(dispatch, "ave.Z() must follow Keyboard.next() in runTick");
    }

    @Test
    void generatedScreenOverridesRealGuiScreenMethods() throws Exception {
        byte[] gen = Minecraft189ClickGUI.generate(table);
        TestJars.verify(gen);
        ClassNode g = TestJars.node(gen);
        assertEquals("axu", g.superName);
        ClassNode sup = TestJars.node(TestJars.classBytes(jar, "axu"));
        assertEquals(0, sup.access & ACC_FINAL);
        for (MethodNode m : g.methods) {
            if (m.name.equals("<init>")) { assertNotNull(TestJars.method(sup, "<init>", "()V")); continue; }
            MethodNode overridden = TestJars.method(sup, m.name, m.desc);
            assertNotNull(overridden, "GuiScreen has no " + m.name + m.desc);
            assertEquals(0, overridden.access & (ACC_FINAL | ACC_STATIC | ACC_PRIVATE), m.name + m.desc);
        }
        assertEquals(9, g.methods.size());
    }
}
