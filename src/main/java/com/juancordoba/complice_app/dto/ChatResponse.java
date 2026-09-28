package com.juancordoba.complice_app.dto;

import java.util.List;

// Respuesta del asistente: texto, filtros usados (o null) y lugares reales de Geoapify.
// aiAvailable=false cuando la IA falló o no hay cuota (el reply es un mensaje de respaldo)
public class ChatResponse {

    private String reply;
    private AssistantSearch search;
    private List<PlaceOption> options;
    private boolean aiAvailable;

    public ChatResponse(String reply, AssistantSearch search, List<PlaceOption> options, boolean aiAvailable) {
        this.reply = reply;
        this.search = search;
        this.options = options;
        this.aiAvailable = aiAvailable;
    }

    public String getReply() { return reply; }
    public AssistantSearch getSearch() { return search; }
    public List<PlaceOption> getOptions() { return options; }
    public boolean isAiAvailable() { return aiAvailable; }
}
