package com.fitjanta.controller;

import com.fitjanta.model.*;
import com.fitjanta.repository.*;
import com.fitjanta.service.FitnessTargetsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.*;

/**
 * The weekly coach check-in: the last 7 days from the athlete's own logs
 * (meals, verified workouts, gym visits, prep weigh-ins), a score, what went
 * well, and ONE thing to focus on next week.
 */
@RestController
@RequestMapping("/api/review")
public class WeeklyReviewController {

    private final UserRepository users;
    private final FoodLogRepository foods;
    private final ActivityRepository activities;
    private final GymCheckinRepository gymVisits;
    private final PrepCheckinRepository prep;
    private final FitnessTargetsService targets;

    public WeeklyReviewController(UserRepository users, FoodLogRepository foods, ActivityRepository activities,
                                  GymCheckinRepository gymVisits, PrepCheckinRepository prep, FitnessTargetsService targets) {
        this.users = users;
        this.foods = foods;
        this.activities = activities;
        this.gymVisits = gymVisits;
        this.prep = prep;
        this.targets = targets;
    }

    public record Day(String date, String label, int calories, int protein, boolean logged, boolean proteinHit,
                      int workouts, int verifiedWorkouts, boolean gym) {
    }

    public record Focus(String area, String title, String text, String link, String linkLabel) {
    }

