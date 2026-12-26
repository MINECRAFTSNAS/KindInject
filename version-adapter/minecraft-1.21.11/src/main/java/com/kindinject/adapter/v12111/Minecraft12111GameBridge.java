package com.kindinject.adapter.v12111;

import com.kindinject.adapter.MappingTable;
import com.kindinject.adapter.Reflect;
import com.kindinject.client.game.GameBridge;
import com.kindinject.client.enums.PacketKind;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static com.kindinject.adapter.v12111.Minecraft12111Mappings.*;

/** GameBridge for 1.21.11. All handles are resolved once here; calls must run on the game thread. */
final class Minecraft12111GameBridge implements GameBridge {
    private final Object minecraft;
    private final Field player, connection, options, keySprint;
    private final Method displayMessage, sendChat, literal, setDown, getDebugOverlay, showDebugScreen;

    private Class<?> keepAliveClass;
    private Class<?> chatMessageClass;
    private Class<?> playerMovementClass;
    private Class<?> confirmTransactionClass;
    private final Method isDeadMethod;

    Minecraft12111GameBridge(ClassLoader cl, MappingTable m, Object minecraft) {
        this.minecraft = minecraft;
        this.player = m.resolveField(cl, F_PLAYER);
        this.connection = m.resolveField(cl, F_CONNECTION);
        this.options = m.resolveField(cl, F_OPTIONS);
        this.keySprint = m.resolveField(cl, F_KEY_SPRINT);
        this.displayMessage = m.resolveMethod(cl, M_DISPLAY_CLIENT_MESSAGE);
        this.sendChat = m.resolveMethod(cl, M_SEND_CHAT);
        this.literal = m.resolveMethod(cl, M_LITERAL);
        this.setDown = m.resolveMethod(cl, M_SET_DOWN);
        this.getDebugOverlay = m.resolveMethod(cl, M_GET_DEBUG_OVERLAY);
        this.showDebugScreen = m.resolveMethod(cl, M_SHOW_DEBUG_SCREEN);
        this.isDeadMethod = m.resolveMethod(cl, M_LIVING_ENTITY_IS_DEAD);

        try {
            this.keepAliveClass = Class.forName("net.minecraft.network.protocol.common.ServerboundKeepAlivePacket", false, cl);
            this.chatMessageClass = Class.forName("net.minecraft.network.protocol.game.ServerboundChatPacket", false, cl);
            this.playerMovementClass = Class.forName("net.minecraft.network.protocol.game.ServerboundMovePlayerPacket", false, cl);
            this.confirmTransactionClass = null;
        } catch (ClassNotFoundException forgeFailed) {
            try {
                this.keepAliveClass = Class.forName("abz", false, cl);
                this.chatMessageClass = Class.forName("aik", false, cl);
                this.playerMovementClass = Class.forName("ajb", false, cl);
                this.confirmTransactionClass = null;
            } catch (ClassNotFoundException vanillaFailed) {
            }
        }
    }

    private Object player() { return Reflect.get(player, minecraft); }

    public boolean isInWorld() { return player() != null; }

    /** player.displayClientMessage(Component.literal(text), false): chat line, not the action bar. */
    public void printChat(String text) {
        Object p = player();
        if (p != null) Reflect.call(displayMessage, p, Reflect.call(literal, null, text), Boolean.FALSE);
    }

    /** player.connection.sendChat(text) */
    public void sendChat(String text) {
        Object p = player();
        if (p == null) return;
        Object c = Reflect.get(connection, p);
        if (c != null) Reflect.call(sendChat, c, text);
    }

    public void setSprintKeyDown(boolean down) {
        Object o = Reflect.get(options, minecraft);
        if (o == null) return;
        Object key = Reflect.get(keySprint, o);
        if (key != null) Reflect.call(setDown, key, down);
    }

    /** minecraft.getDebugOverlay().showDebugScreen() */
    public boolean isDebugScreenOpen() {
        Object overlay = Reflect.call(getDebugOverlay, minecraft);
        return overlay != null && Boolean.TRUE.equals(Reflect.call(showDebugScreen, overlay));
    }

    @Override
    public PacketKind classifyPacket(Object packetHandle) {
        if (packetHandle == null) return PacketKind.OTHER;
        if (keepAliveClass != null && keepAliveClass.isInstance(packetHandle)) return PacketKind.KEEP_ALIVE;
        if (chatMessageClass != null && chatMessageClass.isInstance(packetHandle)) return PacketKind.CHAT_MESSAGE;
        if (playerMovementClass != null && playerMovementClass.isInstance(packetHandle)) return PacketKind.PLAYER_MOVEMENT;
        if (confirmTransactionClass != null && confirmTransactionClass.isInstance(packetHandle)) return PacketKind.CONFIRM_TRANSACTION;
        return PacketKind.OTHER;
    }

    @Override
    public boolean isPlayerDead() {
        Object p = player;
        if (p == null){
            return false;
        }
        Object dead = Reflect.call(isDeadMethod, p);
        return Boolean.TRUE.equals(dead);
    }
}