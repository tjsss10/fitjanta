package com.fitjanta.repository;

import com.fitjanta.model.SavedPost;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SavedPostRepository extends JpaRepository<SavedPost, Long> {

    Optional<SavedPost> findByPostIdAndUserId(Long postId, Long userId);

    List<SavedPost> findByUserIdOrderByIdDesc(Long userId);

    @Query("select s.postId from SavedPost s where s.userId = ?1 and s.postId in ?2")
    List<Long> savedPostIds(Long userId, Collection<Long> postIds);

    @Transactional
    void deleteByPostId(Long postId);
}
