package com.fitjanta.repository;

import com.fitjanta.model.Post;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PostRepository extends JpaRepository<Post, Long> {

    List<Post> findAllByOrderByIdDesc();

    List<Post> findByUserIdOrderByIdDesc(Long userId);

    long countByUserId(Long userId);

    List<Post> findByIdLessThanOrderByIdDesc(Long id, org.springframework.data.domain.Pageable page);
}
