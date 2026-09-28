package com.juancordoba.complice_app.repository;

import com.juancordoba.complice_app.entity.DateProposal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DateProposalRepository extends JpaRepository<DateProposal, Long> {

    List<DateProposal> findByCoupleIdOrderByCreatedAtDesc(Long coupleId);

    boolean existsByCoupleIdAndPlaceId(Long coupleId, String placeId);
}
