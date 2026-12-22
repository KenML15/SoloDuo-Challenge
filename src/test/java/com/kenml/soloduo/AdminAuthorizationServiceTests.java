package com.kenml.soloduo;

import com.kenml.soloduo.service.AdminAuthorizationService;
import com.kenml.soloduo.service.DuoMatchmakerService;
import com.kenml.soloduo.repository.DuoPairRepository;
import com.kenml.soloduo.repository.PlayerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AdminAuthorizationServiceTests {

    private static final String TEST_TOKEN = "test-token-that-is-at-least-thirty-two-characters-long";

    @Test
    void acceptsConfiguredBearerToken() {
        AdminAuthorizationService authorization = new AdminAuthorizationService(TEST_TOKEN);

        authorization.requireAdmin("Bearer " + TEST_TOKEN);
    }

    @Test
    void rejectsMissingOrIncorrectToken() {
        AdminAuthorizationService authorization = new AdminAuthorizationService(TEST_TOKEN);

        ResponseStatusException missing = assertThrows(
                ResponseStatusException.class, () -> authorization.requireAdmin(null));
        ResponseStatusException incorrect = assertThrows(
                ResponseStatusException.class, () -> authorization.requireAdmin("Bearer wrong-token"));

        assertEquals(HttpStatus.UNAUTHORIZED, missing.getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, incorrect.getStatusCode());
    }

    @Test
    void reportsWhenAdminAccessIsNotConfigured() {
        AdminAuthorizationService authorization = new AdminAuthorizationService("");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> authorization.requireAdmin("Bearer any-token"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatusCode());
    }

    @Test
    void rejectsWeakConfiguredTokens() {
        assertThrows(IllegalArgumentException.class, () -> new AdminAuthorizationService("short"));
    }

    @Test
    void refusesToReplaceAnExistingWeeklyDraw() {
        PlayerRepository players = mock(PlayerRepository.class);
        DuoPairRepository pairs = mock(DuoPairRepository.class);
        when(pairs.existsByWeekNumber(3)).thenReturn(true);
        when(players.findAllActiveForUpdate()).thenReturn(java.util.List.of(new com.kenml.soloduo.model.Player()));
        DuoMatchmakerService matchmaker = new DuoMatchmakerService(players, pairs, "organizador");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> matchmaker.generatePairsForWeek(3));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(pairs, never()).save(any());
    }
}
