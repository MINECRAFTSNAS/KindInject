package com.kindinject.adapter.v189;

import com.kindinject.adapter.HookException;
import com.kindinject.adapter.MappingTable;
import com.kindinject.adapter.Reflect;
import com.kindinject.client.enums.PacketKind;
import com.kindinject.client.game.GameBridge;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static com.kindinject.adapter.v189.Minecraft189Mappings.*;

/** GameBridge for 1.8.9. All handles are resolved once here; calls must run on the game thread. */
final class Minecraft189GameBridge implements GameBridge {
    private final Object minecraft;
    private final Field thePlayer, gameSettings, keySprint, pressed, showDebug;
    private final Method addChat, sendChat;
    private final Constructor<?> chatText;

    private Class<?> keepAliveClass;
    private Class<?> chatMessageClass;
    private Class<?> playerMovementClass;
    private Class<?> confirmTransactionClass;
    private final Field isDeadField;

    Minecraft189GameBridge(ClassLoader cl, MappingTable m, Object minecraft) {
        this.minecraft = minecraft;
        this.thePlayer = m.resolveField(cl, F_THE_PLAYER);
        this.gameSettings = m.resolveField(cl, F_GAME_SETTINGS);
        this.keySprint = m.resolveField(cl, F_KEY_SPRINT);
        this.pressed = m.resolveField(cl, F_KEY_PRESSED);
        this.showDebug = m.resolveField(cl, F_SHOW_DEBUG);
        this.addChat = m.resolveMethod(cl, M_ADD_CHAT);
        this.sendChat = m.resolveMethod(cl, M_SEND_CHAT);
        MappingTable.Entry init = m.get(M_CHAT_TEXT_INIT);
        this.chatText = MappingTable.findConstructor(m.resolveClass(cl, CHAT_TEXT), init.desc);
        this.isDeadField = m.resolveField(cl, F_ENTITY_IS_DEAD);
        if (chatText == null) throw new HookException("Mapping did not resolve: " + init);

        try {
            this.keepAliveClass = Class.forName("net.minecraft.network.play.client.C00PacketKeepAlive", false, cl);
            this.chatMessageClass = Class.forName("net.minecraft.network.play.client.C01PacketChatMessage", false, cl);
            this.playerMovementClass = Class.forName("net.minecraft.network.play.client.C03PacketPlayer", false, cl);
            this.confirmTransactionClass = Class.forName("net.minecraft.network.play.client.C0FPacketConfirmTransaction", false, cl);
        } catch (ClassNotFoundException forgeFailed) {
            try {
                this.keepAliveClass = Class.forName("io", false, cl);
                this.chatMessageClass = Class.forName("ie", false, cl);
                this.playerMovementClass = Class.forName("ip", false, cl);
                this.confirmTransactionClass = Class.forName("li", false, cl);
            } catch (ClassNotFoundException vanillaFailed){

            }
        }
    }

    private Object player() { return Reflect.get(thePlayer, minecraft); }

    public boolean isInWorld() { return player() != null; }

    public void printChat(String text) {
        Object p = player();
        if (p == null) return;
        try {
            Reflect.call(addChat, p, chatText.newInstance(text));
        } catch (ReflectiveOperationException e) {
            throw new HookException("Cannot create chat text", e);
        }
    }

    public void sendChat(String text) {
        Object p = player();
        if (p != null) Reflect.call(sendChat, p, text);
    }

    public void setSprintKeyDown(boolean down) {
        Object settings = Reflect.get(gameSettings, minecraft);
        if (settings == null) return;
        Object key = Reflect.get(keySprint, settings);
        if (key == null) return;
        try {
            pressed.setBoolean(key, down);
        } catch (IllegalAccessException e) {
            throw new HookException("Cannot set sprint key", e);
        }
    }

    /** gameSettings.showDebugInfo */
    public boolean isDebugScreenOpen() {
        Object settings = Reflect.get(gameSettings, minecraft);
        if (settings == null) return false;
        try {
            return showDebug.getBoolean(settings);
        } catch (IllegalAccessException e) {
            return false;
        }
    }

    @Override
    public PacketKind classifyPacket(Object packetHandle){
        if (packetHandle == null) {
            return PacketKind.OTHER;
        }
        if (keepAliveClass != null && keepAliveClass.isInstance(packetHandle)){
            return PacketKind.KEEP_ALIVE;
        }
        if (chatMessageClass != null && chatMessageClass.isInstance(packetHandle)){
            return PacketKind.CHAT_MESSAGE;
        }
        if (playerMovementClass != null && playerMovementClass.isInstance(packetHandle)){
            return PacketKind.PLAYER_MOVEMENT;
        }
        if (confirmTransactionClass != null && confirmTransactionClass.isInstance(packetHandle)){
            return PacketKind.CONFIRM_TRANSACTION;
        }
        return PacketKind.OTHER;
    }

    @Override
    public boolean isPlayerDead() {
        Object p = player();
        if (p == null) {
            return false;
        }
        Object dead = Reflect.get(isDeadField, p);
        return Boolean.TRUE.equals(dead);
    }
}
