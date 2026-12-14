package com.oncampusdeals.chat.messaging;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

/** The sockets that are open on this replica, by user (a user may have several tabs open). */
@Component
public class SessionRegistry {

    private final Map<UUID, Set<WebSocketSession>> sessions = new ConcurrentHashMap<>();

    public void add(UUID userId, WebSocketSession session) {
        sessions.computeIfAbsent(userId, id -> ConcurrentHashMap.newKeySet()).add(session);
    }

    public void remove(UUID userId, WebSocketSession session) {
        sessions.computeIfPresent(userId, (id, open) -> {
            open.remove(session);
            return open.isEmpty() ? null : open;
        });
    }

    public Collection<WebSocketSession> sessionsOf(UUID userId) {
        Set<WebSocketSession> open = sessions.get(userId);
        return open == null ? List.of() : List.copyOf(open);
    }
}
