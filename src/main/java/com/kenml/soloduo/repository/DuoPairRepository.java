package com.kenml.soloduo.repository;

import com.kenml.soloduo.model.DuoPair;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface DuoPairRepository extends JpaRepository<DuoPair, Long> {
    List<DuoPair> findByWeekNumberOrderByIdAsc(int weekNumber);
    boolean existsByWeekNumber(int weekNumber);
}