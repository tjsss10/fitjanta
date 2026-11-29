package com.fitjanta.controller;

import com.fitjanta.model.Challenge;
import com.fitjanta.model.ChallengeCompletion;
import com.fitjanta.model.User;
import com.fitjanta.repository.ChallengeCompletionRepository;
import com.fitjanta.repository.ChallengeRepository;
import com.fitjanta.repository.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/challenges")
public class ChallengeController {

    private final ChallengeRepository challengeRepository;
    private final UserRepository userRepository;
    private final ChallengeCompletionRepository completionRepository;
    private final com.fitjanta.repository.ActivityRepository activityRepository;
    private final com.fitjanta.repository.FoodLogRepository foodLogRepository;
    private final com.fitjanta.service.XpService xpService;

    public ChallengeController(ChallengeRepository challengeRepository, UserRepository userRepository,
                               ChallengeCompletionRepository completionRepository,
                               com.fitjanta.repository.ActivityRepository activityRepository,
                               com.fitjanta.repository.FoodLogRepository foodLogRepository,
                               com.fitjanta.service.XpService xpService) {
        this.challengeRepository = challengeRepository;
        this.userRepository = userRepository;
        this.completionRepository = completionRepository;
        this.activityRepository = activityRepository;
        this.foodLogRepository = foodLogRepository;
        this.xpService = xpService;
    }

    /**
     * A challenge only counts when a verified workout (GPS or photo proof) meets it.
     * Returns null when proven, otherwise what is still missing.
     */
    private String missingProof(Challenge c, Long userId) {
        String type = c.getActivityType() == null ? "" : c.getActivityType().trim().toLowerCase();
        if (type.equals("nutrition")) {
            return foodLogRepository.existsByUserIdAndHealthScoreGreaterThanEqual(userId, c.getTarget()) ? null
                    : "Log a meal with Food AI that scores " + c.getTarget() + "/10 or more first.";
        }
        List<com.fitjanta.model.Activity> proven = activityRepository.findByUserId(userId).stream()
                .filter(com.fitjanta.model.Activity::isVerified)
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

    // Get all challenges
    @GetMapping
    public List<Challenge> getAllChallenges() {
        return challengeRepository.findAll();
    }

    // IDs of challenges this user already completed
    @GetMapping("/completed/{userId}")
    public List<Long> completed(@PathVariable Long userId) {
        return completionRepository.findByUserId(userId).stream().map(ChallengeCompletion::getChallengeId).toList();
    }

    // Save a challenge
    @PostMapping
    public Challenge saveChallenge(@RequestBody Challenge challenge) {
        return challengeRepository.save(challenge);
    }

    // Complete a challenge (only once per user)
    @PostMapping("/{challengeId}/complete/{userId}")
    public ResponseEntity<?> completeChallenge(@PathVariable Long challengeId, @PathVariable Long userId) {

        Challenge challenge = challengeRepository.findById(challengeId).orElse(null);
        if (challenge == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Challenge not found."));
        }
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Please log in again."));
        }
        if (completionRepository.existsByUserIdAndChallengeId(userId, challengeId)) {
            return ResponseEntity.badRequest().body(Map.of("message", "You already completed this challenge."));
        }

        String missing = missingProof(challenge, userId);
        if (missing != null) {
            return ResponseEntity.badRequest().body(Map.of("message", missing));
        }

        int oldLevel = Math.max(1, user.getLevel());
        ChallengeCompletion completion = new ChallengeCompletion();
        completion.setUserId(userId);
        completion.setChallengeId(challengeId);
        completion.setXpEarned(challenge.getXp());
        completionRepository.save(completion);
        user = xpService.recalculate(user);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("user", user);
        result.put("xpEarned", challenge.getXp());
        result.put("levelUp", user.getLevel() > oldLevel);
        return ResponseEntity.ok(result);
    }
}
