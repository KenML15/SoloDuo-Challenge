package com.kenml.soloduo.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "duo_pairs")
public class DuoPair {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private int weekNumber;

    @ManyToOne
    @JoinColumn(name = "player1_id", nullable = false)
    private Player player1;

    @ManyToOne
    @JoinColumn(name = "player2_id") // Puede ser null si el grupo es impar
    private Player player2;

    private int combinedLpGain;

    @Column(length = 36)
    private String drawId;

    private Long drawSeed;
    private OffsetDateTime drawnAt;
    private String drawnBy;

    public DuoPair() {
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public int getWeekNumber() { return weekNumber; }
    public void setWeekNumber(int weekNumber) { this.weekNumber = weekNumber; }

    public Player getPlayer1() { return player1; }
    public void setPlayer1(Player player1) { this.player1 = player1; }

    public Player getPlayer2() { return player2; }
    public void setPlayer2(Player player2) { this.player2 = player2; }

    public int getCombinedLpGain() { return combinedLpGain; }
    public void setCombinedLpGain(int combinedLpGain) { this.combinedLpGain = combinedLpGain; }

    public String getDrawId() { return drawId; }
    public void setDrawId(String drawId) { this.drawId = drawId; }

    public Long getDrawSeed() { return drawSeed; }
    public void setDrawSeed(Long drawSeed) { this.drawSeed = drawSeed; }

    public OffsetDateTime getDrawnAt() { return drawnAt; }
    public void setDrawnAt(OffsetDateTime drawnAt) { this.drawnAt = drawnAt; }

    public String getDrawnBy() { return drawnBy; }
    public void setDrawnBy(String drawnBy) { this.drawnBy = drawnBy; }
}