package com.kenml.soloduo.repository;

import com.kenml.soloduo.model.Player;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface PlayerRepository extends JpaRepository<Player, Long> {
    Optional<Player> findByRiotId(String riotId);
}