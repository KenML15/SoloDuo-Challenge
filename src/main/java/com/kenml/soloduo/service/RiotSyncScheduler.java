package com.kenml.soloduo.service;

import com.kenml.soloduo.model.Player;
import com.kenml.soloduo.repository.PlayerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class RiotSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(RiotSyncScheduler.class);

    private final PlayerRepository playerRepository;
    private final RiotApiService riotApiService;

    public RiotSyncScheduler(PlayerRepository playerRepository, RiotApiService riotApiService) {
        this.playerRepository = playerRepository;
        this.riotApiService = riotApiService;
    }

    @Scheduled(cron = "0 */15 * * * *", zone = "${challenge.time-zone:America/Costa_Rica}")
    public void syncAllPlayers() {
        List<Player> players = playerRepository.findAllByActiveTrue();
        if (players.isEmpty()) return;

        log.info("Iniciando sincronización de LP para {} jugadores...", players.size());
        for (Player player : players) {
            try {
                riotApiService.syncPlayerRank(player);
            } catch (Exception e) {
                log.warn("No se pudo sincronizar a {}: {}", player.getRiotId(), e.getMessage());
            }
        }
    }
}