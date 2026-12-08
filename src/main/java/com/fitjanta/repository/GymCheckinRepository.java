package com.fitjanta.repository;

import com.fitjanta.model.GymCheckin;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GymCheckinRepository extends JpaRepository<GymCheckin, Long> {

    List<GymCheckin> findByUserId(Long userId);

    Optional<GymCheckin> findByUserIdAndDay(Long userId, String day);

    List<GymCheckin> findByGymIdAndDayGreaterThanEqual(Long gymId, String day);

    List<GymCheckin> findByDayGreaterThanEqual(String day);

    List<GymCheckin> findByUserIdAndDayGreaterThanEqual(Long userId, String day);
}
