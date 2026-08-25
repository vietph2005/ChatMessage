package com.chatmessage.application.presence;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class PresenceService {

    // Map of userId -> count of active WebSocket sessions
    private final Map<String, Integer> activeConnections = new ConcurrentHashMap<>();

    /**
     * Records a new connection for the user.
     * @return true if this connection transitioned the user from OFFLINE to ONLINE.
     */
    public boolean userConnected(String userId) {
        if (userId == null || userId.isBlank()) {
            return false;
        }

        final boolean[] transitioned = {false};
        activeConnections.compute(userId, (key, count) -> {
            if (count == null || count <= 0) {
                transitioned[0] = true;
                log.info("User {} is now ONLINE", userId);
                return 1;
            }
            return count + 1;
        });

        return transitioned[0];
    }

    /**
     * Records a disconnection for the user.
     * @return true if this disconnection transitioned the user from ONLINE to OFFLINE.
     */
    public boolean userDisconnected(String userId) {
        if (userId == null || userId.isBlank()) {
            return false;
        }

        final boolean[] transitioned = {false};
        activeConnections.compute(userId, (key, count) -> {
            if (count == null || count <= 1) {
                transitioned[0] = true;
                log.info("User {} is now OFFLINE", userId);
                return null; // remove key
            }
            return count - 1;
        });

        return transitioned[0];
    }

    /**
     * Checks if a user is currently online.
     */
    public boolean isUserOnline(String userId) {
        if (userId == null) return false;
        Integer count = activeConnections.get(userId);
        return count != null && count > 0;
    }

    /**
     * Returns a set of all currently online user IDs.
     */
    public Set<String> getOnlineUserIds() {
        return Collections.unmodifiableSet(activeConnections.keySet());
    }
}
