package com.kenml.soloduo.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(
    name = "daily_lp_snapshots",
    uniqueConstraints = @UniqueConstraint(columnNames = {"player_id", "snapshotDate"})
)
public class DailyLpSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    private LocalDate snapshotDate;
    private int netLpGain; // LP totales ganados desde el Día 1
    private int gamesPlayedToday;

    public DailyLpSnapshot() {
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Player getPlayer() { return player; }
    public void setPlayer(Player player) { this.player = player; }

    public LocalDate getSnapshotDate() { return snapshotDate; }
    public void setSnapshotDate(LocalDate snapshotDate) { this.snapshotDate = snapshotDate; }

    public int getNetLpGain() { return netLpGain; }
    public void setNetLpGain(int netLpGain) { this.netLpGain = netLpGain; }

    public int getGamesPlayedToday() { return gamesPlayedToday; }
    public void setGamesPlayedToday(int gamesPlayedToday) { this.gamesPlayedToday = gamesPlayedToday; }
}