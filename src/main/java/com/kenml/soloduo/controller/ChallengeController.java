package com.kenml.soloduo.controller;

import com.kenml.soloduo.model.DuoPair;
import com.kenml.soloduo.model.Player;
import com.kenml.soloduo.repository.DailyLpSnapshotRepository;
import com.kenml.soloduo.repository.DuoPairRepository;
import com.kenml.soloduo.repository.PlayerRepository;
import com.kenml.soloduo.repository.MatchRecordRepository;
import com.kenml.soloduo.service.AdminAuthorizationService;
import com.kenml.soloduo.service.DuoMatchmakerService;
import com.kenml.soloduo.service.RiotApiService;
import org.springframework.web.bind.annotation.*;
import org.springframework.beans.factory.annotation.Value;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.*;

@RestController
@RequestMapping("/api/challenge")
public class ChallengeController {

    private final PlayerRepository playerRepository;
    private final DailyLpSnapshotRepository snapshotRepository;
    private final DuoPairRepository duoPairRepository;
    private final DuoMatchmakerService duoMatchmakerService;
    private final RiotApiService riotApiService;
    private final MatchRecordRepository matchRecordRepository;
    private final AdminAuthorizationService adminAuthorizationService;
    private final String challengeStartDate;
    private final int minimumWeeklyGames;
    private final int maximumDailyGames;
    private final int durationWeeks;
    private final int bountyBonusPoints;
    private final String challengePrize;
    private final ZoneId challengeZone;

    public ChallengeController(PlayerRepository playerRepository,
                               DailyLpSnapshotRepository snapshotRepository,
                               DuoPairRepository duoPairRepository,
                               DuoMatchmakerService duoMatchmakerService,
                               RiotApiService riotApiService,
                               MatchRecordRepository matchRecordRepository,
                               AdminAuthorizationService adminAuthorizationService,
                               @Value("${challenge.start-date:}") String challengeStartDate,
                               @Value("${challenge.minimum-weekly-games:10}") int minimumWeeklyGames,
                               @Value("${challenge.maximum-daily-games:5}") int maximumDailyGames,
                               @Value("${challenge.duration-weeks:6}") int durationWeeks,
                               @Value("${challenge.bounty-bonus-points:20}") int bountyBonusPoints,
                               @Value("${challenge.prize:Por definir}") String challengePrize,
                               @Value("${challenge.time-zone:America/Mexico_City}") String challengeTimeZone) {
        this.playerRepository = playerRepository;
        this.snapshotRepository = snapshotRepository;
        this.duoPairRepository = duoPairRepository;
        this.duoMatchmakerService = duoMatchmakerService;
        this.riotApiService = riotApiService;
        this.matchRecordRepository = matchRecordRepository;
        this.adminAuthorizationService = adminAuthorizationService;
        this.challengeStartDate = challengeStartDate;
        this.minimumWeeklyGames = minimumWeeklyGames;
        this.maximumDailyGames = maximumDailyGames;
        this.durationWeeks = durationWeeks;
        this.bountyBonusPoints = bountyBonusPoints;
        this.challengePrize = challengePrize;
        this.challengeZone = ZoneId.of(challengeTimeZone);
    }

    @GetMapping("/leaderboard")
    public List<LeaderboardEntry> getLeaderboard() {
        List<Player> players = playerRepository.findAllByActiveTrue();
        players.sort(Comparator.comparing(Player::getId));

        Optional<Player> bountyTargetOpt = players.stream()
                .filter(Player::isBountyTarget)
                .findFirst();
        int bountyTargetLpGain = bountyTargetOpt.map(Player::getNetLpGain).orElse(Integer.MAX_VALUE);
        WeekWindow week = currentWeek();

        List<LeaderboardEntry> board = new ArrayList<>();
        for (Player p : players) {
            int netLp = p.getNetLpGain();
            int bountyBonus = (!p.isBountyTarget() && bountyTargetOpt.isPresent() && netLp > bountyTargetLpGain)
                    ? bountyBonusPoints : 0;
            long weeklyGames = matchRecordRepository.countByPlayerIdAndQueueTypeAndCountsForPointsTrueAndPlayedAtBetween(
                    p.getId(), "SOLO", week.start().atStartOfDay(), week.end().atStartOfDay().minusNanos(1));

            board.add(new LeaderboardEntry(
                    p.getId(),
                    p.getRiotId(),
                    p.getMainRole(),
                    p.getCurrentTier(),
                    p.getCurrentRank(),
                    p.getCurrentLp(),
                    netLp,
                    p.isBountyTarget(),
                    bountyBonus,
                    netLp + bountyBonus,
                    weeklyGames,
                    weeklyGames >= minimumWeeklyGames
            ));
        }

        board.sort(Comparator.comparingInt(LeaderboardEntry::totalScore).reversed()
                .thenComparing(Comparator.comparingInt(LeaderboardEntry::netLpGain).reversed())
                .thenComparing(LeaderboardEntry::riotId, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        return board;
    }

    @GetMapping("/lp-history")
    public List<LpHistoryEntry> getLpHistory() {
        return snapshotRepository.findAllByOrderBySnapshotDateAsc().stream()
                .map(snapshot -> new LpHistoryEntry(
                        snapshot.getSnapshotDate(),
                        snapshot.getPlayer().getRiotId(),
                        snapshot.getNetLpGain(),
                        snapshot.getGamesPlayedToday()))
                .toList();
    }

    @GetMapping("/duo/{week}")
    public List<DuoPairEntry> getDuoPairs(@PathVariable int week) {
        if (week < 1) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "La semana debe ser mayor que cero");
        }
        return duoPairRepository.findByWeekNumberOrderByIdAsc(week).stream()
                .map(pair -> new DuoPairEntry(
                        pair.getWeekNumber(),
                        publicPlayer(pair.getPlayer1()),
                        pair.getPlayer2() == null ? null : publicPlayer(pair.getPlayer2()),
                        pair.getPlayer1().getNetLpGain()
                                + (pair.getPlayer2() == null ? 0 : pair.getPlayer2().getNetLpGain()),
                        pair.getDrawId(),
                        pair.getDrawSeed(),
                        pair.getDrawnAt(),
                        pair.getDrawnBy()))
                .toList();
    }

