package com.kenml.soloduo.repository;

import com.kenml.soloduo.model.DailyLpSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DailyLpSnapshotRepository extends JpaRepository<DailyLpSnapshot, Long> {
    Optional<DailyLpSnapshot> findByPlayerIdAndSnapshotDate(Long playerId, LocalDate date);
    List<DailyLpSnapshot> findByPlayerIdOrderBySnapshotDateAsc(Long playerId);
    List<DailyLpSnapshot> findAllByOrderBySnapshotDateAsc();
}