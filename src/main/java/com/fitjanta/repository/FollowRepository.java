package com.fitjanta.repository;

import com.fitjanta.model.Follow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface FollowRepository extends JpaRepository<Follow, Long> {

    Optional<Follow> findByFollowerIdAndFollowingId(Long followerId, Long followingId);

    boolean existsByFollowerIdAndFollowingId(Long followerId, Long followingId);

    long countByFollowingId(Long userId);

    long countByFollowerId(Long userId);

    List<Follow> findByFollowingIdOrderByIdDesc(Long userId);

    List<Follow> findByFollowerIdOrderByIdDesc(Long userId);

    @Query("select f.followingId from Follow f where f.followerId = ?1")
    List<Long> followingIds(Long followerId);
}
