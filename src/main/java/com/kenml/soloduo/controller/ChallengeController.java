package com.kenml.soloduo.controller;

import com.kenml.soloduo.model.DailyLpSnapshot;
import com.kenml.soloduo.model.DuoPair;
import com.kenml.soloduo.model.Player;
import com.kenml.soloduo.repository.DailyLpSnapshotRepository;
import com.kenml.soloduo.repository.DuoPairRepository;
import com.kenml.soloduo.repository.PlayerRepository;
import com.kenml.soloduo.service.DuoMatchmakerService;
import com.kenml.soloduo.service.RiotApiService;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/challenge")
@CrossOrigin(origins = "*")
public class ChallengeController {

    private final PlayerRepository playerRepository;
    private final DailyLpSnapshotRepository snapshotRepository;
    private final DuoPairRepository duoPairRepository;
    private final DuoMatchmakerService duoMatchmakerService;
    private final RiotApiService riotApiService;

    public ChallengeController(PlayerRepository playerRepository,
                               DailyLpSnapshotRepository snapshotRepository,
                               DuoPairRepository duoPairRepository,
                               DuoMatchmakerService duoMatchmakerService,
                               RiotApiService riotApiService) {
        this.playerRepository = playerRepository;
        this.snapshotRepository = snapshotRepository;
        this.duoPairRepository = duoPairRepository;
        this.duoMatchmakerService = duoMatchmakerService;
        this.riotApiService = riotApiService;
    }

    @GetMapping("/leaderboard")
    public List<LeaderboardEntry> getLeaderboard() {
        List<Player> players = playerRepository.findAll();

        Optional<Player> bountyTargetOpt = players.stream()
                .filter(Player::isBountyTarget)
                .findFirst();
        int bountyTargetLpGain = bountyTargetOpt.map(Player::getNetLpGain).orElse(Integer.MAX_VALUE);

        List<LeaderboardEntry> board = new ArrayList<>();
        for (Player p : players) {
            int netLp = p.getNetLpGain();
            int bountyBonus = (!p.isBountyTarget() && bountyTargetOpt.isPresent() && netLp > bountyTargetLpGain) ? 20 : 0;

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
                    netLp + bountyBonus
            ));
        }

        board.sort((a, b) -> Integer.compare(b.totalScore(), a.totalScore()));
        return board;
    }

    @GetMapping("/lp-history")
    public List<DailyLpSnapshot> getLpHistory() {
        return snapshotRepository.findAllByOrderBySnapshotDateAsc();
    }

    @GetMapping("/duo/{week}")
    public List<DuoPair> getDuoPairs(@PathVariable int week) {
        return duoPairRepository.findByWeekNumber(week);
    }

    @PostMapping("/duo/generate/{week}")
    public List<DuoPair> generateDuoPairs(@PathVariable int week) {
        return duoMatchmakerService.generatePairsForWeek(week);
    }

    @PostMapping("/sync")
    public Map<String, String> syncNow() {
        List<Player> players = playerRepository.findAll();
        for (Player p : players) {
            riotApiService.syncPlayerRank(p);
        }
        return Map.of("status", "ok", "syncedPlayers", String.valueOf(players.size()));
    }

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
            int totalScore
    ) {}
}