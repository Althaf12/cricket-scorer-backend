package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Closing an Eternivity account: live links stop working at once, then everything of the user's goes. */
@Service
public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);
    private static final String MATCHES = "(SELECT match_id FROM cricket_match WHERE owner_id = ?)";

    private final JdbcTemplate jdbc;

    public AccountService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public void pause(String userId) {
        jdbc.update("UPDATE users SET status = ? WHERE user_id = ?", User.CLOSING, userId);
    }

    @Transactional
    public void resume(String userId) {
        jdbc.update("UPDATE users SET status = 'ACTIVE' WHERE user_id = ? AND status = ?", userId, User.CLOSING);
    }

    /** Removes every row of the user's, or none, including what they deleted before (those are only hidden). */
    @Transactional
    public void erase(String userId) {
        for (String table : new String[]{"cricket_delivery", "cricket_innings", "cricket_match_access", "cricket_match_player"}) {
            jdbc.update("DELETE FROM " + table + " WHERE match_id IN " + MATCHES, userId);
        }
        jdbc.update("DELETE FROM cricket_match WHERE owner_id = ?", userId);
        jdbc.update("DELETE FROM cricket_tournament_team WHERE tournament_id IN"
                + " (SELECT tournament_id FROM cricket_tournament WHERE owner_id = ?)", userId);
        jdbc.update("DELETE FROM cricket_team_player WHERE team_id IN (SELECT team_id FROM cricket_team WHERE owner_id = ?)", userId);
        for (String table : new String[]{"cricket_tournament", "cricket_team", "cricket_player"}) {
            jdbc.update("DELETE FROM " + table + " WHERE owner_id = ?", userId);
        }
        jdbc.update("DELETE FROM users WHERE user_id = ?", userId);
        log.info("Erased everything of user {}", userId);
    }
}
