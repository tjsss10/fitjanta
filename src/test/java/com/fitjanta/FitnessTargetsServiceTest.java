package com.fitjanta;

import com.fitjanta.model.User;
import com.fitjanta.service.FitnessTargetsService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the calorie/macro maths against hand-calculated reference values.
 */
class FitnessTargetsServiceTest {

    private final FitnessTargetsService svc = new FitnessTargetsService();

    private User user(String sex, int age, double cm, double kg, String activity, String goal) {
        User u = new User();
        u.setSex(sex);
        u.setAge(age);
        u.setHeightCm(cm);
        u.setWeightKg(kg);
        u.setActivityLevel(activity);
        u.setGoal(goal);
        u.setAutoCalories(true);
        return u;
    }

    @Test
    void mifflinStJeorMale() {
        // 10*75 + 6.25*178 - 5*21 + 5 = 1762.5 -> 1763 ; x1.55 = 2732
        var t = svc.targetsFor(user("MALE", 21, 178, 75, "MODERATE", "MAINTAIN"));
        assertEquals(1763, t.bmr());
        assertEquals(2732, t.tdee());
        assertEquals(2730, t.calories());
        assertEquals(120, t.proteinG());   // 1.6 g/kg
    }

    @Test
    void mifflinStJeorFemaleFatLoss() {
        // 10*60 + 6.25*163 - 5*25 - 161 = 1332.75 -> 1333 ; x1.375 = 1833 ; x0.8 = 1466 -> 1470
        var t = svc.targetsFor(user("FEMALE", 25, 163, 60, "LIGHT", "LOSE_FAT"));
        assertEquals(1333, t.bmr());
        assertEquals(1833, t.tdee());
        assertEquals(1470, t.calories());
        assertEquals(132, t.proteinG());   // 2.2 g/kg
    }

    @Test
    void muscleGainSurplus() {
        var t = svc.targetsFor(user("MALE", 21, 178, 75, "MODERATE", "BUILD_MUSCLE"));
        assertEquals(3010, t.calories());  // 2732 x 1.10 = 3005 -> 3010
        assertEquals(150, t.proteinG());   // 2.0 g/kg
    }

    @Test
    void metCaloriesForRunning() {
        // 5 km in 30 min = 10 km/h -> MET 9.8 ; 9.8 x 70 kg x 0.5 h = 343
        assertEquals(343, svc.caloriesBurned("Running", 5, 30, 70.0));
        // Heavier person burns more for the same run
        assertTrue(svc.caloriesBurned("Running", 5, 30, 90.0) > 343);
    }

    @Test
    void withoutBodyProfileFallsBackToGoal() {
        User u = new User();
        u.setCalorieGoal(2200);
        var t = svc.targetsFor(u);
        assertFalse(t.personalised());
        assertEquals(2200, t.calories());
    }
}
