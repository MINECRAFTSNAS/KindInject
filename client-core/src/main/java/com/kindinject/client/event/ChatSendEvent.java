package com.kindinject.client.event;

/** A chat line the player is about to send. Cancel it to keep it from reaching the server. */
public final class ChatSendEvent extends Event {
    private final String message;

    public ChatSendEvent(String message) { this.message = message; }

    public String getMessage() { return message; }
}
