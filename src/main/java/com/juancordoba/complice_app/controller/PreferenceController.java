package com.juancordoba.complice_app.controller;

import com.juancordoba.complice_app.dto.PreferenceRequest;
import com.juancordoba.complice_app.dto.PreferenceResponse;
import com.juancordoba.complice_app.service.PreferenceService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/preferences")
public class PreferenceController {

    private final PreferenceService preferenceService;

    public PreferenceController(PreferenceService preferenceService) {
        this.preferenceService = preferenceService;
    }

    @PostMapping
    public ResponseEntity<PreferenceResponse> savePreference(@AuthenticationPrincipal Long userId, @RequestBody PreferenceRequest request) {
        PreferenceResponse preference = preferenceService.savePreference(userId, request.getCategory(), request.getTastes());
        return ResponseEntity.ok(preference);
    }

    @GetMapping
    public ResponseEntity<List<PreferenceResponse>> getPreferences(@AuthenticationPrincipal Long userId) {
        List<PreferenceResponse> preferences = preferenceService.getPreferences(userId);
        return ResponseEntity.ok(preferences);
    }
}
