package com.fitjanta.repository;

import com.fitjanta.model.ActivityReport;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActivityReportRepository extends JpaRepository<ActivityReport, Long> {

    boolean existsByActivityIdAndUserId(Long activityId, Long userId);

    long countByActivityId(Long activityId);
}
