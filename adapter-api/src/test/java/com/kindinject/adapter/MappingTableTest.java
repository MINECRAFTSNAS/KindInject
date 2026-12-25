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

    @org.junit.jupiter.api.Test
    void optionalEntriesDoNotFailTheRequiredCheck() {
        MappingTable t = new MappingTable("t")
                .cls("a/String", "java/lang/String")
                .method("a/Missing#x", "no/such/Owner", "x", "()V")
                .optional("a/Missing#x");
        java.util.List<String> skipped = new java.util.ArrayList<String>();
        org.junit.jupiter.api.Assertions.assertTrue(t.requiredProblems(getClass().getClassLoader(), skipped).isEmpty());
        org.junit.jupiter.api.Assertions.assertEquals(1, skipped.size());
        org.junit.jupiter.api.Assertions.assertFalse(t.isUsable("a/Missing#x"));
        org.junit.jupiter.api.Assertions.assertTrue(t.isUsable("a/String"));
        t.optional(new String[0]);
        org.junit.jupiter.api.Assertions.assertEquals(1, t.verify(getClass().getClassLoader()).size());
    }
}
