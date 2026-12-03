package com.prabhatech.videoanalytics.dahua.dss;

import com.prabhatech.videoanalytics.dahua.DahuaProperties;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.ResourceAccessException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class DssSessionManagerTest {
    @Test
    void nextMaintenanceLogsInAgainAfterHeartbeatFailure() {
        DahuaProperties properties = new DahuaProperties();
        properties.setEnabled(true);
        properties.setUsername("test");
        properties.setPassword("test");
        DssHttpClient client = new DssHttpClient(properties) {
            private int authorizationRequests;

            @Override
            public Map<String, Object> post(String uri, Object body, String token) {
                assertEquals("/brms/api/v1.0/accounts/authorize", uri);
                return switch (++authorizationRequests) {
                    case 1, 3 -> Map.of("realm", "test-realm", "randomKey", "challenge");
                    case 2 -> Map.of("token", "first-token", "credential", "first-credential");
                    case 4 -> Map.of("token", "next-token", "credential", "next-credential");
                    default -> throw new AssertionError("Unexpected authorization request");
                };
            }

            @Override
            public Map<String, Object> put(String uri, Object body, String token) {
                assertEquals("/brms/api/v1.0/accounts/keepalive", uri);
                assertEquals("first-token", token);
                throw new ResourceAccessException("Connection timed out");
            }
        };
        DssSessionManager session = new DssSessionManager(properties, client);
        DssSessionScheduler scheduler = new DssSessionScheduler(properties, session);

        scheduler.maintainSession();
        assertEquals("first-token", session.requireToken());

        scheduler.maintainSession();
        assertFalse(session.isLoggedIn());
        assertNull(session.getCredential());

        scheduler.maintainSession();
        assertEquals("next-token", session.requireToken());
    }
}
