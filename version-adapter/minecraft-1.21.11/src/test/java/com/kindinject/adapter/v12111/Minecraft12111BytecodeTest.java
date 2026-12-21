package com.kindinject.adapter.v12111;

import com.kindinject.adapter.GameHook;
import com.kindinject.adapter.MappingFiles;
import com.kindinject.adapter.MappingTable;
import com.kindinject.adapter.TestJars;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.File;
import java.io.FileReader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies the 1.21.11 adapter against the real obfuscated 1.21.11 client jar and Mojang's
 * client_mappings.txt. Skipped when the files are not present.
 */
class Minecraft12111BytecodeTest implements Opcodes {
    static File jar;
    static MappingTable table;

    @BeforeAll
    static void setup() {
        jar = TestJars.jar("1.21.11");
        Assumptions.assumeTrue(jar.isFile(), "1.21.11 client jar not available");
        table = Minecraft12111Mappings.create();
    }

    private static ClassNode cls(String name) throws Exception { return TestJars.node(TestJars.classBytes(jar, name)); }

    @Test
    void everyMappingExistsInRealJar() throws Exception {
        for (MappingTable.Entry e : table.all()) {
            ClassNode cn = cls(e.owner);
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
    void mappingsAgreeWithMojangClientMappings() throws Exception {
        File f = new File(TestJars.dir(), "1.21.11-client_mappings.txt");
        Assumptions.assumeTrue(f.isFile(), "client_mappings not available");
        MappingFiles.Proguard pg = MappingFiles.Proguard.read(new FileReader(f));
        Map<String, String> obfToNamed = new HashMap<>();
        for (Map.Entry<String, String> c : pg.classes.entrySet()) obfToNamed.put(c.getValue(), c.getKey());
        for (MappingTable.Entry e : table.all()) {
            String named = e.named.contains("#") ? e.named.substring(0, e.named.indexOf('#')) : e.named;
            String namedDot = named.replace('/', '.');
            assertEquals(e.owner.replace('/', '.'), pg.classes.get(namedDot), "class " + namedDot);
            if (e.kind == MappingTable.Kind.CLASS || e.name.equals("<init>")) continue;
            String member = e.named.substring(e.named.indexOf('#') + 1);
            if (e.kind == MappingTable.Kind.FIELD) {
                assertEquals(e.name, pg.members.get(namedDot + "#" + member), "field " + e.named);
            } else {
                StringBuilder params = new StringBuilder();
                for (Type t : Type.getArgumentTypes(e.desc)) {
                    if (params.length() > 0) params.append(',');
                    String cn = t.getClassName();
                    params.append(obfToNamed.getOrDefault(cn, cn));
                }
                assertEquals(e.name, pg.members.get(namedDot + "#" + member + "(" + params + ")"), "method " + e.named + "(" + params + ")");
            }
        }
    }

    @Test
    void hooksTransformRealClassesIntoValidBytecode() throws Exception {
        List<GameHook> hooks = Minecraft12111Hooks.create(table);
        assertEquals(5, hooks.size());
        for (GameHook h : hooks) {
            assertTrue(h.validate());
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
            Throwable inconclusive = TestJars.jvmVerify(jar, "1.21.11", h.getTargetClass(), all);
            if (inconclusive != null) System.out.println("JVM verification of " + h.id() + " inconclusive: " + inconclusive);
            assertNull(h.transform(out), "idempotent " + h.id());
            ClassNode a = TestJars.node(original), b = TestJars.node(out);
            assertEquals(a.methods.size(), b.methods.size());
            assertEquals(a.fields.size(), b.fields.size());
            assertEquals(a.superName, b.superName);
            assertEquals(a.version, b.version, "class file version must not change");
        }
    }

    @Test
    void keyPressLocalsMatchHookAssumptions() throws Exception {
        MethodNode m = TestJars.method(cls("gfi"), "a", "(JILgzb;)V");
        assertNotNull(m);
        assertEquals(0, m.access & ACC_STATIC, "keyPress must be an instance method: locals 1-2 long, 3 int, 4 KeyEvent");
    }

    @Test
    void generatedScreenOverridesRealScreenMethods() throws Exception {
        byte[] gen = Minecraft12111ClickGUI.generate(table);
        TestJars.verify(gen);
        ClassNode g = TestJars.node(gen);
        assertEquals("gsb", g.superName);
        // walk Screen -> AbstractContainerEventHandler + ContainerEventHandler interface defaults
        ClassNode screen = cls("gsb"), handler = cls("gmk"), iface = cls("gml");
        for (MethodNode m : g.methods) {
            if (m.name.equals("<init>")) continue;
            MethodNode o = TestJars.method(screen, m.name, m.desc);
            if (o == null) o = TestJars.method(handler, m.name, m.desc);
            if (o == null) o = TestJars.method(iface, m.name, m.desc);
            assertNotNull(o, "Screen hierarchy has no " + m.name + m.desc);
            assertEquals(0, o.access & (ACC_FINAL | ACC_STATIC | ACC_PRIVATE), m.name + m.desc);
            assertTrue((o.access & ACC_PUBLIC) != 0, "override must keep public access " + m.name + m.desc);
        }
        assertNotNull(TestJars.method(screen, "<init>", "(Lyh;)V"));
        assertNotNull(TestJars.method(cls("yh"), "b", "(Ljava/lang/String;)Lyw;"));
        assertEquals(11, g.methods.size());
    }

    /** The 0.1.0 render2d hook (TAIL code loading local 1) is rejected before it reaches the JVM. */
    @Test
    void tailHookReadingLocalsIsRejected() throws Exception {
        MappingTable.Entry gui = table.get(Minecraft12111Mappings.M_GUI_RENDER);
        com.kindinject.adapter.InsertCallHook bad = new com.kindinject.adapter.InsertCallHook("bad", gui.owner, gui.name, gui.desc,
                com.kindinject.adapter.InsertCallHook.Point.TAIL, target -> {
                    org.objectweb.asm.tree.InsnList l = new org.objectweb.asm.tree.InsnList();
                    l.add(new org.objectweb.asm.tree.VarInsnNode(ALOAD, 1));
                    l.add(new org.objectweb.asm.tree.MethodInsnNode(INVOKESTATIC, com.kindinject.bridge.HookBridge.INTERNAL_NAME, "onRender2D", "(Ljava/lang/Object;)V", false));
                    return l;
                });
        assertThrows(com.kindinject.adapter.HookException.class, () -> bad.transform(TestJars.classBytes(jar, gui.owner)));
    }

    /** A class the real game rejected (VerifyError on retransform) is also rejected by jvmVerify. */
    @Test
    void jvmVerifyDetectsFrameErrors() throws Exception {
        File dump = new File(TestJars.dir(), "bad-giq-0.1.0.class");
        Assumptions.assumeTrue(dump.isFile(), "0.1.0 bad dump not available");
        byte[] bad = java.nio.file.Files.readAllBytes(dump.toPath());
        assertThrows(AssertionError.class, () -> TestJars.jvmVerify(jar, "1.21.11", "giq", bad));
    }
}
