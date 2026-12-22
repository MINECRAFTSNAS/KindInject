package com.kindinject.adapter.v189;

import com.kindinject.adapter.HookException;
import com.kindinject.adapter.MappingTable;
import com.kindinject.adapter.Reflect;
import com.kindinject.client.game.GameBridge;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static com.kindinject.adapter.v189.Minecraft189Mappings.*;

/** GameBridge for 1.8.9. All handles are resolved once here; calls must run on the game thread. */
final class Minecraft189GameBridge implements GameBridge {
    private final Object minecraft;
    private final Field thePlayer, gameSettings, keySprint, pressed;
    private final Method addChat, sendChat;
    private final Constructor<?> chatText;

    Minecraft189GameBridge(ClassLoader cl, MappingTable m, Object minecraft) {
        this.minecraft = minecraft;
        this.thePlayer = m.resolveField(cl, F_THE_PLAYER);
        this.gameSettings = m.resolveField(cl, F_GAME_SETTINGS);
        this.keySprint = m.resolveField(cl, F_KEY_SPRINT);
        this.pressed = m.resolveField(cl, F_KEY_PRESSED);
        this.addChat = m.resolveMethod(cl, M_ADD_CHAT);
        this.sendChat = m.resolveMethod(cl, M_SEND_CHAT);
        MappingTable.Entry init = m.get(M_CHAT_TEXT_INIT);
        this.chatText = MappingTable.findConstructor(m.resolveClass(cl, CHAT_TEXT), init.desc);
        if (chatText == null) throw new HookException("Mapping did not resolve: " + init);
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
}
