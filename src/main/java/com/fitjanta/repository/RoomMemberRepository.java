package com.fitjanta.repository;

import com.fitjanta.model.RoomMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RoomMemberRepository extends JpaRepository<RoomMember, Long> {

    Optional<RoomMember> findByRoomCodeAndUserId(String roomCode, Long userId);

    List<RoomMember> findByUserId(Long userId);

    List<RoomMember> findByRoomCodeAndStatusOrderByIdAsc(String roomCode, String status);

    long countByRoomCodeAndStatus(String roomCode, String status);
}
