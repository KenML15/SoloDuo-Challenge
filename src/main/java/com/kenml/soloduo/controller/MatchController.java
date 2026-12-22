package com.kenml.soloduo.controller;

import com.kenml.soloduo.model.MatchRecord;
import com.kenml.soloduo.repository.MatchRecordRepository;
import com.kenml.soloduo.service.AdminAuthorizationService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.beans.factory.annotation.Value;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchRecordRepository matchRepository;
    private final AdminAuthorizationService adminAuthorizationService;
    private final LocalDate challengeStartDate;
    private final LocalDate challengeEndDate;
    private final ZoneId challengeZone;

    public MatchController(MatchRecordRepository matchRepository,
                           AdminAuthorizationService adminAuthorizationService,
                           @Value("${challenge.start-date:}") String challengeStartDate,
                           @Value("${challenge.duration-weeks:6}") int durationWeeks,
                           @Value("${challenge.time-zone:America/Mexico_City}") String challengeTimeZone) {
        this.matchRepository = matchRepository;
        this.adminAuthorizationService = adminAuthorizationService;
        this.challengeStartDate = challengeStartDate.isBlank() ? null : LocalDate.parse(challengeStartDate);
        this.challengeEndDate = this.challengeStartDate == null
                ? null : this.challengeStartDate.plusWeeks(durationWeeks);
        this.challengeZone = ZoneId.of(challengeTimeZone);
    }

    @GetMapping
    public List<MatchSummary> getAllMatches() {
        return matchRepository.findAllByOrderByPlayedAtDesc().stream()
                .filter(this::isInChallenge)
                .map(MatchController::toSummary)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MatchSummary addMatch(@RequestBody MatchRecord match,
                                 @RequestHeader(value = "Authorization", required = false) String authorization) {
        adminAuthorizationService.requireAdmin(authorization);
        return toSummary(matchRepository.save(match));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMatch(@PathVariable Long id,
                            @RequestHeader(value = "Authorization", required = false) String authorization) {
        adminAuthorizationService.requireAdmin(authorization);
        matchRepository.deleteById(id);
    }

    @GetMapping("/stats")
    public Map<String, Object> getStats() {
        List<MatchRecord> all = matchRepository.findAll().stream().filter(this::isInChallenge).toList();
        long wins = all.stream().filter(MatchRecord::isVictory).count();
        long validGames = all.stream().filter(MatchRecord::isCountsForPoints).count();
        long losses = all.size() - wins;
        double winrate = all.isEmpty() ? 0.0 : (wins * 100.0) / all.size();

        return Map.of(
                "totalMatches", all.size(),
                "validGames", validGames,
                "wins", wins,
                "losses", losses,
                "winrate", Math.round(winrate * 10.0) / 10.0);
    }

    private static MatchSummary toSummary(MatchRecord match) {
        return new MatchSummary(
                match.getId(),
                match.getGameId(),
                match.getPlayer() == null ? "—" : match.getPlayer().getRiotId(),
                match.getQueueType(),
                match.getChampion(),
                match.getRole(),
                match.isVictory(),
                match.getKills(),
                match.getDeaths(),
                match.getAssists(),
                match.isCountsForPoints(),
                match.getPlayedAt());
    }

    private boolean isInChallenge(MatchRecord match) {
        if (challengeStartDate == null) return false;
        LocalDate playedDate = match.getPlayedAt().atZone(challengeZone).toLocalDate();
        return !playedDate.isBefore(challengeStartDate) && playedDate.isBefore(challengeEndDate);
    }

    public record MatchSummary(
            Long id,
            String gameId,
            String riotId,
            String queueType,
            String champion,
            String role,
            boolean victory,
            int kills,
            int deaths,
            int assists,
            boolean countsForPoints,
            java.time.LocalDateTime playedAt
    ) {}
}
