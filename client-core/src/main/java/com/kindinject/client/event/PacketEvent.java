package com.kindinject.client.event;

public class PacketEvent extends Event{
    public enum Type{
        SEND,
        RECEIVE
    }

    private final Type type;
    private final Object packetHandle;

    public PacketEvent(Type type, Object packetHandle){
        this.type = type;
        this.packetHandle = packetHandle;
    }

    public Type getType() {
        return type;
    }

    public Object getPacketHandle() {
        return packetHandle;
    }
}