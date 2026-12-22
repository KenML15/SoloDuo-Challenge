package com.kenml.soloduo.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.kenml.soloduo.model.DailyLpSnapshot;
import com.kenml.soloduo.model.Player;
import com.kenml.soloduo.repository.DailyLpSnapshotRepository;
import com.kenml.soloduo.repository.PlayerRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;

@Service
public class RiotApiService {

    private final RestClient restClient;
    private final PlayerRepository playerRepository;
    private final DailyLpSnapshotRepository snapshotRepository;

    @Value("${riot.api.key}")
    private String apiKey;

    @Value("${riot.api.platform}")
    private String platform;

    @Value("${riot.api.regional}")
    private String regional;

    public RiotApiService(PlayerRepository playerRepository,
                          DailyLpSnapshotRepository snapshotRepository) {
        this.restClient = RestClient.create();
        this.playerRepository = playerRepository;
        this.snapshotRepository = snapshotRepository;
    }

    /**
     * Obtiene el PUUID usando gameName#tagLine (ej: "Cachi#LAN")
     */
    public String fetchPuuid(String riotId) {
        String[] parts = riotId.split("#");
        if (parts.length != 2) {
            throw new IllegalArgumentException("Formato de Riot ID inválido. Usa Nombre#TAG");
        }
        String url = String.format(
            "https://%s.api.riotgames.com/riot/account/v1/accounts/by-riot-id/%s/%s",
            regional, parts[0], parts[1]
        );

        JsonNode response = restClient.get()
                .uri(url)
                .header("X-Riot-Token", apiKey)
                .retrieve()
                .body(JsonNode.class);

        return response != null && response.has("puuid") ? response.get("puuid").asText() : null;
    }

    /**
     * Actualiza el rango/LP de un jugador en Solo/Duo y guarda su snapshot diario
     */
    public void syncPlayerRank(Player player) {
        if (player.getPuuid() == null || player.getPuuid().isBlank()) {
            String puuid = fetchPuuid(player.getRiotId());
            if (puuid == null) return;
            player.setPuuid(puuid);
        }

        // 1. Obtener entradas de liga directamente por PUUID
        String leagueUrl = String.format(
            "https://%s.api.riotgames.com/lol/league/v4/entries/by-puuid/%s",
            platform, player.getPuuid()
        );

        JsonNode entries = restClient.get()
                .uri(leagueUrl)
                .header("X-Riot-Token", apiKey)
                .retrieve()
                .body(JsonNode.class);

        if (entries != null && entries.isArray()) {
            for (JsonNode entry : entries) {
                if ("RANKED_SOLO_5x5".equals(entry.get("queueType").asText())) {
                    String tier = entry.get("tier").asText();
                    String rank = entry.get("rank").asText();
                    int lp = entry.get("leaguePoints").asInt();

                    player.setCurrentTier(tier);
                    player.setCurrentRank(rank);
                    player.setCurrentLp(lp);

                    // Si es el primer registro del jugador (Día 1), fija su base inicial
                    if (player.getInitialTier() == null) {
                        player.setInitialTier(tier);
                        player.setInitialRank(rank);
                        player.setInitialLp(lp);
                    }
                    playerRepository.save(player);
                    saveDailySnapshot(player);
                    break;
                }
            }
        }
    }

    private void saveDailySnapshot(Player player) {
        LocalDate today = LocalDate.now();
        DailyLpSnapshot snapshot = snapshotRepository
                .findByPlayerIdAndSnapshotDate(player.getId(), today)
                .orElseGet(() -> {
                    DailyLpSnapshot s = new DailyLpSnapshot();
                    s.setPlayer(player);
                    s.setSnapshotDate(today);
                    return s;
                });

        snapshot.setNetLpGain(player.getNetLpGain());
        snapshotRepository.save(snapshot);
    }
}