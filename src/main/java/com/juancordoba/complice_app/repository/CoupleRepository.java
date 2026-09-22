package com.juancordoba.complice_app.repository;

import com.juancordoba.complice_app.entity.Couple;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CoupleRepository extends JpaRepository<Couple, Long> {

    Optional<Couple> findByInviteCode(String inviteCode);

    Optional<Couple> findByUser1IdOrUser2Id(Long user1Id, Long user2Id);
}