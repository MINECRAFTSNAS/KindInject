package com.kindinject.adapter.v12111;

import com.kindinject.adapter.MappingTable;
import com.kindinject.adapter.Reflect;
import com.kindinject.client.game.GameBridge;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static com.kindinject.adapter.v12111.Minecraft12111Mappings.*;

/** GameBridge for 1.21.11. All handles are resolved once here; calls must run on the game thread. */
final class Minecraft12111GameBridge implements GameBridge {
    private final Object minecraft;
    private final Field player, connection, options, keySprint;
    private final Method displayMessage, sendChat, literal, setDown;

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
}
