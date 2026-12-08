package com.fitjanta.repository;

import com.fitjanta.model.MediaChunk;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

public interface MediaChunkRepository extends JpaRepository<MediaChunk, Long> {

    Optional<MediaChunk> findByFileNameAndPart(String fileName, int part);

    @Transactional
    void deleteByFileName(String fileName);
}
