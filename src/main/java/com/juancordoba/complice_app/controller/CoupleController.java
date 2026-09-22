package com.juancordoba.complice_app.controller;

import com.juancordoba.complice_app.dto.JoinCoupleRequest;
import com.juancordoba.complice_app.entity.Couple;
import com.juancordoba.complice_app.service.CoupleService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/couples")
public class CoupleController {

    private final CoupleService coupleService;

    public CoupleController(CoupleService coupleService) {
        this.coupleService = coupleService;
    }

    @PostMapping("/invite/{userId}")
    public ResponseEntity<Couple> generateInvite(@PathVariable Long userId) {
        Couple couple = coupleService.generateInvite(userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(couple);
    }

    @PostMapping("/join")
    public ResponseEntity<Couple> joinCouple(@RequestBody JoinCoupleRequest request) {
        Couple couple = coupleService.joinCouple(request.getInviteCode(), request.getUserId());
        return ResponseEntity.ok(couple);
    }
}