package com.fitjanta.service;

import com.fitjanta.model.User;
import com.fitjanta.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Deactivate (hide, come back any time by logging in) or permanently delete an account.
 * Deleting removes everything the member created: posts with their photos and videos,
 * comments, likes, follows, workouts, meals, challenges, territories and chat messages.
 */
@Service
public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);

    private final JdbcTemplate jdbc;
    private final UserRepository users;
    private final ImageStorageService images;
    private final VideoStorageService videos;

    public AccountService(JdbcTemplate jdbc, UserRepository users, ImageStorageService images,
                          VideoStorageService videos) {
        this.jdbc = jdbc;
        this.users = users;
        this.images = images;
        this.videos = videos;
    }

    public User deactivate(User u) {
        u.setDeactivated(true);
        u.setDeactivatedAt(LocalDateTime.now());
        u.setShareLocation(false);
        return users.save(u);
    }

    public User reactivate(User u) {
        u.setDeactivated(false);
        u.setDeactivatedAt(null);
        return users.save(u);
    }

    @Transactional
    public void delete(User u) {
        long id = u.getId();

        // Media files to remove once the rows are gone
        List<String> mediaPaths = new ArrayList<>();
        mediaPaths.add(u.getAvatarPath());
        mediaPaths.addAll(jdbc.queryForList("SELECT image_path FROM posts WHERE user_id = ?", String.class, id));
        List<String> videoPaths = new ArrayList<>(tryList("SELECT video_path FROM posts WHERE user_id = ?", id));
        mediaPaths.addAll(tryList("SELECT proof_photo_path FROM activities WHERE user_id = ?", id));

        String myPosts = "SELECT id FROM posts WHERE user_id = " + id;
        exec("DELETE FROM comments WHERE user_id = ? OR post_id IN (" + myPosts + ")", id);
        exec("DELETE FROM post_likes WHERE user_id = ? OR post_id IN (" + myPosts + ")", id);
        exec("DELETE FROM saved_posts WHERE user_id = ? OR post_id IN (" + myPosts + ")", id);
        exec("DELETE FROM posts WHERE user_id = ?", id);
        exec("DELETE FROM follows WHERE follower_id = ? OR following_id = ?", id, id);
        exec("DELETE FROM activity_reports WHERE user_id = ? OR activity_id IN (SELECT id FROM activities WHERE user_id = " + id + ")", id);
        exec("DELETE FROM activities WHERE user_id = ?", id);
        exec("DELETE FROM workout_sessions WHERE user_id = ?", id);
        exec("DELETE FROM food_log_items WHERE food_log_id IN (SELECT id FROM food_logs WHERE user_id = " + id + ")");
        exec("DELETE FROM food_logs WHERE user_id = ?", id);
        exec("DELETE FROM challenge_completions WHERE user_id = ?", id);
        exec("DELETE FROM territories WHERE user_id = ?", id);
        exec("DELETE FROM password_reset_codes WHERE user_id = ?", id);
        exec("DELETE FROM chat_messages WHERE user_id = ?", id);
        exec("DELETE FROM room_members WHERE user_id = ?", id);
        exec("DELETE FROM coach_messages WHERE user_id = ?", id);
        exec("DELETE FROM prep_checkins WHERE user_id = ?", id);
        exec("DELETE FROM prep_plans WHERE user_id = ?", id);
        exec("DELETE FROM gym_checkins WHERE user_id = ?", id);
        exec("DELETE FROM crew_members WHERE user_id = ?", id);
        exec("UPDATE crews SET owner_id = NULL WHERE owner_id = ?", id);
        exec("DELETE FROM users WHERE id = ?", id);

        for (String p : mediaPaths) images.delete(p);
        for (String p : videoPaths) videos.delete(p);
        log.info("Deleted account {} and all of its data", id);
    }

    private void exec(String sql, Object... args) {
        try {
            jdbc.update(sql, args);
        } catch (org.springframework.jdbc.BadSqlGrammarException missingTable) {
            // table not created yet on this database: nothing to delete
            log.debug("Skipped: {}", missingTable.getMessage());
        }
    }

    private List<String> tryList(String sql, long id) {
        try {
            return jdbc.queryForList(sql, String.class, id);
        } catch (org.springframework.jdbc.BadSqlGrammarException e) {
            return List.of();
        }
    }
}
