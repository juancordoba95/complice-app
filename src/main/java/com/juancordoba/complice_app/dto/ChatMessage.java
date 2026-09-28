package com.juancordoba.complice_app.dto;

// Mensaje del chat del asistente; role es "user" o "assistant"
public class ChatMessage {

    public static final String ROLE_USER = "user";
    public static final String ROLE_ASSISTANT = "assistant";

    private String role;
    private String text;

    public ChatMessage() {
    }

    public ChatMessage(String role, String text) {
        this.role = role;
        this.text = text;
    }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
}
