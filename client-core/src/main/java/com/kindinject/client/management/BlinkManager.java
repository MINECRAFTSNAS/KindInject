package com.kindinject.client.management;

import com.kindinject.client.Client;
import com.kindinject.client.enums.PacketKind;
import com.kindinject.client.game.GameBridge;

import java.util.Deque;
import java.util.concurrent.ConcurrentLinkedDeque;

public class BlinkManager {
    public enum BlinkModules{
        NONE,
        BLINK,
        OTHER,
    }

    private BlinkModules blinkModules = BlinkModules.NONE;
    private boolean blinking = false;
    private final Deque<Object> blinkedPackets = new ConcurrentLinkedDeque<>();

    public boolean setBlinkState(Boolean state, BlinkModules modules){
        if (modules == BlinkModules.NONE){
            return false;
        }
        if (state){
            blinkModules = modules;
            blinking = true;
            return true;
        }

        if (blinkModules != modules) {
            return false;
        }

        blinking = false;
        blinkedPackets.clear();
        blinkModules = BlinkModules.NONE;
        return true;
    }

    public BlinkModules getBlinkModules(){
        return blinkModules;
    }

    public boolean isBlinking() {
        return blinking;
    }

    public long countMovement() {
        GameBridge bridge = Client.get().gameBridge();
        if (bridge == null){
            return 0L;
        }
        long count = 0;
        for (Object packet : blinkedPackets) {
            if (bridge.classifyPacket(packet) == PacketKind.PLAYER_MOVEMENT){
                count++;
            }
        }
        return count;
    }

    public boolean offerPacket(Object packetHandle) {
        if (!blinking) {
            return false;
        }
        GameBridge bridge = Client.get().gameBridge();
        if (bridge != null) {
            PacketKind kind = bridge.classifyPacket(packetHandle);
            if (kind == PacketKind.KEEP_ALIVE || kind == PacketKind.CHAT_MESSAGE) {
                return false;
            }

            if (blinkedPackets.isEmpty() && kind == PacketKind.CONFIRM_TRANSACTION) {
                return false;
            }
        }

        blinkedPackets.offer(packetHandle);
        return true;
    }
}

