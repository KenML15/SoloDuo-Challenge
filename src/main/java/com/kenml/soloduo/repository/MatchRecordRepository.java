package com.kenml.soloduo.repository;

import com.kenml.soloduo.model.MatchRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;

public interface MatchRecordRepository extends JpaRepository<MatchRecord, Long> {
    List<MatchRecord> findAllByOrderByPlayedAtDesc();
    List<MatchRecord> findByPlayerIdOrderByPlayedAtDesc(Long playerId);
    List<MatchRecord> findByPlayerIdAndQueueTypeAndCountsForPointsTrueAndPlayedAtBetweenOrderByPlayedAtAsc(
            Long playerId, String queueType, LocalDateTime start, LocalDateTime end);
    boolean existsByMatchId(String matchId);
    long countByPlayerIdAndPlayedAtBetween(Long playerId, LocalDateTime start, LocalDateTime end);
    long countByPlayerIdAndQueueTypeAndCountsForPointsTrueAndPlayedAtBetween(
            Long playerId, String queueType, LocalDateTime start, LocalDateTime end);
}