package com.fitjanta;

import com.fitjanta.model.User;
import com.fitjanta.service.FitnessTargetsService;
import com.fitjanta.service.MealCoachService;
import com.fitjanta.service.MealCoachService.Reply;
import com.fitjanta.service.NutritionAiService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The pre/post-workout meal coach gives sensible, diet-correct meals with the right timing. */
class MealCoachServiceTest {

    private final MealCoachService coach =
            new MealCoachService(new NutritionAiService(), new FitnessTargetsService(), "", "x");

    private User user(double kg, String goal) {
        User u = new User();
        u.setSex("MALE");
        u.setAge(25);
        u.setHeightCm(175.0);
        u.setWeightKg(kg);
        u.setGoal(goal);
        u.setActivityLevel("MODERATE");
        return u;
    }

    @Test
    void fullMealTwoHoursBefore() {
        Reply r = coach.answer(user(80, "BUILD_MUSCLE"), "what should I eat before gym in 3 hours", null, null, null);
        assertEquals("PRE", r.when());
        assertEquals(180, r.minutes());
        assertFalse(r.meals().isEmpty());
        // 0.4 g/kg protein (32 g) and ~1.3 g/kg carbs (104 g) for a full meal
        r.meals().forEach(m -> assertTrue(m.protein() >= 20, m.title() + " protein " + m.protein()));
        r.meals().forEach(m -> assertTrue(m.carbs() >= 60, m.title() + " carbs " + m.carbs()));
    }

    @Test
    void lastMinuteSnackHasNoHeavyProteinOrFat() {
        Reply r = coach.answer(user(70, "MAINTAIN"), "gym in 20 min, what to eat?", null, null, null);
        assertEquals(20, r.minutes());
        r.meals().forEach(m -> assertTrue(m.fat() <= 5, m.title() + " fat " + m.fat()));
        r.meals().forEach(m -> assertTrue(m.carbs() >= 12, m.title() + " carbs " + m.carbs()));
    }

    @Test
    void postWorkoutProteinScalesWithBodyWeight() {
        Reply r = coach.answer(user(100, "LOSE_FAT"), "post workout meal", null, null, null);
        assertEquals("POST", r.when());
        r.meals().forEach(m -> assertTrue(m.protein() >= 30, m.title() + " protein " + m.protein()));
    }

    @Test
    void vegetarianNeverGetsMeatOrEggs() {
        Reply r = coach.answer(user(70, "BUILD_MUSCLE"), "after workout meal, I'm vegetarian", null, null, null);
        assertEquals("VEG", r.diet());
        assertFalse(r.meals().isEmpty());
        r.meals().forEach(m -> assertTrue(m.diet().equals("VEG") || m.diet().equals("VEGAN"), m.title()));
    }

    @Test
    void veganGetsVeganOnly() {
        Reply r = coach.answer(user(70, "MAINTAIN"), "pre workout in 2 hours, vegan", null, null, null);
        r.meals().forEach(m -> assertEquals("VEGAN", m.diet(), m.title()));
    }

    @Test
    void answersCommonQuestions() {
        assertTrue(coach.answer(user(80, "MAINTAIN"), "how much caffeine before training?", null, null, null)
                .text().contains("240"));                    // 3 mg/kg x 80 kg
        assertTrue(coach.answer(user(80, "MAINTAIN"), "should I take creatine", null, null, null)
                .text().contains("3-5 g"));
        Reply unclear = coach.answer(user(80, "MAINTAIN"), "what should I eat", null, null, null);
        assertNull(unclear.when());
        assertFalse(unclear.suggestions().isEmpty());
    }
}
