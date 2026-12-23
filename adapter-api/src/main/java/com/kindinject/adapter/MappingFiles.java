package com.kindinject.adapter;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Readers for official mapping files, used to cross-check the built-in {@link MappingTable}s
 * (tests and diagnostics). Not needed at runtime.
 */
public final class MappingFiles {
    private MappingFiles() {}

    /** Mojang ProGuard client_mappings.txt: named -> obfuscated. */
    public static final class Proguard {
        public final Map<String, String> classes = new HashMap<String, String>();       // a.b.C -> obf
        /** "a.b.C#name(namedParamTypes)" -> obf name, plus "a.b.C#field" -> obf name. */
        public final Map<String, String> members = new HashMap<String, String>();

        private static final Pattern CLASS = Pattern.compile("^(\\S+) -> (\\S+):$");
        private static final Pattern METHOD = Pattern.compile("^(?:\\d+:\\d+:)?(\\S+) ([^ (]+)\\(([^)]*)\\)(?::\\d+:\\d+)? -> (\\S+)$");
        private static final Pattern FIELD = Pattern.compile("^(\\S+) ([^ (]+) -> (\\S+)$");

        public static Proguard read(Reader in) throws IOException {
            Proguard p = new Proguard();
            BufferedReader r = new BufferedReader(in);
            String line, cur = null;
            while ((line = r.readLine()) != null) {
                if (line.isEmpty() || line.startsWith("#")) continue;
                if (!line.startsWith(" ")) {
                    Matcher m = CLASS.matcher(line);
                    if (m.matches()) { cur = m.group(1); p.classes.put(cur, m.group(2)); }
                    continue;
                }
                String s = line.trim();
                Matcher m = METHOD.matcher(s);
                if (m.matches()) { p.members.put(cur + "#" + m.group(2) + "(" + m.group(3) + ")", m.group(4)); continue; }
                m = FIELD.matcher(s);
                if (m.matches()) p.members.put(cur + "#" + m.group(2), m.group(3));
            }
            return p;
        }
    }

    /** MCP/SRG: joined.srg (notch -> srg) plus methods.csv / fields.csv (srg -> mcp). */
    public static final class Srg {
        public final Map<String, String> classes = new HashMap<String, String>();   // net/minecraft/client/Minecraft -> ave
        /** "mcpOwner#mcpName mcpDesc" -> "notchOwner notchName notchDesc" for methods; "mcpOwner#mcpField" -> "notchOwner notchField". */
        public final Map<String, String> members = new HashMap<String, String>();

        public static Srg read(Reader joinedSrg, Reader methodsCsv, Reader fieldsCsv) throws IOException {
            Map<String, String> mcpNames = new HashMap<String, String>();
            readCsv(methodsCsv, mcpNames);
            readCsv(fieldsCsv, mcpNames);
            Srg s = new Srg();
            BufferedReader r = new BufferedReader(joinedSrg);
            String line;
            while ((line = r.readLine()) != null) {
                String[] p = line.split(" ");
                if (line.startsWith("CL: ")) {
                    s.classes.put(p[2], p[1]);
                } else if (line.startsWith("FD: ")) {
                    String notch = p[1], srg = p[2];
                    String srgOwner = srg.substring(0, srg.lastIndexOf('/'));
                    String srgName = srg.substring(srg.lastIndexOf('/') + 1);
                    String mcp = mcpNames.containsKey(srgName) ? mcpNames.get(srgName) : srgName;
                    int i = notch.lastIndexOf('/');
                    s.members.put(srgOwner + "#" + mcp, notch.substring(0, i) + " " + notch.substring(i + 1));
                } else if (line.startsWith("MD: ")) {
                    String notch = p[1], notchDesc = p[2], srg = p[3], srgDesc = p[4];
                    String srgOwner = srg.substring(0, srg.lastIndexOf('/'));
                    String srgName = srg.substring(srg.lastIndexOf('/') + 1);
                    String mcp = mcpNames.containsKey(srgName) ? mcpNames.get(srgName) : srgName;
                    int i = notch.lastIndexOf('/');
                    s.members.put(srgOwner + "#" + mcp + " " + srgDesc, notch.substring(0, i) + " " + notch.substring(i + 1) + " " + notchDesc);
                }
            }
            return s;
        }

        private static void readCsv(Reader in, Map<String, String> out) throws IOException {
            BufferedReader r = new BufferedReader(in);
            String line = r.readLine(); // header
            while ((line = r.readLine()) != null) {
                String[] p = line.split(",", 3);
                if (p.length >= 2) out.put(p[0], p[1]);
            }
        }
    }

    /** joined.srg read from the obfuscated side: what Forge 1.8.9 calls each obfuscated name at runtime. */
    public static final class SrgRuntime {
        /** notch class -> MCP class name (Forge's runtime class name). */
        public final Map<String, String> classes = new HashMap<String, String>();
        /** "notchOwner name notchDesc" -> SRG method name; "notchOwner name" -> SRG field name. */
        public final Map<String, String> members = new HashMap<String, String>();

        public static SrgRuntime read(Reader joinedSrg) throws IOException {
            SrgRuntime s = new SrgRuntime();
            BufferedReader r = new BufferedReader(joinedSrg);
            String line;
            while ((line = r.readLine()) != null) {
                String[] p = line.split(" ");
                if (line.startsWith("CL: ")) {
                    s.classes.put(p[1], p[2]);
                } else if (line.startsWith("FD: ")) {
                    int i = p[1].lastIndexOf('/');
                    s.members.put(p[1].substring(0, i) + " " + p[1].substring(i + 1), p[2].substring(p[2].lastIndexOf('/') + 1));
                } else if (line.startsWith("MD: ")) {
                    int i = p[1].lastIndexOf('/');
                    s.members.put(p[1].substring(0, i) + " " + p[1].substring(i + 1) + " " + p[2], p[3].substring(p[3].lastIndexOf('/') + 1));
                }
            }
            return s;
        }
    }
}
