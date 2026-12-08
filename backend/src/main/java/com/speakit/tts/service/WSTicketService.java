package com.speakit.tts.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Manages short-lived tickets for secure WebSocket handshakes.
 * Prevents JWT exposure in WebSocket query parameters.
 */
@Service
@Slf4j
public class WSTicketService {

    // Ticket valid for 30 seconds
    private static final long TICKET_TTL_MS = 30_000L;
    private static final long MAX_TICKETS = 50_000L;

    // shortcut: single-node Coolify deployment (1 backend replica), move WS ticket store to Redis when scaling past 1 replica
    private final Cache<String, String> tickets;

    public WSTicketService() {
        this(Ticker.systemTicker());
    }

    WSTicketService(Ticker ticker) {
        this.tickets = Caffeine.newBuilder()
                .ticker(ticker)
                .expireAfterWrite(TICKET_TTL_MS, TimeUnit.MILLISECONDS)
                .maximumSize(MAX_TICKETS)
                .build();
    }

    public String createTicket(String username) {
        String ticket = UUID.randomUUID().toString();
        tickets.put(ticket, username);
        log.debug("WebSocket ticket created for user: {}", username);
        return ticket;
    }

    @Nullable
    public String consumeTicket(@Nullable String ticket) {
        if (ticket == null || ticket.isBlank()) {
            return null;
        }
        String username = tickets.asMap().remove(ticket);
        if (username != null) {
            log.debug("WebSocket ticket consumed for user: {}", username);
        }
        return username;
    }
}
