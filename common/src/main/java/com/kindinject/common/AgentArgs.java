package com.kindinject.common;

import java.util.LinkedHashMap;
import java.util.Map;

/** Agent argument string: key=value pairs separated by ';'. Values may not contain ';'. */
public final class AgentArgs {
    private final Map<String, String> values = new LinkedHashMap<String, String>();

    public static AgentArgs parse(String raw) {
        AgentArgs a = new AgentArgs();
        if (raw == null) return a;
        for (String part : raw.split(";")) {
            int i = part.indexOf('=');
            if (i <= 0) continue;
            a.values.put(part.substring(0, i).trim(), part.substring(i + 1).trim());
        }
        return a;
    }

    public AgentArgs put(String key, Object value) {
        String v = String.valueOf(value);
        if (v.indexOf(';') >= 0 || key.indexOf(';') >= 0 || key.indexOf('=') >= 0) {
            throw new IllegalArgumentException("Illegal character in agent argument " + key);
        }
        values.put(key, v);
        return this;
    }

    public String get(String key) { return values.get(key); }

    public String get(String key, String def) {
        String v = values.get(key);
        return v == null ? def : v;
    }

    public int getInt(String key, int def) {
        try { return Integer.parseInt(values.get(key)); } catch (Exception e) { return def; }
    }

    public String encode() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : values.entrySet()) {
            if (sb.length() > 0) sb.append(';');
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }
}
