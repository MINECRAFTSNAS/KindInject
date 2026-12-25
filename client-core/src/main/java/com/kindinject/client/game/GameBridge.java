package com.kindinject.client.game;

import com.kindinject.client.enums.PacketKind;

/**
 * Everything client-core needs from the game, as plain Java types.
 * Each version adapter implements it once (1.8.9 and 1.21.11); client-core never imports net.minecraft.
 */
public interface GameBridge {
    /** True while a player is in a world (thePlayer != null). */
    boolean isInWorld();

    /** Shows a line in the local chat only; nothing is sent to the server. */
    void printChat(String text);

    /** Sends a chat line to the server as the player. */
    void sendChat(String text);

    /** Holds or releases the game's sprint key, as if the player pressed it. */
    default void setSprintKeyDown(boolean down) {}

    /** True while the F3 debug screen is shown. */
    default boolean isDebugScreenOpen() { return false; }

    default void sendPacketNoEvent(Object packetHandle) {}

    default PacketKind classifyPacket(Object packetHandle) {
        return PacketKind.OTHER;
    }

    default boolean isPlayerDead() {
        return false;
    }
}
