package com.fitjanta.service;

import com.fitjanta.model.User;
import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * Personal daily targets from the user's body profile.
 *
 * - BMR: Mifflin-St Jeor equation (most accurate general-population formula)
 * - TDEE: BMR x activity factor
 * - Goal adjustment: fat loss -20 %, muscle gain +10 %, strength +5 %
 * - Protein: 1.6-2.2 g per kg body weight depending on goal (ISSN position stand)
 * - Fat: 25 % of calories (at least 0.6 g/kg), carbs = the rest
 */
@Service
public class FitnessTargetsService {

    public record Targets(boolean personalised, Integer bmr, Integer tdee, int calories,
                          int proteinG, int carbsG, int fatG, double waterLitres,
                          String goal, String goalLabel, String explanation) {
    }

    public Targets targetsFor(User u) {
        String goal = u.getGoal();
        if (!hasBodyProfile(u)) {
            int cal = u.getCalorieGoal();
            return new Targets(false, null, null, cal,
                    (int) Math.round(cal * 0.20 / 4), (int) Math.round(cal * 0.50 / 4), (int) Math.round(cal * 0.30 / 9),
                    2.5, goal, goalLabel(goal),
                    "Add your age, height, weight and activity in Profile for personalised targets.");
        }

        double kg = u.getWeightKg();
        double exactBmr = bmr(u);
        int bmr = (int) Math.round(exactBmr);
        // Round only at the end so no precision is lost
        int tdee = (int) Math.round(exactBmr * activityFactor(u.getActivityLevel()));

        int calories = u.isAutoCalories() || u.getCalorieGoal() <= 0 ? goalCalories(u, tdee) : u.getCalorieGoal();

        double proteinPerKg = switch (goal) {
            case "LOSE_FAT" -> 2.2;      // high protein protects muscle in a deficit
            case "BUILD_MUSCLE" -> 2.0;
            case "STRENGTH" -> 1.8;
            default -> 1.6;
        };
        int protein = (int) Math.round(kg * proteinPerKg);
        int fat = (int) Math.round(Math.max(calories * 0.25 / 9, kg * 0.6));
        int carbs = (int) Math.max(50, Math.round((calories - protein * 4 - fat * 9) / 4.0));
        double water = Math.round(kg * 0.035 * 10) / 10.0;   // ~35 ml per kg

        String explanation = String.format(Locale.ROOT,
                "BMR %d kcal x %s activity = %d kcal maintenance. %s",
                bmr, activityLabel(u.getActivityLevel()).toLowerCase(Locale.ROOT), tdee,
                switch (goal) {
                    case "LOSE_FAT" -> "A 20% deficit loses ~0.5-0.7% body weight per week while keeping muscle.";
                    case "BUILD_MUSCLE" -> "A 10% surplus builds lean muscle with minimal fat gain.";
                    case "STRENGTH" -> "A small 5% surplus fuels heavy training and recovery.";
                    default -> "Eating at maintenance keeps your weight stable.";
                });

        return new Targets(true, bmr, tdee, calories, protein, carbs, fat, water, goal, goalLabel(goal), explanation);
    }

    /** Daily calories for the goal, never below a safe minimum. */
    public int goalCalories(User u, int tdee) {
        double factor = switch (u.getGoal()) {
            case "LOSE_FAT" -> 0.80;
            case "BUILD_MUSCLE" -> 1.10;
            case "STRENGTH" -> 1.05;
            default -> 1.00;
        };
        int min = "FEMALE".equals(u.getSex()) ? 1200 : 1500;
        int kcal = (int) Math.max(min, Math.round(tdee * factor / 10.0) * 10);
        return Math.min(kcal, 5000);
    }

    public boolean hasBodyProfile(User u) {
        return u.getWeightKg() != null && u.getHeightCm() != null && u.getAge() != null && u.getSex() != null
                && u.getWeightKg() > 25 && u.getHeightCm() > 100 && u.getAge() >= 13;
    }

    /** Mifflin-St Jeor */
    double bmr(User u) {
        double base = 10 * u.getWeightKg() + 6.25 * u.getHeightCm() - 5 * u.getAge();
        return "FEMALE".equals(u.getSex()) ? base - 161 : base + 5;
    }

    static double activityFactor(String level) {
        return switch (level == null ? "MODERATE" : level) {
            case "SEDENTARY" -> 1.2;
            case "LIGHT" -> 1.375;
            case "ACTIVE" -> 1.725;
            case "ATHLETE" -> 1.9;
            default -> 1.55;
        };
    }

    public static String activityLabel(String level) {
        return switch (level == null ? "MODERATE" : level) {
            case "SEDENTARY" -> "Sedentary";
            case "LIGHT" -> "Light";
            case "ACTIVE" -> "Very active";
            case "ATHLETE" -> "Athlete";
            default -> "Moderate";
        };
    }

    public static String goalLabel(String goal) {
        return switch (goal == null ? "MAINTAIN" : goal) {
            case "LOSE_FAT" -> "Lose fat";
            case "BUILD_MUSCLE" -> "Build muscle";
            case "STRENGTH" -> "Get stronger";
            default -> "Stay fit";
        };
    }

    /**
     * Calories burned with the Compendium of Physical Activities METs:
     * kcal = MET x body weight (kg) x hours. Speed picks the right MET.
     */
    public int caloriesBurned(String type, double distanceKm, int minutes, Double weightKg) {
        double kg = weightKg == null || weightKg < 25 ? 70 : weightKg;
        String t = type == null ? "" : type.toLowerCase(Locale.ROOT);
        double hours = minutes > 0 ? minutes / 60.0 : 0;

        // Estimate the time from typical speeds if only distance was given
        if (hours == 0 && distanceKm > 0) {
            double typicalSpeed = switch (t) {
                case "running" -> 9.5;
                case "cycling" -> 18;
                default -> 5;
            };
            hours = distanceKm / typicalSpeed;
        }
        double speed = hours > 0 && distanceKm > 0 ? distanceKm / hours : 0;

        double met = switch (t) {
            case "walking" -> speed == 0 ? 3.5 : speed < 4.0 ? 2.8 : speed < 5.0 ? 3.5 : speed < 5.6 ? 4.3 : speed < 6.5 ? 5.0 : 7.0;
            case "running" -> speed == 0 ? 9.8 : speed < 8 ? 7.0 : speed < 9.7 ? 8.3 : speed < 11.3 ? 9.8
                    : speed < 12.9 ? 11.0 : speed < 14.5 ? 11.8 : speed < 16 ? 12.8 : 14.5;
            case "cycling" -> speed == 0 ? 7.5 : speed < 16 ? 4.0 : speed < 19 ? 6.8 : speed < 22.5 ? 8.0 : speed < 25.7 ? 10.0 : 12.0;
            case "swimming" -> 7.0;
            case "workout", "gym" -> 5.0;   // resistance training, vigorous sets with rests
            case "yoga" -> 2.5;
            default -> 4.0;
        };
        return (int) Math.round(met * kg * hours);
    }
}
