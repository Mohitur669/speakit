package com.speakit.tts.service;

import com.github.benmanes.caffeine.cache.Cache;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class WSTicketServiceTest {

    @Test
    void expiredTicketsAreBoundedWithoutConsumeCalls() {
        WSTicketService service = new WSTicketService();
        for (int i = 0; i < 50_050; i++) {
            service.createTicket("user_" + i);
        }

        Object ticketCache = ReflectionTestUtils.getField(service, "tickets");
        assertNotNull(ticketCache, "WSTicketService should use a bounded expiring Caffeine Cache named 'tickets'");
        assertTrue(ticketCache instanceof Cache<?, ?>);
        Cache<?, ?> cache = (Cache<?, ?>) ticketCache;
        cache.cleanUp();
        assertTrue(cache.estimatedSize() <= 50_000, "Ticket cache must remain bounded");
    }

    @Test
    @SuppressWarnings("unchecked")
    void expiredTicketsEvictAutomaticallyWithoutAnotherConsumeTrigger() {
        AtomicLong fakeNanos = new AtomicLong(0L);
        WSTicketService service = new WSTicketService(fakeNanos::get);
        String ticket = service.createTicket("alice");
        assertNotNull(ticket);

        fakeNanos.addAndGet(TimeUnit.SECONDS.toNanos(31));
        Cache<String, String> cache = (Cache<String, String>) ReflectionTestUtils.getField(service, "tickets");
        cache.cleanUp();

        assertEquals(0L, cache.estimatedSize(), "Expired ticket must be evicted without another consumeTicket call");
        assertNull(service.consumeTicket(ticket));
    }
}
