package com.kenml.soloduo.controller;

import com.kenml.soloduo.model.MatchRecord;
import com.kenml.soloduo.model.Player;
import com.kenml.soloduo.repository.MatchRecordRepository;
import com.kenml.soloduo.repository.PlayerRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/players")
public class PlayerProfileController {

    private final PlayerRepository playerRepository;
    private final MatchRecordRepository matchRepository;
    private final LocalDate challengeStartDate;
    private final LocalDate challengeEndDate;
    private final ZoneId challengeZone;

    public PlayerProfileController(PlayerRepository playerRepository,
                                   MatchRecordRepository matchRepository,
                                   @Value("${challenge.start-date:}") String challengeStartDate,
                                   @Value("${challenge.duration-weeks:6}") int durationWeeks,
                                   @Value("${challenge.time-zone:America/Mexico_City}") String challengeTimeZone) {
        this.playerRepository = playerRepository;
        this.matchRepository = matchRepository;
        this.challengeStartDate = challengeStartDate.isBlank() ? null : LocalDate.parse(challengeStartDate);
        this.challengeEndDate = this.challengeStartDate == null
                ? null : this.challengeStartDate.plusWeeks(durationWeeks);
        this.challengeZone = ZoneId.of(challengeTimeZone);
    }

    @GetMapping("/{playerId}/profile")
    public PlayerProfile getProfile(@PathVariable Long playerId) {
        Player player = playerRepository.findById(playerId)
                .filter(Player::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Participante no encontrado"));
        List<MatchRecord> challengeMatches = challengeStartDate == null
                ? List.of()
                : matchRepository.findByPlayerIdOrderByPlayedAtDesc(playerId).stream()
                        .filter(match -> "SOLO".equals(match.getQueueType()))
                        .filter(match -> {
                            LocalDate playedDate = match.getPlayedAt().atZone(challengeZone).toLocalDate();
                            return !playedDate.isBefore(challengeStartDate) && playedDate.isBefore(challengeEndDate);
                        })
                        .toList();

        int wins = (int) challengeMatches.stream().filter(MatchRecord::isVictory).count();
        int kills = challengeMatches.stream().mapToInt(MatchRecord::getKills).sum();
        int deaths = challengeMatches.stream().mapToInt(MatchRecord::getDeaths).sum();
        int assists = challengeMatches.stream().mapToInt(MatchRecord::getAssists).sum();
        double kda = deaths == 0 ? kills + assists : (double) (kills + assists) / deaths;

        Map<String, ChampionTotals> champions = new LinkedHashMap<>();
        for (MatchRecord match : challengeMatches) {
            String champion = match.getChampion() == null || match.getChampion().isBlank()
                    ? "Desconocido" : match.getChampion();
            ChampionTotals totals = champions.computeIfAbsent(champion, ignored -> new ChampionTotals());
            totals.games++;
            if (match.isVictory()) totals.wins++;
        }
        List<ChampionSummary> championStats = champions.entrySet().stream()
                .map(entry -> new ChampionSummary(
                        entry.getKey(),
                        entry.getValue().games,
                        entry.getValue().wins,
                        entry.getValue().games == 0 ? 0 : Math.round(entry.getValue().wins * 1000.0
                                / entry.getValue().games) / 10.0))
                .sorted(Comparator.comparingInt(ChampionSummary::games).reversed()
                        .thenComparing(ChampionSummary::champion))
                .limit(10)
                .toList();

        int maxWinStreak = 0;
        int winStreak = 0;
        List<MatchRecord> chronological = new ArrayList<>(challengeMatches);
        chronological.sort(Comparator.comparing(MatchRecord::getPlayedAt));
        for (MatchRecord match : chronological) {
            winStreak = match.isVictory() ? winStreak + 1 : 0;
            maxWinStreak = Math.max(maxWinStreak, winStreak);
        }
        List<Achievement> achievements = new ArrayList<>();
        if (wins > 0) achievements.add(new Achievement("primera-victoria", "Primera victoria", "Gana tu primera partida SoloQ."));
        if (maxWinStreak >= 3) achievements.add(new Achievement("racha-3", "Racha de 3", "Consigue 3 victorias seguidas."));
        if (maxWinStreak >= 6) achievements.add(new Achievement("racha-6", "Imparable", "Consigue 6 victorias seguidas."));
        if (challengeMatches.size() >= 10) achievements.add(new Achievement("10-partidas", "Constancia", "Completa 10 partidas SoloQ."));
        if (challengeMatches.size() >= 25) achievements.add(new Achievement("25-partidas", "Veterano", "Completa 25 partidas SoloQ."));
        if (challengeMatches.stream().anyMatch(match -> match.getPentaKills() > 0)) {
            achievements.add(new Achievement("pentakill", "Pentakill", "Consigue al menos un pentakill."));
        }

        return new PlayerProfile(
                player.getId(),
                player.getRiotId(),
                player.getMainRole(),
                player.getCurrentTier(),
                player.getCurrentRank(),
                player.getCurrentLp(),
                challengeMatches.size(),
                wins,
                challengeMatches.size() - wins,
                kda,
                kills,
                deaths,
                assists,
                maxWinStreak,
                championStats,
                achievements,
                challengeMatches.stream().limit(10).map(PlayerProfileController::toRecentMatch).toList());
    }

    private static RecentMatch toRecentMatch(MatchRecord match) {
        return new RecentMatch(
                match.getGameId(),
                match.getChampion(),
                match.isVictory(),
                match.getKills(),
                match.getDeaths(),
                match.getAssists(),
                match.getPlayedAt(),
                match.isCountsForPoints());
    }

    private static final class ChampionTotals {
        private int games;
        private int wins;
    }

    public record PlayerProfile(
            Long id,
            String riotId,
            String mainRole,
            String tier,
            String rank,
            int currentLp,
            int matches,
            int wins,
            int losses,
            double kda,
            int kills,
            int deaths,
            int assists,
            int bestWinStreak,
            List<ChampionSummary> champions,
            List<Achievement> achievements,
            List<RecentMatch> recentMatches
    ) {}

    public record ChampionSummary(String champion, int games, int wins, double winRate) {}
    public record Achievement(String id, String title, String description) {}
    public record RecentMatch(
            String gameId,
            String champion,
            boolean victory,
            int kills,
            int deaths,
            int assists,
            java.time.LocalDateTime playedAt,
            boolean countsForPoints
    ) {}
}
