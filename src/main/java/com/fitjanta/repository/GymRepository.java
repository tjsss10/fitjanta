package com.fitjanta.repository;

import com.fitjanta.model.Gym;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GymRepository extends JpaRepository<Gym, Long> {

    Optional<Gym> findByCode(String code);

    List<Gym> findByCreatedByAndApproved(Long createdBy, Boolean approved);
}
