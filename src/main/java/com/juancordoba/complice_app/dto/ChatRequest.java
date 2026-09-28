package com.juancordoba.complice_app.dto;

import java.util.List;

// Últimos mensajes del chat (el historial lo guarda el front) y la ubicación del usuario
public class ChatRequest {

    private List<ChatMessage> messages;
    // Opcionales: sin ubicación el asistente responde pero no busca lugares
    private Double lat;
    private Double lng;

    public List<ChatMessage> getMessages() { return messages; }
    public void setMessages(List<ChatMessage> messages) { this.messages = messages; }

    public Double getLat() { return lat; }
    public void setLat(Double lat) { this.lat = lat; }

    public Double getLng() { return lng; }
    public void setLng(Double lng) { this.lng = lng; }
}
