package com.kindinject.client;

import com.kindinject.client.command.Command;
import com.kindinject.client.command.CommandManager;
import com.kindinject.client.game.GameBridge;
import com.kindinject.client.util.ChatColors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CommandManagerTest {
    @TempDir File dir;
    final List<String> printed = new ArrayList<>();
    final List<String> sent = new ArrayList<>();
    CommandManager manager;
    final List<List<String>> runs = new ArrayList<>();

    @BeforeEach
    void setUp() {
        Client.resetForTests();
        Client c = Client.create(new ClientContext(com.kindinject.common.GameVersion.V1_8_9, "8", dir, ClientLogger.STDOUT));
        c.setGameBridge(new GameBridge() {
            public boolean isInWorld() { return true; }
            public void printChat(String text) { printed.add(text); }
            public void sendChat(String text) { sent.add(text); }
        });
        manager = c.commands();
        manager.register(new Command("toggle <module>", "toggle", "t") {
            public void runCommand(List<String> args) {
                if (args.isEmpty()) throw new IllegalArgumentException("module missing");
                runs.add(args);
            }
        });
    }

    @AfterEach
    void tearDown() { Client.release(); }

    @Test
    void runsByNameAndAliasIgnoringCase() {
        assertTrue(manager.handleCommand(".toggle Sprint"));
        assertTrue(manager.handleCommand(".T   Fly  now"));
        assertEquals("[[Sprint], [Fly, now]]", runs.toString());
        assertTrue(printed.isEmpty());
        assertTrue(sent.isEmpty());
    }

    @Test
    void normalChatIsNotACommand() {
        assertFalse(manager.handleCommand("hello"));
        assertTrue(runs.isEmpty());
    }

    @Test
    void unknownEmptyAndBadUsageReportLocally() {
        assertTrue(manager.handleCommand(".nope"));
        assertTrue(manager.handleCommand(".   "));
        assertTrue(manager.handleCommand(".toggle"));
        assertEquals(3, printed.size());
        assertTrue(printed.get(2).contains("toggle <module>"));
        assertTrue(sent.isEmpty());
    }

    @Test
    void duplicateNamesAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> manager.register(new Command("x", "T") {
            public void runCommand(List<String> args) {}
        }));
    }

    @Test
    void colorCodes() {
        assertEquals("\u00a7aOn \u00a7lB &z", ChatColors.formatColor("&aOn &LB &z"));
    }
}
