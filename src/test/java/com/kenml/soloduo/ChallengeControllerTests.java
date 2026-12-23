package com.kenml.soloduo;

import com.kenml.soloduo.controller.ChallengeController;
import com.kenml.soloduo.model.DailyLpSnapshot;
import com.kenml.soloduo.model.MatchRecord;
import com.kenml.soloduo.model.Player;
import com.kenml.soloduo.repository.DailyLpSnapshotRepository;
import com.kenml.soloduo.repository.DuoPairRepository;
import com.kenml.soloduo.repository.MatchRecordRepository;
import com.kenml.soloduo.repository.PlayerRepository;
import com.kenml.soloduo.service.AdminAuthorizationService;
import com.kenml.soloduo.service.DuoMatchmakerService;
import com.kenml.soloduo.service.RiotApiService;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChallengeControllerTests {

    @Test
    void accumulatesSeasonLpAndWeeklyBonusesAcrossTheChallenge() {
        LocalDate today = LocalDate.now(ZoneId.of("America/Costa_Rica"));
        LocalDate start = today.minusDays(27);
        Player target = player(1L, "Objetivo#CR", true, "SILVER", 200);
        Player competitor = player(2L, "Competidor#CR", false, "BRONZE", 250);
        target.setChallengeBaselineDate(start);
        competitor.setChallengeBaselineDate(start);
        List<Player> players = List.of(target, competitor);

        PlayerRepository playerRepository = mock(PlayerRepository.class);
        DailyLpSnapshotRepository snapshots = mock(DailyLpSnapshotRepository.class);
        DuoPairRepository pairs = mock(DuoPairRepository.class);
        DuoMatchmakerService matchmaker = mock(DuoMatchmakerService.class);
        RiotApiService riot = mock(RiotApiService.class);
        MatchRecordRepository matches = mock(MatchRecordRepository.class);
        AdminAuthorizationService authorization = mock(AdminAuthorizationService.class);
        when(playerRepository.findAllByActiveTrue()).thenReturn(new ArrayList<>(players));
        when(snapshots.findByPlayerIdOrderBySnapshotDateAsc(target.getId()))
                .thenReturn(snapshots(target, start, 50, 100, 160, 200));
        when(snapshots.findByPlayerIdOrderBySnapshotDateAsc(competitor.getId()))
                .thenReturn(snapshots(competitor, start, 100, 150, 200, 250));
        when(matches.findByPlayerIdAndQueueTypeAndCountsForPointsTrueAndPlayedAtBetweenOrderByPlayedAtAsc(
                any(), anyString(), any(), any()))
                .thenAnswer(invocation -> {
                    long playerId = invocation.getArgument(0);
                    LocalDateTime from = invocation.getArgument(2);
                    LocalDateTime until = invocation.getArgument(3);
                    if (playerId != competitor.getId()) return List.of();
                    int week = (int) java.time.temporal.ChronoUnit.DAYS.between(start, from.toLocalDate()) / 7 + 1;
                    int wins = week == 1 || week == 3 ? 8 : week == 2 ? 3 : 2;
                    List<MatchRecord> weekly = new ArrayList<>();
                    int gameCount = wins == 8 ? 10 : wins;
                    for (int index = 0; index < gameCount; index++) {
                        MatchRecord match = new MatchRecord();
                        match.setPlayer(competitor);
                        match.setQueueType("SOLO");
                        match.setCountsForPoints(true);
                        match.setVictory(wins == 8
                                ? index < 3 || index >= 4 && index < 7 || index >= 8
                                : index < wins);
                        match.setPlayedAt(from.plusMinutes(index));
                        weekly.add(match);
                    }
                    return weekly.stream()
                            .filter(match -> !match.getPlayedAt().isBefore(from)
                                    && !match.getPlayedAt().isAfter(until))
                            .toList();
                });

        ChallengeController controller = new ChallengeController(
                playerRepository, snapshots, pairs, matchmaker, riot, matches, authorization,
                start.toString(), 10, 5, 6, 20, "Premio", "America/Costa_Rica");

        List<ChallengeController.LeaderboardEntry> board = controller.getLeaderboard();

        assertEquals(competitor.getId(), board.get(0).id());
        assertEquals(250, board.get(0).netLpGain());
        assertEquals(40, board.get(0).bountyBonus());
        assertEquals(20, board.get(0).streakBonus());
        assertEquals(30, board.get(0).missionBonus());
        assertEquals(340, board.get(0).totalScore());
        assertEquals(200, board.get(1).netLpGain());
    }

    private Player player(long id, String riotId, boolean bounty, String tier, int currentLp) {
        Player player = new Player();
        player.setId(id);
        player.setRiotId(riotId);
        player.setBountyTarget(bounty);
        player.setInitialTier(tier);
        player.setInitialRank("IV");
        player.setInitialLp(0);
        player.setCurrentTier(tier);
        player.setCurrentRank("IV");
        player.setCurrentLp(currentLp);
        return player;
    }

    private List<DailyLpSnapshot> snapshots(Player player, LocalDate start, int... values) {
        List<DailyLpSnapshot> result = new ArrayList<>();
        for (int index = 0; index < values.length; index++) {
            DailyLpSnapshot snapshot = new DailyLpSnapshot();
            snapshot.setPlayer(player);
            snapshot.setSnapshotDate(start.plusDays((index + 1L) * 7 - 1));
            snapshot.setNetLpGain(values[index]);
            result.add(snapshot);
        }
        return result;
    }
}
