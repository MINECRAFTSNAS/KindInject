package com.kindinject.adapter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MappingTableTest {
    static class Holder { int value; }

    @Test
    void verifiesAgainstLiveClasses() {
        MappingTable t = new MappingTable("test")
                .cls("java/lang/String", "java/lang/String")
                .method("String#length", "java/lang/String", "length", "()I")
                .staticMethod("String#valueOf", "java/lang/String", "valueOf", "(I)Ljava/lang/String;")
                .method("Holder#<init>", "com/kindinject/adapter/MappingTableTest$Holder", "<init>", "()V")
                .field("Holder#value", "com/kindinject/adapter/MappingTableTest$Holder", "value", "I");
        assertTrue(t.verify(getClass().getClassLoader()).isEmpty());
        t.method("String#bogus", "java/lang/String", "length", "(I)I");
        assertEquals(1, t.verify(getClass().getClassLoader()).size());
        assertThrows(IllegalStateException.class, () -> t.cls("java/lang/String", "x"));
        assertThrows(HookException.class, () -> t.get("missing"));
    }
}
