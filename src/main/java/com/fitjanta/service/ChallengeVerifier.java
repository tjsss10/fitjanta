package com.fitjanta.service;

import com.fitjanta.model.Activity;
import com.fitjanta.model.Challenge;
import com.fitjanta.repository.ActivityRepository;
import com.fitjanta.repository.FoodLogRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/** Checks that a challenge is backed by a verified workout (or a qualifying Food AI meal). */
@Service
public class ChallengeVerifier {

    /** No single challenge may give more than this (stops invented "free XP" challenges). */
    public static final int MAX_CHALLENGE_XP = 300;

    private final ActivityRepository activityRepository;
    private final FoodLogRepository foodLogRepository;

    public ChallengeVerifier(ActivityRepository activityRepository, FoodLogRepository foodLogRepository) {
        this.activityRepository = activityRepository;
        this.foodLogRepository = foodLogRepository;
    }

    /**
     * A challenge only counts when a verified workout (GPS or photo proof) meets it.
     * Returns null when proven, otherwise what is still missing.
     */
    public String missingProof(Challenge c, Long userId) {
        if (c.getTarget() <= 0 || c.getXp() > MAX_CHALLENGE_XP) {
            return "This challenge isn't valid.";
        }
        String type = c.getActivityType() == null ? "" : c.getActivityType().trim().toLowerCase();
        if (type.equals("nutrition")) {
            return foodLogRepository.existsByUserIdAndHealthScoreGreaterThanEqual(userId, c.getTarget()) ? null
                    : "Log a meal with Food AI that scores " + c.getTarget() + "/10 or more first.";
        }
        List<Activity> proven = activityRepository.findByUserId(userId).stream()
                .filter(Activity::isVerified)
                .filter(a -> a.getType() != null && a.getType().equalsIgnoreCase(type)
                        || type.equals("workout") && "Workout".equalsIgnoreCase(a.getType()))
                .toList();
        boolean distanceGoal = type.equals("walking") || type.equals("running") || type.equals("cycling");
        if (distanceGoal && c.getTarget() >= 1000) {           // steps: ~0.75 m per step, in one day
            double needKm = c.getTarget() * 0.00075;
            Map<String, Double> perDay = new java.util.HashMap<>();
            proven.forEach(a -> perDay.merge(a.getDate(), a.getDistance(), Double::sum));
            return perDay.values().stream().anyMatch(km -> km >= needKm) ? null
                    : String.format("Walk %.1f km in one day with GPS tracking to prove %,d steps.", needKm, c.getTarget());
        }
        if (distanceGoal) {
            return proven.stream().anyMatch(a -> a.getDistance() >= c.getTarget()) ? null
                    : "Finish one GPS-verified " + type + " of " + c.getTarget() + " km first.";
        }
        return proven.stream().anyMatch(a -> a.getDuration() >= c.getTarget()) ? null
                : "Finish one verified " + type + " session of " + c.getTarget() + " minutes (live timer + photo) first.";
    }

}
