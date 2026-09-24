package com.juancordoba.complice_app.controller;

import com.juancordoba.complice_app.entity.DateProposal;
import com.juancordoba.complice_app.service.DateProposalService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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

    @PostMapping("/{coupleId}")
    public ResponseEntity<DateProposal> generateProposal(@PathVariable Long coupleId,
                                                         @RequestParam double lat,
                                                         @RequestParam double lng) {
        DateProposal proposal = dateProposalService.generateProposal(coupleId, lat, lng);
        return ResponseEntity.status(HttpStatus.CREATED).body(proposal);
    }

    @GetMapping("/{coupleId}/history")
    public ResponseEntity<List<DateProposal>> getHistory(@PathVariable Long coupleId) {
        List<DateProposal> history = dateProposalService.getHistory(coupleId);
        return ResponseEntity.ok(history);
    }
}