package com.juancordoba.complice_app.repository;

import com.juancordoba.complice_app.entity.Couple;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface CoupleRepository extends JpaRepository<Couple, Long> {

    Optional<Couple> findByInviteCode(String inviteCode);

    // Pareja activa: ya tiene los dos integrantes
    @Query("SELECT c FROM Couple c WHERE c.user2Id IS NOT NULL AND (c.user1Id = :userId OR c.user2Id = :userId)")
    Optional<Couple> findActiveByUserId(@Param("userId") Long userId);

    // Invite pendiente: creado por el usuario, sin usar y sin vencer
    Optional<Couple> findFirstByUser1IdAndUser2IdIsNullAndUsedFalseAndExpiresAtAfter(Long user1Id, LocalDateTime now);
}
