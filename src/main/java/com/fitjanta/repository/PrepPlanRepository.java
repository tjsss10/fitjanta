package com.fitjanta.repository;

import com.fitjanta.model.PrepPlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PrepPlanRepository extends JpaRepository<PrepPlan, Long> {

    Optional<PrepPlan> findByUserId(Long userId);
}
