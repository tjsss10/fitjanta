package com.fitjanta.controller;

import com.fitjanta.repository.UserRepository;
import com.fitjanta.service.SimpleJson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * "Snap your thali": the AI only reads the photo into words, e.g.
 * "2 roti, 1 katori dal, 1 bowl rice". FitJanta's own food database then
 * works out the calories and macros, exactly as if the member had typed it,
 * and the member can correct the text before logging.
 *
 * Needs app.ai.key (AI_API_KEY on the server). Without it the endpoint says so
 * and the app hides the camera button.
 */
@RestController
@RequestMapping("/api/food")
public class FoodPhotoController {

    private static final Logger log = LoggerFactory.getLogger(FoodPhotoController.class);
    private static final int MAX_BYTES = 4_500_000;
    private static final int PER_DAY = 20;

    private final UserRepository users;
    private final String aiKey;
    private final String aiModel;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private final Map<String, Integer> usage = new ConcurrentHashMap<>();

    public FoodPhotoController(UserRepository users, @Value("${app.ai.key:}") String aiKey,
                               @Value("${app.ai.model:claude-haiku-5-5}") String aiModel) {
        this.users = users;
        this.aiKey = aiKey == null ? "" : aiKey.trim();
        this.aiModel = aiModel;
    }

    @GetMapping("/photo/status")
    public Map<String, Object> status() {
        return Map.of("enabled", !aiKey.isEmpty());
    }

    @PostMapping(value = "/photo", consumes = "multipart/form-data")
    public ResponseEntity<?> read(@RequestParam Long userId, @RequestParam MultipartFile photo) {
        if (users.findById(userId).filter(u -> !u.isDeactivated()).isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Please log in again."));
        }
        if (aiKey.isEmpty()) {
            return ResponseEntity.status(503).body(Map.of("message", "Photo logging isn't switched on yet. Type your meal instead."));
        }
        String key = userId + ":" + LocalDate.now();
        if (usage.merge(key, 1, Integer::sum) > PER_DAY) {
            return ResponseEntity.status(429).body(Map.of("message", "That's " + PER_DAY + " photos today. Type the rest of your meals."));
        }
        if (usage.size() > 5000) usage.keySet().removeIf(k -> !k.endsWith(LocalDate.now().toString()));
        try {
            byte[] bytes;
            try (InputStream in = photo.getInputStream()) { bytes = in.readNBytes(MAX_BYTES + 1); }
            if (bytes.length > MAX_BYTES) return ResponseEntity.badRequest().body(Map.of("message", "Photo is too large. Try again."));
            String type = mediaType(bytes);
            if (type == null) return ResponseEntity.badRequest().body(Map.of("message", "Use a JPG, PNG or WEBP photo."));

            String prompt = "This is a photo of a meal, usually Indian. List every food you can see with its portion, written the way "
                    + "someone in India would type it into a calorie tracker. Use common names (roti, chapati, paratha, rice, dal, "
                    + "rajma, chole, paneer, sabzi, bhindi, aloo, chicken curry, egg, curd, raita, salad, papad, pickle, sweet) and "
                    + "units (piece, katori, bowl, plate, glass, cup, tbsp). Estimate counts honestly. "
                    + "Reply with ONE line, comma separated, nothing else. Example: 2 roti, 1 katori dal, 1 bowl rice, 1 katori bhindi sabzi, 1 katori curd. "
                    + "If there is no food in the photo, reply exactly: NOT_FOOD";
            String body = "{\"model\":" + SimpleJson.quote(aiModel) + ",\"max_tokens\":200,\"messages\":[{\"role\":\"user\",\"content\":["
                    + "{\"type\":\"image\",\"source\":{\"type\":\"base64\",\"media_type\":" + SimpleJson.quote(type)
                    + ",\"data\":" + SimpleJson.quote(Base64.getEncoder().encodeToString(bytes)) + "}},"
                    + "{\"type\":\"text\",\"text\":" + SimpleJson.quote(prompt) + "}]}]}";
            HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.anthropic.com/v1/messages"))
                    .timeout(Duration.ofSeconds(30))
                    .header("x-api-key", aiKey)
                    .header("anthropic-version", "2023-06-01")
                    .header("content-type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() / 100 != 2) {
                log.warn("Food photo AI returned {}", res.statusCode());
                return ResponseEntity.status(502).body(Map.of("message", "Couldn't read the photo right now. Type your meal instead."));
            }
            String text = SimpleJson.findString(res.body(), "text");
            if (text == null || text.isBlank()) {
                return ResponseEntity.status(502).body(Map.of("message", "Couldn't read the photo. Type your meal instead."));
            }
            text = text.trim().replaceAll("[\\r\\n]+", ", ").replaceAll("\\.$", "");
            if (text.contains("NOT_FOOD")) {
                return ResponseEntity.badRequest().body(Map.of("message", "That doesn't look like food. Try a clearer photo of your plate."));
            }
            if (text.length() > 300) text = text.substring(0, 300);
            return ResponseEntity.ok(Map.of("description", text));
        } catch (Exception e) {
            log.warn("Food photo failed: {}", e.getMessage());
            return ResponseEntity.status(502).body(Map.of("message", "Couldn't read the photo. Type your meal instead."));
        }
    }

    private static String mediaType(byte[] b) {
        if (b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8) return "image/jpeg";
        if (b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "image/png";
        if (b.length > 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return "image/webp";
        return null;
    }
}
