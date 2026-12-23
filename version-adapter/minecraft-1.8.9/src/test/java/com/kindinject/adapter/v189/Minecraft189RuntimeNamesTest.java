package com.kindinject.adapter.v189;

import com.kindinject.adapter.MappingFiles;
import com.kindinject.adapter.MappingTable;
import com.kindinject.adapter.RuntimeNames;
import com.kindinject.adapter.TestJars;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.FileReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The bundled Forge 1.8.9 (SRG) overlay must equal what MCP's joined.srg says for every entry of
 * the obfuscated table. Run with -Dkindinject.regen=true to rewrite the overlay file.
 */
class Minecraft189RuntimeNamesTest {

    static MappingTable generate(File joinedSrg) throws Exception {
        final MappingFiles.SrgRuntime srg = MappingFiles.SrgRuntime.read(new FileReader(joinedSrg));
        return Minecraft189Mappings.create().remap(Minecraft189Mappings.OVERLAY_NAMESPACE,
                new MappingTable.ClassNamer() { public String map(String c) { return srg.classes.get(c); } },
                new MappingTable.MemberNamer() {
                    public String map(MappingTable.Entry e, String named) {
                        return e.kind == MappingTable.Kind.FIELD ? srg.members.get(e.owner + " " + e.name)
                                : srg.members.get(e.owner + " " + e.name + " " + e.desc);
                    }
                });
    }

    @Test
    void bundledSrgOverlayMatchesJoinedSrg() throws Exception {
        File joined = new File(TestJars.dir(), "srg189/joined.srg");
        Assumptions.assumeTrue(joined.isFile(), "MCP joined.srg not available");
        MappingTable expected = generate(joined);
        File out = new File("src/main/resources" + Minecraft189Mappings.OVERLAY_RESOURCE);
        if (Boolean.getBoolean("kindinject.regen")) Files.write(out.toPath(), expected.toOverlay().getBytes(StandardCharsets.UTF_8));
        assertEquals(expected.toOverlay(), Minecraft189Mappings.create(RuntimeNames.SRG).toOverlay());
        MappingTable.Entry mc = Minecraft189Mappings.create(RuntimeNames.SRG).get(Minecraft189Mappings.M_GET_MINECRAFT);
        assertEquals("net/minecraft/client/Minecraft", mc.owner);
        assertEquals("func_71410_x", mc.name);
        assertEquals("()Lnet/minecraft/client/Minecraft;", mc.desc);
    }
}
