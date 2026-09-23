package com.juancordoba.complice_app.repository;

import com.juancordoba.complice_app.entity.Preference;
import com.juancordoba.complice_app.entity.PreferenceCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PreferenceRepository extends JpaRepository<Preference, Long> {

    List<Preference> findByUserId(Long userId);

    Optional<Preference> findByUserIdAndCategory(Long userId, PreferenceCategory category);
}
