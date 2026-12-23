package com.kindinject.client;

import com.kindinject.client.command.Command;
import com.kindinject.client.command.CommandManager;
import com.kindinject.client.event.ChatSendEvent;
import com.kindinject.client.game.GameBridge;
import com.kindinject.client.enums.ChatColors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CommandManagerTest {
    @TempDir File dir;
    final List<String> printed = new ArrayList<>();
    final List<String> sent = new ArrayList<>();
    final List<List<String>> runs = new ArrayList<>();
    Client client;
    CommandManager manager;

    @BeforeEach
    void setUp() {
        Client.resetForTests();
        client = Client.create(new ClientContext(com.kindinject.common.GameVersion.V1_8_9, "8", dir, ClientLogger.STDOUT));
        client.setGameBridge(new GameBridge() {
            public boolean isInWorld() { return true; }
            public void printChat(String text) { printed.add(text); }
            public void sendChat(String text) { sent.add(text); }
        });
        manager = client.commands();
        manager.commands.add(new Command(new ArrayList<>(Arrays.asList("toggle", "t"))) {
            public void runCommand(ArrayList<String> args) { runs.add(args); }
        });
    }

    @AfterEach
    void tearDown() { Client.release(); }

    private boolean send(String line) {
        return client.eventBus().post(new ChatSendEvent(line)).isCancelled();
    }

    @Test
    void runsByNameAndAliasIgnoringCaseWithNameFirst() {
        assertTrue(send(".toggle Sprint"));
        assertTrue(send(".T   Fly  now"));
        assertEquals("[[toggle, Sprint], [T, Fly, now]]", runs.toString());
        assertTrue(printed.isEmpty());
    }

    @Test
    void onlyDotFollowedByLetterOrDigitIsACommand() {
        assertFalse(send("hello"));
        assertFalse(send("..."));
        assertFalse(send(". hi"));
        assertFalse(send("."));
        assertTrue(runs.isEmpty());
        assertTrue(printed.isEmpty());
    }

    @Test
    void unknownCommandIsReportedLocally() {
        assertTrue(send(".nope"));
        assertEquals(1, printed.size());
        assertTrue(printed.get(0).contains("Unknown command (\u00a7onope\u00a7r)"));
        assertTrue(printed.get(0).startsWith("\u00a77[\u00a7dKindInject\u00a77]"));
        assertTrue(sent.isEmpty());
    }

    @Test
    void emptyCommandViaHandleCommand() {
        manager.handleCommand(".   ");
        assertTrue(printed.get(0).contains("Unknown command"));
    }

    @Test
    void configCommandSavesListsAndLoadsNamedConfigs() {
        assertTrue(send(".config save pvp"));
        assertTrue(new File(dir, "kindinject/config/pvp.json").isFile());
        assertTrue(printed.get(printed.size() - 1).contains("Saved config"), printed.toString());
        printed.clear();
        assertTrue(send(".cfg list"));
        assertTrue(printed.get(0).contains("Configs:"));
        assertTrue(printed.stream().anyMatch(l -> l.contains("pvp") && l.contains("active")), printed.toString());
        printed.clear();
        assertTrue(send(".c load nothere"));
        assertTrue(printed.get(0).contains("not found"), printed.toString());
        printed.clear();
        assertTrue(send(".config load"));
        assertTrue(printed.get(0).contains("Missing config name"));
        printed.clear();
        assertTrue(send(".config l default"));
        assertEquals("default", client.config().active());
        assertTrue(sent.isEmpty());
    }

    @Test
    void colorCodes() {
        assertEquals("\u00a7aOn \u00a7lB &z", ChatColors.formatColor("&aOn &LB &z"));
    }
}
