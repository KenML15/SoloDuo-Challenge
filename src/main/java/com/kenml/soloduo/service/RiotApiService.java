package com.kenml.soloduo.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.kenml.soloduo.model.DailyLpSnapshot;
import com.kenml.soloduo.model.MatchRecord;
import com.kenml.soloduo.model.Player;
import com.kenml.soloduo.repository.DailyLpSnapshotRepository;
import com.kenml.soloduo.repository.MatchRecordRepository;
import com.kenml.soloduo.repository.PlayerRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class RiotApiService {

    private final RestClient restClient;
    private final PlayerRepository playerRepository;
    private final DailyLpSnapshotRepository snapshotRepository;
    private final MatchRecordRepository matchRepository;
    private final ZoneId challengeZone;
    private final int maximumDailyGames;
    private final LocalDate challengeStartDate;
    private final int challengeDurationWeeks;

    @Value("${riot.api.key}")
    private String apiKey;

    @Value("${riot.api.platform}")
    private String platform;

    @Value("${riot.api.regional}")
    private String regional;

    public RiotApiService(PlayerRepository playerRepository,
                          DailyLpSnapshotRepository snapshotRepository,
                          MatchRecordRepository matchRepository,
                          @Value("${challenge.time-zone:America/Costa_Rica}") String challengeTimeZone,
                          @Value("${challenge.maximum-daily-games:5}") int maximumDailyGames,
                          @Value("${challenge.start-date:}") String challengeStartDate,
                          @Value("${challenge.duration-weeks:6}") int challengeDurationWeeks) {
        this.restClient = RestClient.builder().requestInterceptor((request, body, execution) -> {
            var response = execution.execute(request, body);
            for (int attempt = 0; attempt < 3 && response.getStatusCode().value() == 429; attempt++) {
                String wait = response.getHeaders().getFirst("Retry-After");
                response.close();
                try {
                    Thread.sleep(1000L * Math.min(120, wait == null ? 10 : Long.parseLong(wait)));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new java.io.IOException("Sincronización interrumpida", e);
                }
                response = execution.execute(request, body);
            }
            return response;
        }).build();
        this.playerRepository = playerRepository;
        this.snapshotRepository = snapshotRepository;
        this.matchRepository = matchRepository;
        this.challengeZone = ZoneId.of(challengeTimeZone);
        this.maximumDailyGames = maximumDailyGames;
        this.challengeStartDate = challengeStartDate.isBlank() ? null : LocalDate.parse(challengeStartDate);
        this.challengeDurationWeeks = challengeDurationWeeks;
    }

    public String fetchPuuid(String riotId) {
        String[] parts = riotId.split("#");
        if (parts.length != 2) {
            throw new IllegalArgumentException("Formato de Riot ID inválido. Usa Nombre#TAG");
        }
        String url = String.format(
                "https://%s.api.riotgames.com/riot/account/v1/accounts/by-riot-id/%s/%s",
                regional, parts[0], parts[1]);

        JsonNode response = restClient.get()
                .uri(url)
                .header("X-Riot-Token", apiKey)
                .retrieve()
                .body(JsonNode.class);

        return response != null && response.has("puuid") ? response.get("puuid").asText() : null;
    }

    public void syncPlayerRank(Player player) {
        LocalDate today = LocalDate.now(challengeZone);
        LocalDate challengeEndDate = challengeStartDate == null
                ? null : challengeStartDate.plusWeeks(challengeDurationWeeks);
        boolean finalSync = challengeEndDate != null && today.equals(challengeEndDate);
        if (challengeEndDate != null && today.isAfter(challengeEndDate)) return;
        if (finalSync && challengeEndDate.equals(player.getChallengeFinalSyncDate())) {
            return;
        }
        if (player.getPuuid() == null || player.getPuuid().isBlank()) {
            String puuid = fetchPuuid(player.getRiotId());
            if (puuid == null) return;
            player.setPuuid(puuid);
        }

        String leagueUrl = String.format(
                "https://%s.api.riotgames.com/lol/league/v4/entries/by-puuid/%s",
                platform, player.getPuuid());
        JsonNode entries = restClient.get()
                .uri(leagueUrl)
                .header("X-Riot-Token", apiKey)
                .retrieve()
                .body(JsonNode.class);

        if (entries == null || !entries.isArray()) return;
        for (JsonNode entry : entries) {
            if (!"RANKED_SOLO_5x5".equals(entry.path("queueType").asText())) continue;

            // Un reintento tardío del cierre no toma LP ganados después del reto
            boolean lateFinal = finalSync
                    && java.time.LocalTime.now(challengeZone).isAfter(java.time.LocalTime.of(0, 30));
            if (!lateFinal) {
                player.setCurrentTier(entry.path("tier").asText());
                player.setCurrentRank(entry.path("rank").asText());
                player.setCurrentLp(entry.path("leaguePoints").asInt());
            }
            player.setLastSyncedAt(LocalDateTime.now(challengeZone));

            boolean challengeActive = isChallengeActive(today);
            if ((challengeActive || finalSync)
                    && !challengeStartDate.equals(player.getChallengeBaselineDate())) {
                player.setInitialTier(player.getCurrentTier());
                player.setInitialRank(player.getCurrentRank());
                player.setInitialLp(player.getCurrentLp());
                player.setChallengeBaselineDate(challengeStartDate);
            }
            playerRepository.save(player);
            if (challengeActive || finalSync) {
                syncRecentSoloQueueMatches(player);
                saveDailySnapshot(player, finalSync ? challengeEndDate.minusDays(1) : today);
                if (finalSync) {
                    player.setChallengeFinalSyncDate(challengeEndDate);
                    playerRepository.save(player);
                }
            }
            break;
        }
    }

    private void syncRecentSoloQueueMatches(Player player) {
        Instant recentHistoryStart = Instant.now().minus(14, ChronoUnit.DAYS);
        long startTime = challengeStartDate == null
                ? recentHistoryStart.getEpochSecond()
                : Math.max(recentHistoryStart.getEpochSecond(),
                        challengeStartDate.atStartOfDay(challengeZone).toEpochSecond());
        String idsUrl = String.format(
                "https://%s.api.riotgames.com/lol/match/v5/matches/by-puuid/%s/ids?startTime=%d&count=100&queue=420",
                regional, player.getPuuid(), startTime);
        JsonNode ids = restClient.get()
                .uri(idsUrl)
                .header("X-Riot-Token", apiKey)
                .retrieve()
                .body(JsonNode.class);
        if (ids == null || !ids.isArray()) return;

        List<String> matchIds = new ArrayList<>();
        ids.forEach(id -> matchIds.add(id.asText()));
        Collections.reverse(matchIds);

        for (String matchId : matchIds) {
            String playerMatchKey = matchId + ":" + player.getId();
            if (matchRepository.existsByMatchId(playerMatchKey)) continue;
            JsonNode match = restClient.get()
                    .uri("https://" + regional + ".api.riotgames.com/lol/match/v5/matches/" + matchId)
                    .header("X-Riot-Token", apiKey)
                    .retrieve()
                    .body(JsonNode.class);
            saveSoloQueueMatch(player, matchId, playerMatchKey, match);
        }
    }

    private void saveSoloQueueMatch(Player player, String gameId, String playerMatchKey, JsonNode match) {
        if (match == null || !match.has("info")) return;
        JsonNode info = match.get("info");
        if (info.path("queueId").asInt() != 420) return;

        JsonNode participant = null;
        for (JsonNode candidate : info.path("participants")) {
            if (player.getPuuid().equals(candidate.path("puuid").asText())) {
                participant = candidate;
                break;
            }
        }
        if (participant == null) return;

        LocalDateTime playedAt = LocalDateTime.ofInstant(
                Instant.ofEpochMilli(info.path("gameCreation").asLong()), challengeZone);
        LocalDate gameDate = playedAt.toLocalDate();
        if (!isChallengeActive(gameDate)) return;
        LocalDateTime dayStart = gameDate.atStartOfDay();
        LocalDateTime dayEnd = gameDate.plusDays(1).atStartOfDay().minusNanos(1);
        long countedToday = matchRepository
                .countByPlayerIdAndQueueTypeAndCountsForPointsTrueAndPlayedAtBetween(
                        player.getId(), "SOLO", dayStart, dayEnd);

        MatchRecord record = new MatchRecord();
        record.setMatchId(playerMatchKey);
        record.setGameId(gameId);
        record.setPlayer(player);
        record.setQueueType("SOLO");
        record.setChampion(participant.path("championName").asText(""));
        record.setRole(participant.path("teamPosition").asText(""));
        record.setVictory(participant.path("win").asBoolean());
        record.setKills(participant.path("kills").asInt());
        record.setDeaths(participant.path("deaths").asInt());
        record.setAssists(participant.path("assists").asInt());
        record.setPentaKills(participant.path("pentaKills").asInt());
        record.setPlayedAt(playedAt);
        record.setCountsForPoints(countedToday < maximumDailyGames);
        matchRepository.save(record);
    }

    private void saveDailySnapshot(Player player, LocalDate snapshotDate) {
        DailyLpSnapshot snapshot = snapshotRepository
                .findByPlayerIdAndSnapshotDate(player.getId(), snapshotDate)
                .orElseGet(() -> {
                    DailyLpSnapshot newSnapshot = new DailyLpSnapshot();
                    newSnapshot.setPlayer(player);
                    newSnapshot.setSnapshotDate(snapshotDate);
                    return newSnapshot;
                });

        snapshot.setNetLpGain(player.getNetLpGain());
        snapshotRepository.save(snapshot);
    }

    private boolean isChallengeActive(LocalDate date) {
        return challengeStartDate != null
                && !date.isBefore(challengeStartDate)
                && date.isBefore(challengeStartDate.plusWeeks(challengeDurationWeeks));
    }
}
