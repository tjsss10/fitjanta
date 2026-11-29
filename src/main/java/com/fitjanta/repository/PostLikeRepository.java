package com.fitjanta.repository;

import com.fitjanta.model.PostLike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PostLikeRepository extends JpaRepository<PostLike, Long> {

    Optional<PostLike> findByPostIdAndUserId(Long postId, Long userId);

    long countByPostId(Long postId);

    @Query("select l.postId, count(l) from PostLike l where l.postId in ?1 group by l.postId")
    List<Object[]> countByPostIds(Collection<Long> postIds);

    @Query("select l.postId from PostLike l where l.userId = ?1 and l.postId in ?2")
    List<Long> likedPostIds(Long userId, Collection<Long> postIds);

    List<PostLike> findTop20ByPostIdOrderByIdDesc(Long postId);

    @Transactional
    void deleteByPostId(Long postId);
}
