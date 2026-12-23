package com.kindinject.client.util;

import com.kindinject.client.Client;
import com.kindinject.client.enums.ChatColors;
import com.kindinject.client.game.GameBridge;

/** Chat output for client code. Goes through GameBridge, so it works on every game version. */
public final class ChatUtil {
    private ChatUtil() {}

    private static GameBridge bridge() {
        Client c = Client.get();
        return c == null ? null : c.gameBridge();
    }

    /** Local message with "&" colour codes, such as "&aEnabled". */
    public static void sendFormatted(String text) {
        sendRaw(ChatColors.formatColor(text));
    }

    /** Local message, shown as-is. */
    public static void sendRaw(String text) {
        GameBridge b = bridge();
        if (b != null && b.isInWorld()) b.printChat(text);
    }

    /** Sends a chat line to the server as the player. */
    public static void sendMessage(String text) {
        GameBridge b = bridge();
        if (b != null && b.isInWorld()) b.sendChat(text);
    }
}
