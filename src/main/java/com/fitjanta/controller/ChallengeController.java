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
    private final com.fitjanta.service.ChallengeVerifier challengeVerifier;
    private final com.fitjanta.service.XpService xpService;

    public ChallengeController(ChallengeRepository challengeRepository, UserRepository userRepository,
                               ChallengeCompletionRepository completionRepository,
                               com.fitjanta.service.ChallengeVerifier challengeVerifier,
                               com.fitjanta.service.XpService xpService) {
        this.challengeRepository = challengeRepository;
        this.userRepository = userRepository;
        this.completionRepository = completionRepository;
        this.challengeVerifier = challengeVerifier;
        this.xpService = xpService;
    }

    // Get all challenges
    @GetMapping
    public List<Challenge> getAllChallenges() {
        return challengeRepository.findAll();
    }

    // IDs of challenges this user already completed
    @GetMapping("/completed/{userId}")
    public List<Long> completed(@PathVariable Long userId) {
        return completionRepository.findByUserId(userId).stream()
                .filter(cc -> !cc.isRevoked()).map(ChallengeCompletion::getChallengeId).toList();
    }

    // Challenges are created by FitJanta only (seeded on start-up). Letting the app create
    // them would let anyone invent a 0-minute challenge worth huge XP and "complete" it.
    @PostMapping
    public ResponseEntity<?> saveChallenge(@RequestBody Challenge challenge) {
        return ResponseEntity.status(403).body(Map.of("message", "Challenges are set by FitJanta."));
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
        java.util.Optional<ChallengeCompletion> previous = completionRepository.findFirstByUserIdAndChallengeId(userId, challengeId);
        if (previous.isPresent() && !previous.get().isRevoked()) {
            return ResponseEntity.badRequest().body(Map.of("message", "You already completed this challenge."));
        }

        String missing = challengeVerifier.missingProof(challenge, userId);
        if (missing != null) {
            return ResponseEntity.badRequest().body(Map.of("message", missing));
        }

        int oldLevel = Math.max(1, user.getLevel());
        ChallengeCompletion completion = previous.orElseGet(ChallengeCompletion::new);
        completion.setRevoked(false);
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
