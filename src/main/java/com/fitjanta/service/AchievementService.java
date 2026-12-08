package com.fitjanta.service;

import com.fitjanta.model.Activity;
import com.fitjanta.model.ChallengeCompletion;
import com.fitjanta.model.FoodLog;
import com.fitjanta.model.User;
import com.fitjanta.repository.ActivityRepository;
import com.fitjanta.repository.ChallengeCompletionRepository;
import com.fitjanta.repository.FoodLogRepository;
import com.fitjanta.repository.TerritoryRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Achievements are never stored or claimed: they are worked out on the server,
 * every time, from data that already passed verification:
 *   - workouts with GPS or live-timer + photo proof (status VERIFIED)
 *   - challenge completions that were checked against those workouts
 *   - territories (max 5 per member) and meals scored by Food AI
 * So a badge can't be faked, and it disappears if the proof behind it is removed
 * (for example a workout reported as fake 3 times).
 */
@Service
public class AchievementService {

    public record Achievement(String key, String title, String description, String icon, String tier,
                              boolean earned, int progress, int goal, String proof) {
    }

    public record Summary(int earned, int total, List<Achievement> achievements) {
    }

    private final ActivityRepository activities;
    private final ChallengeCompletionRepository completions;
    private final TerritoryRepository territories;
    private final FoodLogRepository foodLogs;

    public AchievementService(ActivityRepository activities, ChallengeCompletionRepository completions,
                              TerritoryRepository territories, FoodLogRepository foodLogs) {
        this.activities = activities;
        this.completions = completions;
        this.territories = territories;
        this.foodLogs = foodLogs;
    }

    public Summary forUser(User u) {
        List<Activity> verified = activities.findByUserId(u.getId()).stream().filter(Activity::isVerified).toList();
        List<Activity> gps = verified.stream().filter(a -> "GPS".equals(a.getProof())).toList();
        double gpsKm = gps.stream().mapToDouble(Activity::getDistance).sum();
        double longestKm = gps.stream().mapToDouble(Activity::getDistance).max().orElse(0);
        int bestStreak = bestStreak(verified);
        long earlyBirds = verified.stream()
                .filter(a -> a.getStartedAt() != null && a.getStartedAt().getHour() < 7).count();
        int challengesDone = (int) completions.findByUserId(u.getId()).stream()
                .filter(c -> !c.isRevoked()).count();
        int ownedTerritories = territories.findByUserId(u.getId()).size();
        List<FoodLog> meals = foodLogs.findTop60ByUserIdOrderByIdDesc(u.getId());
        int cleanDays = (int) meals.stream().filter(m -> m.getHealthScore() >= 8)
                .map(FoodLog::getLogDate).distinct().count();
        int level = Math.max(1, u.getLevel());
        int n = verified.size();

        List<Achievement> list = new ArrayList<>();
        String wProof = n + " verified workout" + (n == 1 ? "" : "s") + " (GPS or live timer + photo)";
        list.add(a("first_rep", "First Rep", "Finish your first verified workout", "bi-patch-check-fill", "bronze", n, 1, wProof));
        list.add(a("ten_strong", "Ten Strong", "10 verified workouts", "bi-lightning-charge-fill", "silver", n, 10, wProof));
        list.add(a("iron_regular", "Iron Regular", "50 verified workouts", "bi-gem", "gold", n, 50, wProof));
        list.add(a("week_warrior", "Week Warrior", "Verified workouts 7 days in a row", "bi-fire", "silver", bestStreak, 7,
                "Best run: " + bestStreak + " day" + (bestStreak == 1 ? "" : "s") + " in a row, from verified workouts only"));
        list.add(a("unbreakable", "Unbreakable", "Verified workouts 30 days in a row", "bi-shield-fill-check", "gold", bestStreak, 30,
                "Best run: " + bestStreak + " days in a row"));
        list.add(a("road_10", "10 km Club", "10 km tracked with GPS", "bi-geo-alt-fill", "bronze", (int) gpsKm, 10,
                String.format("%.1f km on GPS-checked routes (speed and accuracy checked)", gpsKm)));
        list.add(a("road_100", "Century", "100 km tracked with GPS", "bi-signpost-2-fill", "gold", (int) gpsKm, 100,
                String.format("%.1f km on GPS-checked routes", gpsKm)));
        list.add(a("five_k", "5K Finisher", "One GPS route of 5 km or more", "bi-flag-fill", "silver", (int) Math.floor(longestKm), 5,
                String.format("Longest verified route: %.1f km", longestKm)));
        list.add(a("early_bird", "Early Bird", "5 verified workouts started before 7 am", "bi-sunrise-fill", "bronze", (int) earlyBirds, 5,
                earlyBirds + " workout" + (earlyBirds == 1 ? "" : "s") + " started before 7 am (server clock)"));
        list.add(a("challenger", "Challenger", "Complete 3 challenges", "bi-trophy-fill", "silver", challengesDone, 3,
                challengesDone + " challenge" + (challengesDone == 1 ? "" : "s") + " proven by verified workouts"));
        list.add(a("landlord", "Landlord", "Claim a territory on the map", "bi-pin-map-fill", "bronze", ownedTerritories, 1,
                ownedTerritories + " territor" + (ownedTerritories == 1 ? "y" : "ies") + " owned"));
        list.add(a("clean_eater", "Clean Eater", "7 days with a meal scoring 8/10 or more", "bi-egg-fried", "silver", cleanDays, 7,
                cleanDays + " day" + (cleanDays == 1 ? "" : "s") + " with a high-scoring meal (scored by Food AI)"));
        list.add(a("level_5", "Level 5", "Reach level 5", "bi-star-fill", "silver", level, 5,
                "XP comes only from verified workouts, proven challenges and territories"));
        list.add(a("level_10", "Level 10", "Reach level 10", "bi-stars", "gold", level, 10,
                "XP comes only from verified workouts, proven challenges and territories"));

        int earned = (int) list.stream().filter(Achievement::earned).count();
        list.sort(Comparator.comparing((Achievement x) -> !x.earned())
                .thenComparing(x -> -(double) Math.min(x.progress(), x.goal()) / x.goal()));
        return new Summary(earned, list.size(), list);
    }

    private static Achievement a(String key, String title, String desc, String icon, String tier,
                                 int progress, int goal, String proof) {
        return new Achievement(key, title, desc, icon, tier, progress >= goal, Math.min(progress, goal), goal, proof);
    }

    /** Longest run of consecutive days that each have a verified workout. */
    static int bestStreak(List<Activity> verified) {
        SortedSet<LocalDate> days = verified.stream()
                .map(Activity::getDate).filter(Objects::nonNull)
                .map(d -> { try { return LocalDate.parse(d); } catch (Exception e) { return null; } })
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(TreeSet::new));
        int best = 0, run = 0;
        LocalDate prev = null;
        for (LocalDate d : days) {
            run = prev != null && prev.plusDays(1).equals(d) ? run + 1 : 1;
            best = Math.max(best, run);
            prev = d;
        }
        return best;
    }
}
