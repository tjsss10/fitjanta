package com.fitjanta.repository;

import com.fitjanta.model.ChatMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    // Newest first, for the first screen and for scrolling back
    List<ChatMessage> findByRoomCodeAndIdLessThanOrderByIdDesc(String roomCode, Long beforeId, Pageable page);

    // New messages since the last poll
    List<ChatMessage> findByRoomCodeAndIdGreaterThanOrderByIdAsc(String roomCode, Long afterId, Pageable page);

    long countByRoomCodeAndIdGreaterThan(String roomCode, Long afterId);

    long countByUserIdAndCreatedAtAfter(Long userId, java.time.LocalDateTime after);

    ChatMessage findFirstByRoomCodeOrderByIdDesc(String roomCode);
}
