package com.fitjanta.repository;

import com.fitjanta.model.Crew;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CrewRepository extends JpaRepository<Crew, Long> {

    Optional<Crew> findByInviteCode(String inviteCode);

    boolean existsByNameIgnoreCase(String name);
}
