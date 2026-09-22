package com.juancordoba.complice_app.service;

import com.juancordoba.complice_app.entity.Couple;
import com.juancordoba.complice_app.exception.AlreadyInCoupleException;
import com.juancordoba.complice_app.exception.InviteExpiredException;
import com.juancordoba.complice_app.exception.InviteNotFoundException;
import com.juancordoba.complice_app.repository.CoupleRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class CoupleService {

    private static final String CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    private final CoupleRepository coupleRepository;

    public CoupleService(CoupleRepository coupleRepository) {
        this.coupleRepository = coupleRepository;
    }

    public Couple generateInvite(Long userId) {
        if (coupleRepository.findByUser1IdOrUser2Id(userId, userId).isPresent()) {
            throw new AlreadyInCoupleException("El usuario ya tiene una pareja activa");
        }

        Couple couple = new Couple();
        couple.setUser1Id(userId);
        couple.setUser2Id(null);
        couple.setInviteCode(generateInviteCode());
        couple.setUsed(false);
        couple.setExpiresAt(LocalDateTime.now().plusHours(48));

        return coupleRepository.save(couple);
    }

    public Couple joinCouple(String inviteCode, Long userId) {
        Couple couple = coupleRepository.findByInviteCode(inviteCode)
                .orElseThrow(() -> new InviteNotFoundException("El código de invitación no existe"));

        if (couple.isUsed() || couple.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new InviteExpiredException("El código de invitación expiró o ya fue usado");
        }

        couple.setUser2Id(userId);
        couple.setUsed(true);

        return coupleRepository.save(couple);
    }

    private String generateInviteCode() {
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            code.append(CHARACTERS.charAt(ThreadLocalRandom.current().nextInt(CHARACTERS.length())));
        }
        return code.toString();
    }
}