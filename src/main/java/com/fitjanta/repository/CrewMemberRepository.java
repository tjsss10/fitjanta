package com.fitjanta.repository;

import com.fitjanta.model.CrewMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CrewMemberRepository extends JpaRepository<CrewMember, Long> {

    Optional<CrewMember> findByUserId(Long userId);

    List<CrewMember> findByCrewIdOrderByJoinedAtAsc(Long crewId);

    long countByCrewId(Long crewId);
}
