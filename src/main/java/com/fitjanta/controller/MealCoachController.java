package com.fitjanta.controller;

import com.fitjanta.model.CoachMessage;
import com.fitjanta.model.User;
import com.fitjanta.repository.CoachMessageRepository;
import com.fitjanta.repository.UserRepository;
import com.fitjanta.service.MealCoachService;
import com.fitjanta.service.SimpleJson;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Meal coach chat: ask what to eat before or after training.
 *   POST /api/coach/ask      {userId, message, when?, minutes?, diet?}
 *   GET  /api/coach/history?userId=
 *   DELETE /api/coach/history?userId=
 */
@RestController
@RequestMapping("/api/coach")
public class MealCoachController {

    private static final Set<String> DIETS = Set.of("NONVEG", "EGG", "VEG", "VEGAN");
    private static final int MAX_PER_HOUR = 60;

    private final MealCoachService coach;
    private final UserRepository users;
    private final CoachMessageRepository history;

    public MealCoachController(MealCoachService coach, UserRepository users, CoachMessageRepository history) {
        this.coach = coach;
        this.users = users;
        this.history = history;
    }

    public record AskRequest(Long userId, String message, String when, Integer minutes, String diet) {
    }

    @PostMapping("/ask")
    public ResponseEntity<?> ask(@RequestBody AskRequest req) {
        if (req == null || req.userId() == null) return error("Please log in again.");
        Optional<User> found = users.findById(req.userId()).filter(u -> !u.isDeactivated());
        if (found.isEmpty()) return error("Please log in again.");
        User u = found.get();
        String message = req.message() == null ? "" : req.message().trim();
        if (message.length() > 500) message = message.substring(0, 500);
        if (message.isEmpty() && req.when() == null) return error("Ask me something first.");
        if (history.countByUserIdAndCreatedAtAfter(u.getId(), LocalDateTime.now().minusHours(1)) >= MAX_PER_HOUR) {
            return ResponseEntity.status(429).body(Map.of("message", "That's a lot of questions! Try again in a little while."));
        }

        String diet = req.diet() == null ? null : req.diet().trim().toUpperCase();
        if (diet != null && !DIETS.contains(diet)) diet = null;
        if (diet != null && !diet.equals(u.getDietType())) {
            u.setDietType(diet);                    // remember the member's food preference
            users.save(u);
        }
        String when = req.when() == null ? null : req.when().trim().toUpperCase();
        if (when != null && !when.equals("PRE") && !when.equals("POST")) when = null;
        Integer minutes = req.minutes() == null ? null : Math.max(0, Math.min(600, req.minutes()));

        MealCoachService.Reply reply = coach.answer(u, message, when, minutes, diet);

        CoachMessage m = new CoachMessage();
        m.setUserId(u.getId());
        m.setQuestion(message.isEmpty() ? (when + (minutes == null ? "" : " " + minutes + " min")) : message);
        m.setReplyJson(SimpleJson.write(reply));
        history.save(m);
        return ResponseEntity.ok(reply);
    }

    // Latest 20 questions and answers, oldest first. "reply" is the stored JSON text.
    @GetMapping("/history")
    public List<Map<String, Object>> history(@RequestParam Long userId) {
        List<CoachMessage> list = new ArrayList<>(history.findTop20ByUserIdOrderByIdDesc(userId));
        Collections.reverse(list);
        List<Map<String, Object>> out = new ArrayList<>();
        for (CoachMessage m : list) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", m.getId());
            row.put("question", m.getQuestion());
            row.put("reply", m.getReplyJson());
            row.put("createdAt", m.getCreatedAt());
            out.add(row);
        }
        return out;
    }

    @DeleteMapping("/history")
    public Map<String, Object> clear(@RequestParam Long userId) {
        history.deleteByUserId(userId);
        return Map.of("cleared", true);
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of("ai", coach.aiEnabled());
    }

    private static ResponseEntity<Map<String, String>> error(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
}
