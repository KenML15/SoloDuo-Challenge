package com.kenml.soloduo.service;

import com.kenml.soloduo.model.DuoPair;
import com.kenml.soloduo.model.Player;
import com.kenml.soloduo.repository.DuoPairRepository;
import com.kenml.soloduo.repository.PlayerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class DuoMatchmakerService {

    private final PlayerRepository playerRepository;
    private final DuoPairRepository duoPairRepository;

    public DuoMatchmakerService(PlayerRepository playerRepository, DuoPairRepository duoPairRepository) {
        this.playerRepository = playerRepository;
        this.duoPairRepository = duoPairRepository;
    }

    @Transactional
    public List<DuoPair> generatePairsForWeek(int weekNumber) {
        duoPairRepository.deleteByWeekNumber(weekNumber);

        List<Player> players = new ArrayList<>(playerRepository.findAll());
        Collections.shuffle(players);

        List<DuoPair> result = new ArrayList<>();
        Player soloPlayer = null;

        // Si son impares, prioriza a alguien que NO haya jugado solo la semana pasada
        if (players.size() % 2 != 0) {
            for (int i = 0; i < players.size(); i++) {
                if (!players.get(i).isPlayedSoloLastWeek()) {
                    soloPlayer = players.remove(i);
                    break;
                }
            }
            if (soloPlayer == null) {
                soloPlayer = players.remove(0);
            }
        }

        // Resetea la bandera de solo a todos
        for (Player p : playerRepository.findAll()) {
            p.setPlayedSoloLastWeek(false);
            playerRepository.save(p);
        }

        // Empareja cuidando compatibilidad de rango
        List<Player> remaining = new ArrayList<>(players);
        while (remaining.size() >= 2) {
            Player p1 = remaining.remove(0);
            Player partner = null;

            for (int i = 0; i < remaining.size(); i++) {
                if (canDuo(p1, remaining.get(i))) {
                    partner = remaining.remove(i);
                    break;
                }
            }

            // Si no hubo pareja estrictamente compatible, toma la más cercana en rango
            if (partner == null && !remaining.isEmpty()) {
                remaining.sort(Comparator.comparingInt(p -> Math.abs(p.getCurrentAbsoluteLp() - p1.getCurrentAbsoluteLp())));
                partner = remaining.remove(0);
            }

            DuoPair pair = new DuoPair();
            pair.setWeekNumber(weekNumber);
            pair.setPlayer1(p1);
            pair.setPlayer2(partner);
            pair.setCombinedLpGain(p1.getNetLpGain() + (partner != null ? partner.getNetLpGain() : 0));
            result.add(duoPairRepository.save(pair));
        }

        // Guarda al jugador impar si hubo
        if (soloPlayer != null) {
            soloPlayer.setPlayedSoloLastWeek(true);
            playerRepository.save(soloPlayer);

            DuoPair soloEntry = new DuoPair();
            soloEntry.setWeekNumber(weekNumber);
            soloEntry.setPlayer1(soloPlayer);
            soloEntry.setPlayer2(null);
            soloEntry.setCombinedLpGain(soloPlayer.getNetLpGain());
            result.add(duoPairRepository.save(soloEntry));
        }

        return result;
    }

    private boolean canDuo(Player a, Player b) {
        int tierA = tierIndex(a.getCurrentTier());
        int tierB = tierIndex(b.getCurrentTier());
        // Regla general: Bronce (1) no puede con Oro (3), Plata (2) puede con ambos (diferencia <= 1)
        return Math.abs(tierA - tierB) <= 1;
    }

    private int tierIndex(String tier) {
        if (tier == null) return 2; // Asume Plata por defecto si aún no hay rango
        return switch (tier.toUpperCase()) {
            case "IRON" -> 0;
            case "BRONZE" -> 1;
            case "SILVER" -> 2;
            case "GOLD" -> 3;
            case "PLATINUM" -> 4;
            case "EMERALD" -> 5;
            case "DIAMOND" -> 6;
            default -> 7;
        };
    }
}