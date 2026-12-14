package ru.newfastpizza.gateway.security;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccessPolicyTest {

    private final AccessPolicy policy = new AccessPolicy();

    @Test
    void loginAndMenuArePublic() {
        assertTrue(policy.isPublic(HttpMethod.POST, "/api/auth/login"));
        assertTrue(policy.isPublic(HttpMethod.POST, "/api/auth/refresh"));
        assertTrue(policy.isPublic(HttpMethod.POST, "/api/auth/logout"));
        assertTrue(policy.isPublic(HttpMethod.GET, "/api/menu"));
        assertTrue(policy.isPublic(HttpMethod.POST, "/api/drivers/applications"));
    }

    @Test
    void cartAndAdminAreNotPublic() {
        assertFalse(policy.isPublic(HttpMethod.GET, "/api/cart"));
        assertFalse(policy.isPublic(HttpMethod.POST, "/api/menu"));
        assertFalse(policy.isPublic(HttpMethod.GET, "/api/admin/drivers"));
    }

    @Test
    void rolesAreMappedByPrefix() {
        assertEquals("ADMIN", policy.requiredRole("/api/admin/drivers").orElseThrow());
        assertEquals("DRIVER", policy.requiredRole("/api/driver/location").orElseThrow());
        assertEquals("CUSTOMER", policy.requiredRole("/api/orders/123").orElseThrow());
        assertTrue(policy.requiredRole("/api/auth/me").isEmpty());
    }

    @Test
    void internalPathsAreDetected() {
        assertTrue(policy.isInternal("/internal/users"));
        assertFalse(policy.isInternal("/api/auth/login"));
    }
}
