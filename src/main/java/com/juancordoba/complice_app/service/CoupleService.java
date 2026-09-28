package com.juancordoba.complice_app.service;

import com.juancordoba.complice_app.entity.Couple;
import com.juancordoba.complice_app.exception.AlreadyInCoupleException;
import com.juancordoba.complice_app.exception.InviteExpiredException;
import com.juancordoba.complice_app.exception.InviteNotFoundException;
import com.juancordoba.complice_app.exception.NoActiveCoupleException;
import com.juancordoba.complice_app.exception.SelfInviteException;
import com.juancordoba.complice_app.repository.CoupleRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class CoupleService {

    private static final String CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    private final CoupleRepository coupleRepository;

    public CoupleService(CoupleRepository coupleRepository) {
        this.coupleRepository = coupleRepository;
    }

    public Optional<Couple> findActiveCouple(Long userId) {
        return coupleRepository.findActiveByUserId(userId);
    }

    public Couple getActiveCouple(Long userId) {
        return findActiveCouple(userId)
                .orElseThrow(() -> new NoActiveCoupleException("El usuario no tiene una pareja activa"));
    }

    public Optional<Couple> findPendingInvite(Long userId) {
        return coupleRepository.findFirstByUser1IdAndUser2IdIsNullAndUsedFalseAndExpiresAtAfter(userId, LocalDateTime.now());
    }

    public Couple generateInvite(Long userId) {
        if (findActiveCouple(userId).isPresent()) {
            throw new AlreadyInCoupleException("El usuario ya tiene una pareja activa");
        }

        // Si ya hay un invite vigente se devuelve el mismo, para no dejar varios códigos vivos
        Optional<Couple> pendingInvite = findPendingInvite(userId);
        if (pendingInvite.isPresent()) {
            return pendingInvite.get();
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

        if (couple.getUser1Id().equals(userId)) {
            throw new SelfInviteException("No podés usar tu propio código de invitación");
        }

        if (findActiveCouple(userId).isPresent()) {
            throw new AlreadyInCoupleException("El usuario ya tiene una pareja activa");
        }

        if (findActiveCouple(couple.getUser1Id()).isPresent()) {
            throw new AlreadyInCoupleException("El creador de la invitación ya tiene una pareja activa");
        }

        // Invalida el invite propio de quien se une, para que no termine en dos parejas
        findPendingInvite(userId).ifPresent(ownInvite -> {
            ownInvite.setUsed(true);
            coupleRepository.save(ownInvite);
        });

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
