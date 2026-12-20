package com.kindinject.agent;

import com.kindinject.common.Stage;
import com.kindinject.common.StageResult;

import java.util.EnumMap;
import java.util.Map;

/** Stage results of this JVM's injection. Survives re-attach because the agent stays loaded. */
public final class AgentState {
    public static final class Record {
        public final StageResult result;
        public final String message;
        Record(StageResult r, String m) { result = r; message = m; }
    }

    private final Map<Stage, Record> stages = new EnumMap<Stage, Record>(Stage.class);

    public synchronized void set(Stage s, StageResult r, String message) { stages.put(s, new Record(r, message)); }

    public synchronized void clear() { stages.clear(); }

    public synchronized Record get(Stage s) { return stages.get(s); }

    public synchronized Map<Stage, Record> snapshot() { return new EnumMap<Stage, Record>(stages); }

    public synchronized boolean allRequiredOk() {
        for (Stage s : Stage.values()) {
            if (!s.required() || s == Stage.COMPLETE) continue;
            Record r = stages.get(s);
            if (r == null || r.result != StageResult.OK) return false;
        }
        return true;
    }
}