    @PostMapping("/duo/generate/{week}")
    public List<DuoPair> generateDuoPairs(@PathVariable int week,
                                          @RequestHeader(value = "Authorization", required = false) String authorization) {
        adminAuthorizationService.requireAdmin(authorization);
        if (week < 1) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "La semana debe ser mayor que cero");
        }
        return duoMatchmakerService.generatePairsForWeek(week);
    }

    @PostMapping("/sync")
    public Map<String, String> syncNow(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        adminAuthorizationService.requireAdmin(authorization);
        List<Player> players = playerRepository.findAllByActiveTrue();
        for (Player p : players) {
            riotApiService.syncPlayerRank(p);
        }
        return Map.of("status", "ok", "syncedPlayers", String.valueOf(players.size()));
    }

    @GetMapping("/status")
    public ChallengeStatus getStatus() {
        WeekWindow week = currentWeek();
        LocalDate startDate = configuredStartDate();
        LocalDate today = LocalDate.now(challengeZone);
        LocalDate lastSyncDate = playerRepository.findAllByActiveTrue().stream()
                .map(Player::getLastSyncedAt)
                .filter(Objects::nonNull)
                .map(LocalDateTime::toLocalDate)
                .max(LocalDate::compareTo)
                .orElse(null);
        LocalDate endDate = startDate == null ? null : startDate.plusWeeks(durationWeeks);

        return new ChallengeStatus(
                startDate != null,
                startDate,
                endDate == null ? null : endDate.minusDays(1),
                durationWeeks,
                bountyBonusPoints,
                week.number(),
                week.start(),
                week.end().minusDays(1),
                lastSyncDate,
                minimumWeeklyGames,
                maximumDailyGames,
                challengePrize,
                endDate != null && !today.isBefore(endDate),
                challengeZone.getId()
        );
    }

    @GetMapping("/admin/verify")
    public Map<String, String> verifyAdmin(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        adminAuthorizationService.requireAdmin(authorization);
        return Map.of("status", "authenticated");
    }

    private WeekWindow currentWeek() {
        LocalDate today = LocalDate.now(challengeZone);
        LocalDate startDate = configuredStartDate();
        if (startDate == null) {
            LocalDate weekStart = today.with(DayOfWeek.MONDAY);
            return new WeekWindow(null, weekStart, weekStart.plusWeeks(1));
        }
        if (today.isBefore(startDate)) {
            return new WeekWindow(1, startDate, startDate.plusWeeks(1));
        }
        long weekNumber = java.time.temporal.ChronoUnit.DAYS.between(startDate, today) / 7 + 1;
        LocalDate weekStart = startDate.plusWeeks(weekNumber - 1);
        return new WeekWindow((int) weekNumber, weekStart, weekStart.plusWeeks(1));
    }

    private LocalDate configuredStartDate() {
        return challengeStartDate.isBlank() ? null : LocalDate.parse(challengeStartDate);
    }

    private PublicPlayer publicPlayer(Player player) {
        return new PublicPlayer(
                player.getId(), player.getRiotId(), player.getMainRole(),
                player.getCurrentTier(), player.getCurrentRank(), player.getCurrentLp());
    }

    private record WeekWindow(Integer number, LocalDate start, LocalDate end) {}

    public record PublicPlayer(
            Long id,
            String riotId,
            String mainRole,
            String tier,
            String rank,
            int currentLp
    ) {}

    public record DuoPairEntry(
            int weekNumber,
            PublicPlayer player1,
            PublicPlayer player2,
            int combinedLpGain,
            String drawId,
            Long drawSeed,
            OffsetDateTime drawnAt,
            String drawnBy
    ) {}

    public record LpHistoryEntry(LocalDate snapshotDate, String riotId, int netLpGain, int gamesPlayedToday) {}

    public record ChallengeStatus(
            boolean startDateConfigured,
            LocalDate startDate,
            LocalDate endDate,
            int durationWeeks,
            int bountyBonusPoints,
            Integer currentWeek,
            LocalDate weekStart,
            LocalDate weekEnd,
            LocalDate lastSyncDate,
            int minimumWeeklyGames,
            int maximumDailyGames,
            String prize,
            boolean finished,
            String timeZone
    ) {}

    public record LeaderboardEntry(
            Long id,
            String riotId,
            String mainRole,
            String tier,
            String rank,
            int currentLp,
            int netLpGain,
            boolean bountyTarget,
            int bountyBonus,
            int totalScore,
            long weeklyGames,
            boolean meetsWeeklyMinimum
    ) {}
}