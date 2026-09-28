package com.juancordoba.complice_app.controller;

import com.juancordoba.complice_app.dto.OptionCategory;
import com.juancordoba.complice_app.dto.PlaceOption;
import com.juancordoba.complice_app.dto.SelectProposalRequest;
import com.juancordoba.complice_app.entity.DateProposal;
import com.juancordoba.complice_app.service.DateProposalService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/proposals")
public class DateProposalController {

    private final DateProposalService dateProposalService;

    public DateProposalController(DateProposalService dateProposalService) {
        this.dateProposalService = dateProposalService;
    }

    // Filtros: category (FOOD/OUTDOOR/CULTURE/SURPRISE), tastes (opcional, para afinar la categoría, ej: CAFE,PIZZA),
    // radiusKm (1 a 50), budget (LOW/MEDIUM/HIGH). exclude: placeIds ya mostrados, separados por coma.
    @GetMapping("/options")
    public ResponseEntity<List<PlaceOption>> getOptions(@AuthenticationPrincipal Long userId,
                                                        @RequestParam double lat,
                                                        @RequestParam double lng,
                                                        @RequestParam(defaultValue = "SURPRISE") OptionCategory category,
                                                        @RequestParam(required = false) List<String> tastes,
                                                        @RequestParam(defaultValue = "5") int radiusKm,
                                                        @RequestParam(defaultValue = "MEDIUM") String budget,
                                                        @RequestParam(required = false) List<String> exclude) {
        return ResponseEntity.ok(dateProposalService.getOptions(userId, lat, lng, category, tastes, radiusKm, budget, exclude));
    }

    @PostMapping
    public ResponseEntity<DateProposal> selectProposal(@AuthenticationPrincipal Long userId,
                                                       @RequestBody SelectProposalRequest request) {
        DateProposal proposal = dateProposalService.selectProposal(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(proposal);
    }

    @GetMapping("/history")
    public ResponseEntity<List<DateProposal>> getHistory(@AuthenticationPrincipal Long userId) {
        List<DateProposal> history = dateProposalService.getHistory(userId);
        return ResponseEntity.ok(history);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProposal(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        dateProposalService.deleteProposal(userId, id);
        return ResponseEntity.noContent().build();
    }
}
