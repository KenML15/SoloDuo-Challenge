package com.kenml.soloduo.controller;

import com.kenml.soloduo.model.MatchRecord;
import com.kenml.soloduo.repository.MatchRecordRepository;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/matches")
@CrossOrigin(origins = "*")
public class MatchController {

    private final MatchRecordRepository matchRepository;

    public MatchController(MatchRecordRepository matchRepository) {
        this.matchRepository = matchRepository;
    }

    @GetMapping
    public List<MatchRecord> getAllMatches() {
        return matchRepository.findAllByOrderByPlayedAtDesc();
    }

    @PostMapping
    public MatchRecord addMatch(@RequestBody MatchRecord match) {
        return matchRepository.save(match);
    }

    @DeleteMapping("/{id}")
    public void deleteMatch(@PathVariable Long id) {
        matchRepository.deleteById(id);
    }

    @GetMapping("/stats")
    public Map<String, Object> getStats() {
        List<MatchRecord> all = matchRepository.findAll();
        long wins = all.stream().filter(MatchRecord::isVictory).count();
        long losses = all.size() - wins;
        double winrate = all.isEmpty() ? 0.0 : (wins * 100.0) / all.size();

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalMatches", all.size());
        stats.put("wins", wins);
        stats.put("losses", losses);
        stats.put("winrate", Math.round(winrate * 10.0) / 10.0);
        return stats;
    }
}