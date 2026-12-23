package com.kindinject.adapter.v12111;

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
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The bundled Forge/NeoForge 1.21.11 (Mojang names) overlay must agree with Mojang's
 * client_mappings.txt: every class maps back to its official name and every member name exists
 * on its official owner. Run with -Dkindinject.regen=true to rewrite the overlay file.
 */
class Minecraft12111RuntimeNamesTest {

    static MappingTable generate(File mappings) throws Exception {
        final MappingFiles.Proguard pg = MappingFiles.Proguard.read(new FileReader(mappings));
        final Map<String, String> obfToNamed = new HashMap<>();
        for (Map.Entry<String, String> e : pg.classes.entrySet()) obfToNamed.put(e.getValue().replace('.', '/'), e.getKey().replace('.', '/'));
        return Minecraft12111Mappings.create().remap(Minecraft12111Mappings.OVERLAY_NAMESPACE,
                new MappingTable.ClassNamer() { public String map(String c) { return obfToNamed.get(c); } },
                new MappingTable.MemberNamer() {
                    public String map(MappingTable.Entry e, String named) {
                        String owner = obfToNamed.get(e.owner).replace('/', '.');
                        String prefix = owner + "#" + named;
                        for (Map.Entry<String, String> m : pg.members.entrySet()) {
                            String k = m.getKey();
                            boolean match = e.kind == MappingTable.Kind.FIELD ? k.equals(prefix) : k.startsWith(prefix + "(");
                            if (match && m.getValue().equals(e.name)) return named;
                        }
                        return null; // name in the table is not Mojang's name for that member
                    }
                });
    }

    @Test
    void bundledMojangOverlayMatchesClientMappings() throws Exception {
        File mappings = new File(TestJars.dir(), "1.21.11-client_mappings.txt");
        Assumptions.assumeTrue(mappings.isFile(), "client_mappings.txt not available");
        MappingTable expected = generate(mappings);
        File out = new File("src/main/resources" + Minecraft12111Mappings.OVERLAY_RESOURCE);
        if (Boolean.getBoolean("kindinject.regen")) Files.write(out.toPath(), expected.toOverlay().getBytes(StandardCharsets.UTF_8));
        assertEquals(expected.toOverlay(), Minecraft12111Mappings.create(RuntimeNames.MOJANG).toOverlay());
        MappingTable.Entry tick = Minecraft12111Mappings.create(RuntimeNames.MOJANG).get(Minecraft12111Mappings.M_TICK);
        assertEquals("net/minecraft/client/Minecraft", tick.owner);
        assertEquals("tick", tick.name);
    }
}
