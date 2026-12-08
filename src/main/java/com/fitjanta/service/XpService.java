package com.fitjanta.service;

import com.fitjanta.model.Activity;
import com.fitjanta.model.ChallengeCompletion;
import com.fitjanta.model.User;
import com.fitjanta.repository.ActivityRepository;
import com.fitjanta.repository.ChallengeCompletionRepository;
import com.fitjanta.repository.TerritoryRepository;
import com.fitjanta.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;

/**
 * XP is never "added" blindly: it is always recalculated from things that
 * can be checked, so it can't be faked or farmed.
 *
 *   XP = verified workouts + completed (verified) challenges + 25 per territory owned
 *        + 10 per GPS-verified visit to an approved gym (one per day)
 *
 * On start-up, workouts logged before proof existed are marked UNVERIFIED
 * (they stay in history and still count calories) and everyone's XP is rebuilt.
 */
@Service
@Order(5)
public class XpService implements CommandLineRunner {

    public static final int TERRITORY_XP = 25;
    public static final int DAILY_WORKOUT_XP_CAP = 300;
    public static final int GYM_VISIT_XP = 10;

    private static final Logger log = LoggerFactory.getLogger(XpService.class);

    private final UserRepository users;
    private final ActivityRepository activities;
    private final ChallengeCompletionRepository completions;
    private final TerritoryRepository territories;
    private final com.fitjanta.repository.ChallengeRepository challenges;
    private final ChallengeVerifier challengeVerifier;
    private final com.fitjanta.repository.GymCheckinRepository gymVisits;
    private final com.fitjanta.repository.GymRepository gyms;

    public XpService(UserRepository users, ActivityRepository activities,
                     ChallengeCompletionRepository completions, TerritoryRepository territories,
                     com.fitjanta.repository.ChallengeRepository challenges, ChallengeVerifier challengeVerifier,
                     com.fitjanta.repository.GymCheckinRepository gymVisits, com.fitjanta.repository.GymRepository gyms) {
        this.gymVisits = gymVisits;
        this.gyms = gyms;
        this.challenges = challenges;
        this.challengeVerifier = challengeVerifier;
        this.users = users;
        this.activities = activities;
        this.completions = completions;
        this.territories = territories;
    }

    /** Rebuilds XP and level for one user and saves it. */
    public User recalculate(User u) {
        int xp = activities.findByUserId(u.getId()).stream()
                .filter(Activity::isVerified).mapToInt(Activity::getXp).sum();
        xp += completions.findByUserId(u.getId()).stream().filter(c -> !c.isRevoked())
                .mapToInt(ChallengeCompletion::getXpEarned).sum();
        xp += territories.findByUserId(u.getId()).size() * TERRITORY_XP;
        var approvedGyms = new java.util.HashSet<Long>();
        gyms.findAll().forEach(g -> { if (g.isApproved()) approvedGyms.add(g.getId()); });
        xp += (int) gymVisits.findByUserId(u.getId()).stream()
                .filter(v -> approvedGyms.contains(v.getGymId())).count() * GYM_VISIT_XP;
        u.setXp(xp);
        u.setLevel(xp / 100 + 1);
        return users.save(u);
    }

    /** Verified workout XP already earned today (for the daily cap). */
    public int workoutXpOn(Long userId, String date) {
        return activities.findByUserIdAndDate(userId, date).stream()
                .filter(Activity::isVerified).mapToInt(Activity::getXp).sum();
    }

    @Override
    public void run(String... args) {
        int legacy = 0;
        for (Activity a : activities.findAll()) {
            if (a.isLegacy()) {           // logged by hand before proof existed
                a.setStatus(Activity.UNVERIFIED);
                a.setProof("NONE");
                a.setXp(0);
                activities.save(a);
                legacy++;
            }
        }
        // Challenges claimed without proof (before proof existed) lose their XP
        int revoked = 0;
        for (ChallengeCompletion cc : completions.findAll()) {
            if (cc.isRevoked()) continue;
            var ch = challenges.findById(cc.getChallengeId()).orElse(null);
            if (ch == null || challengeVerifier.missingProof(ch, cc.getUserId()) != null) {
                cc.setRevoked(true);
                completions.save(cc);
                revoked++;
            }
        }
        if (revoked > 0) log.info("Revoked {} challenge claims that had no verified workout behind them", revoked);
        for (User u : users.findAll()) {
            recalculate(u);
        }
        if (legacy > 0) log.info("Marked {} old hand-logged workouts as unverified; XP rebuilt for all users", legacy);
    }
}
