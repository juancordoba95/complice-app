package com.juancordoba.complice_app.controller;

import com.juancordoba.complice_app.dto.ChatRequest;
import com.juancordoba.complice_app.dto.ChatResponse;
import com.juancordoba.complice_app.service.AssistantService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/assistant")
public class AssistantController {

    private final AssistantService assistantService;

    public AssistantController(AssistantService assistantService) {
        this.assistantService = assistantService;
    }

    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(@AuthenticationPrincipal Long userId, @RequestBody ChatRequest request) {
        return ResponseEntity.ok(assistantService.chat(userId, request));
    }
}
