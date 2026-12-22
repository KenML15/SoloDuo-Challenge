package com.kenml.soloduo.repository;

import com.kenml.soloduo.model.Player;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.List;

public interface PlayerRepository extends JpaRepository<Player, Long> {
    Optional<Player> findByRiotId(String riotId);
    List<Player> findAllByActiveTrue();
    List<Player> findAllByOrderByIdAsc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Player p where p.active = true order by p.id")
    List<Player> findAllActiveForUpdate();
}