package com.kenml.soloduo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "matches")
public class MatchRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String matchId;

    private String gameId;

    @ManyToOne
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    private String queueType; // "SOLO" o "DUO"
    private String champion;
    private String role;
    private boolean victory;
    private int lpChange;
    private int kills;
    private int deaths;
    private int assists;
    private int wardsPlaced;
    private int pentaKills;
    private boolean countsForPoints = true; // false si excede el máximo de 5/día
    private LocalDateTime playedAt = LocalDateTime.now();

    public MatchRecord() {
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getMatchId() { return matchId; }
    public void setMatchId(String matchId) { this.matchId = matchId; }

    public String getGameId() { return gameId; }
    public void setGameId(String gameId) { this.gameId = gameId; }

    public Player getPlayer() { return player; }
    public void setPlayer(Player player) { this.player = player; }

    public String getQueueType() { return queueType; }
    public void setQueueType(String queueType) { this.queueType = queueType; }

    public String getChampion() { return champion; }
    public void setChampion(String champion) { this.champion = champion; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public boolean isVictory() { return victory; }
    public void setVictory(boolean victory) { this.victory = victory; }

    public int getLpChange() { return lpChange; }
    public void setLpChange(int lpChange) { this.lpChange = lpChange; }

    public int getKills() { return kills; }
    public void setKills(int kills) { this.kills = kills; }

    public int getDeaths() { return deaths; }
    public void setDeaths(int deaths) { this.deaths = deaths; }

    public int getAssists() { return assists; }
    public void setAssists(int assists) { this.assists = assists; }

    public int getWardsPlaced() { return wardsPlaced; }
    public void setWardsPlaced(int wardsPlaced) { this.wardsPlaced = wardsPlaced; }

    public int getPentaKills() { return pentaKills; }
    public void setPentaKills(int pentaKills) { this.pentaKills = pentaKills; }

    public boolean isCountsForPoints() { return countsForPoints; }
    public void setCountsForPoints(boolean countsForPoints) { this.countsForPoints = countsForPoints; }

    public LocalDateTime getPlayedAt() { return playedAt; }
    public void setPlayedAt(LocalDateTime playedAt) { this.playedAt = playedAt; }
}