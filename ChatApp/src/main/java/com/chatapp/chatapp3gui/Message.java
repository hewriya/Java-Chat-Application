package com.chatapp.chatapp3gui;

import java.time.LocalDateTime;

public class Message {
    private final String text;
    private final boolean fromMe;
    private final LocalDateTime timestamp;

    public Message(String text, boolean fromMe) {
        this.text = text;
        this.fromMe = fromMe;
        this.timestamp = LocalDateTime.now();
    }

    // Getters
    public String getText() { return text; }
    public boolean isFromMe() { return fromMe; }
    public LocalDateTime getTimestamp() { return timestamp; }
}