    @GetMapping("/week/{userId}")
    public ResponseEntity<?> week(@PathVariable Long userId) {
        Optional<User> found = users.findById(userId).filter(u -> !u.isDeactivated());
        if (found.isEmpty()) return ResponseEntity.badRequest().body(Map.of("message", "Please log in again."));
        User u = found.get();
        FitnessTargetsService.Targets tg = targets.targetsFor(u);
        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(6);

        List<Activity> acts = activities.findByUserId(userId);
        Set<String> gymDays = new HashSet<>();
        gymVisits.findByUserIdAndDayGreaterThanEqual(userId, from.toString()).forEach(v -> gymDays.add(v.getDay()));

        List<Day> days = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(today); d = d.plusDays(1)) {
            String ds = d.toString();
            List<FoodLog> meals = foods.findByUserIdAndLogDateOrderByIdAsc(userId, ds);
            int kcal = meals.stream().mapToInt(FoodLog::getCalories).sum();
            int protein = (int) Math.round(meals.stream().mapToDouble(FoodLog::getProtein).sum());
            int w = (int) acts.stream().filter(a -> ds.equals(a.getDate())).count();
            int vw = (int) acts.stream().filter(a -> ds.equals(a.getDate()) && a.isVerified()).count();
            days.add(new Day(ds, d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH), kcal, protein,
                    !meals.isEmpty(), tg.proteinG() > 0 && protein >= tg.proteinG() * 0.9, w, vw, gymDays.contains(ds)));
        }

        int logged = (int) days.stream().filter(Day::logged).count();
        int proteinDays = (int) days.stream().filter(Day::proteinHit).count();
        int trainingDays = (int) days.stream().filter(d -> d.workouts() > 0 || d.gym()).count();
        int verifiedDays = (int) days.stream().filter(d -> d.verifiedWorkouts() > 0 || d.gym()).count();
        int gym = (int) days.stream().filter(Day::gym).count();
        // Averages use complete days only (today is still going)
        List<Day> complete = days.stream().filter(d -> d.logged() && !d.date().equals(today.toString())).toList();
        Integer avgKcal = complete.isEmpty() ? null : (int) Math.round(complete.stream().mapToInt(Day::calories).average().orElse(0));
        Integer avgProtein = complete.isEmpty() ? null : (int) Math.round(complete.stream().mapToInt(Day::protein).average().orElse(0));

        Double weightChange = null;
        List<PrepCheckin> weigh = prep.findByUserIdOrderByDayAsc(userId).stream()
                .filter(c -> c.getWeight() != null && !c.getDay().isBefore(today.minusDays(13))).toList();
        if (weigh.size() >= 2) {
            weightChange = Math.round((weigh.get(weigh.size() - 1).getWeight() - weigh.get(0).getWeight()) * 10) / 10.0;
        }

        // ---- score out of 100 ----
        double calScore = 0;
        if (avgKcal != null && tg.calories() > 0) {
            double off = Math.abs(avgKcal - tg.calories()) / (double) tg.calories();
            calScore = off <= 0.1 ? 15 : off <= 0.2 ? 8 : 3;
        }
        int score = (int) Math.round(proteinDays / 7.0 * 35 + Math.min(trainingDays, 4) / 4.0 * 30
                + logged / 7.0 * 20 + calScore);
        String grade = score >= 80 ? "Excellent week" : score >= 60 ? "Solid week" : score >= 40 ? "Getting there" : "Fresh start";

        // ---- wins ----
        List<String> wins = new ArrayList<>();
        if (trainingDays >= 3) wins.add(trainingDays + " training days" + (verifiedDays == trainingDays ? ", all verified." : "."));
        if (proteinDays >= 4) wins.add("Protein target hit on " + proteinDays + " of 7 days.");
        if (logged >= 6) wins.add("Food logged " + logged + " days. That's how progress gets measured.");
        if (gym >= 3) wins.add(gym + " gym check-ins.");
        if (avgKcal != null && calScore == 15) wins.add("Calories averaged " + avgKcal + " kcal, right on your " + tg.calories() + " goal.");
        if (wins.isEmpty() && (logged > 0 || trainingDays > 0)) wins.add("You showed up. Build on it next week.");

        // ---- one focus ----
        Focus focus;
        if (logged < 3) {
            focus = new Focus("LOGGING", "Log your food 5 days next week",
                    "Only " + logged + " day" + (logged == 1 ? "" : "s") + " logged, so FitJanta can't tell if you're on pace. "
                            + "Type meals the way you'd say them: \"2 roti, dal, sabzi\".", "food.html", "Log a meal");
        } else if (proteinDays < 4) {
            int gap = avgProtein == null ? tg.proteinG() / 3 : Math.max(10, tg.proteinG() - avgProtein);
            focus = new Focus("PROTEIN", "Add about " + gap + " g of protein a day",
                    "You averaged " + (avgProtein == null ? "?" : avgProtein) + " g against a " + tg.proteinG() + " g target. "
                            + "Add one serving to your smallest meal: curd, eggs, paneer, soya chunks or a scoop of whey.",
                    "meal-coach.html", "Get meal ideas");
        } else if (trainingDays < 3) {
            focus = new Focus("TRAINING", "Train 3 days next week",
                    trainingDays + " session" + (trainingDays == 1 ? "" : "s") + " this week. Three full-body or upper/lower sessions "
                            + "let you hit every muscle twice. Plan the days now.", "activity.html", "Start a workout");
        } else if (avgKcal != null && tg.calories() > 0 && Math.abs(avgKcal - tg.calories()) > tg.calories() * 0.15) {
            boolean over = avgKcal > tg.calories();
            focus = new Focus("CALORIES", over ? "Trim about " + (avgKcal - tg.calories()) + " kcal a day"
                    : "Eat about " + (tg.calories() - avgKcal) + " kcal more a day",
                    "You averaged " + avgKcal + " kcal against " + tg.calories() + ". "
                            + (over ? "Cut liquid calories, fried snacks or one extra roti first."
                            : "Add a milk-and-banana shake or an extra katori of rice or dal."), "food.html", "Open food diary");
        } else if (verifiedDays < trainingDays) {
            focus = new Focus("VERIFY", "Verify every workout",
                    "Some sessions had no GPS or photo, so they earn no XP. Add a photo or track with GPS next time.",
                    "activity.html", "Track a workout");
        } else {
            focus = new Focus("PROGRESS", "Add one rep or a little weight",
                    "Habits are locked in. Now push progressive overload on your main lifts: beat last week by one rep.",
                    "learn.html#guide-hypertrophy", "Read: how muscle grows");
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("from", from.toString());
        out.put("to", today.toString());
        out.put("days", days);
        out.put("loggedDays", logged);
        out.put("proteinDays", proteinDays);
        out.put("trainingDays", trainingDays);
        out.put("verifiedDays", verifiedDays);
        out.put("gymDays", gym);
        out.put("avgCalories", avgKcal);
        out.put("avgProtein", avgProtein);
        out.put("calorieGoal", tg.calories());
        out.put("proteinGoal", tg.proteinG());
        out.put("weightChange", weightChange);
        out.put("score", Math.min(100, score));
        out.put("grade", grade);
        out.put("wins", wins);
        out.put("focus", focus);
        return ResponseEntity.ok(out);
    }
}
