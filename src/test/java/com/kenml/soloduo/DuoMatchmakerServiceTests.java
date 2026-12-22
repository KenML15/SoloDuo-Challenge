package com.kenml.soloduo;

import com.kenml.soloduo.model.DuoPair;
import com.kenml.soloduo.model.Player;
import com.kenml.soloduo.repository.DuoPairRepository;
import com.kenml.soloduo.repository.PlayerRepository;
import com.kenml.soloduo.service.DuoMatchmakerService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DuoMatchmakerServiceTests {

    @Test
    void leavesPlayersSoloRatherThanPairingIncompatibleRanks() {
        Player bronze = new Player();
        bronze.setId(1L);
        bronze.setCurrentTier("BRONZE");
        Player gold = new Player();
        gold.setId(2L);
        gold.setCurrentTier("GOLD");
        PlayerRepository players = mock(PlayerRepository.class);
        DuoPairRepository pairs = mock(DuoPairRepository.class);
        when(players.findAllActiveForUpdate()).thenReturn(java.util.List.of(bronze, gold));
        when(pairs.save(any(DuoPair.class))).thenAnswer(invocation -> invocation.getArgument(0));
        DuoMatchmakerService matchmaker = new DuoMatchmakerService(players, pairs, "organizador");

        java.util.List<DuoPair> result = matchmaker.generatePairsForWeek(1);

        assertEquals(2, result.size());
        assertTrue(result.stream().allMatch(pair -> pair.getPlayer2() == null));
        assertTrue(result.stream().anyMatch(pair -> pair.getPlayer1() == bronze));
        assertTrue(result.stream().anyMatch(pair -> pair.getPlayer1() == gold));
        result.forEach(pair -> assertNull(pair.getPlayer2()));
    }

    @Test
    void keepsEveryParticipantWhenTheGreedyPairingLeavesAnOddCompatibleGroup() {
        Player bronze = player(1L, "BRONZE");
        Player goldOne = player(2L, "GOLD");
        Player goldTwo = player(3L, "GOLD");
        Player goldThree = player(4L, "GOLD");
        PlayerRepository players = mock(PlayerRepository.class);
        DuoPairRepository pairs = mock(DuoPairRepository.class);
        when(players.findAllActiveForUpdate())
                .thenReturn(java.util.List.of(bronze, goldOne, goldTwo, goldThree));
        when(pairs.save(any(DuoPair.class))).thenAnswer(invocation -> invocation.getArgument(0));
        DuoMatchmakerService matchmaker = new DuoMatchmakerService(players, pairs, "organizador");

        java.util.List<DuoPair> result = matchmaker.generatePairsForWeek(1);

        assertEquals(4, result.stream().mapToInt(pair -> pair.getPlayer2() == null ? 1 : 2).sum());
        assertEquals(1, result.stream().filter(pair -> pair.getPlayer2() != null).count());
        assertEquals(2, result.stream().filter(pair -> pair.getPlayer2() == null).count());
    }

    private Player player(long id, String tier) {
        Player player = new Player();
        player.setId(id);
        player.setCurrentTier(tier);
        return player;
    }
}
