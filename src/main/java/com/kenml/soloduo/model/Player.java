package com.kenml.soloduo.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "players")
public class Player {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    @NotBlank
    @Pattern(regexp = "^[^#]+#[^#]+$", message = "El Riot ID debe tener formato Nombre#TAG")
    private String riotId; // Ej: Nombre#LAN

    @Column(unique = true)
    private String puuid; // ID único que devuelve la API de Riot

    private String mainRole; // Top, Jungle, Mid, ADC, Support

    // Foto del Día 1 (base para calcular LP totales ganados)
    private String initialTier; // IRON, BRONZE, SILVER, GOLD, PLATINUM, EMERALD, DIAMOND, MASTER...
    private String initialRank; // IV, III, II, I
    private int initialLp;
    private LocalDate challengeBaselineDate;

    // Estado actual (actualizado por la API de Riot)
    private String currentTier;
    private String currentRank;
    private int currentLp;

    // Recompensa semanal (+20 pts a quien termine por encima de este jugador)
    private boolean bountyTarget;

    // Control de rotación si son impares en DuoQ
    private boolean playedSoloLastWeek;

    private LocalDateTime lastSyncedAt;
    private LocalDate challengeFinalSyncDate;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(length = 120000)
    private String avatar;

    @Column(nullable = false, columnDefinition = "boolean default true")
    private boolean active = true;

    public Player() {
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getRiotId() { return riotId; }
    public void setRiotId(String riotId) { this.riotId = riotId; }

    public String getPuuid() { return puuid; }
    public void setPuuid(String puuid) { this.puuid = puuid; }

    public String getMainRole() { return mainRole; }
    public void setMainRole(String mainRole) { this.mainRole = mainRole; }

    public String getInitialTier() { return initialTier; }
    public void setInitialTier(String initialTier) { this.initialTier = initialTier; }

    public String getInitialRank() { return initialRank; }
    public void setInitialRank(String initialRank) { this.initialRank = initialRank; }

    public int getInitialLp() { return initialLp; }
    public void setInitialLp(int initialLp) { this.initialLp = initialLp; }

    public LocalDate getChallengeBaselineDate() { return challengeBaselineDate; }
    public void setChallengeBaselineDate(LocalDate challengeBaselineDate) { this.challengeBaselineDate = challengeBaselineDate; }

    public String getCurrentTier() { return currentTier; }
    public void setCurrentTier(String currentTier) { this.currentTier = currentTier; }

    public String getCurrentRank() { return currentRank; }
    public void setCurrentRank(String currentRank) { this.currentRank = currentRank; }

    public int getCurrentLp() { return currentLp; }
    public void setCurrentLp(int currentLp) { this.currentLp = currentLp; }

    public boolean isBountyTarget() { return bountyTarget; }
    public void setBountyTarget(boolean bountyTarget) { this.bountyTarget = bountyTarget; }

    public boolean isPlayedSoloLastWeek() { return playedSoloLastWeek; }
    public void setPlayedSoloLastWeek(boolean playedSoloLastWeek) { this.playedSoloLastWeek = playedSoloLastWeek; }

    public LocalDateTime getLastSyncedAt() { return lastSyncedAt; }
    public void setLastSyncedAt(LocalDateTime lastSyncedAt) { this.lastSyncedAt = lastSyncedAt; }

    public LocalDate getChallengeFinalSyncDate() { return challengeFinalSyncDate; }
    public void setChallengeFinalSyncDate(LocalDate challengeFinalSyncDate) { this.challengeFinalSyncDate = challengeFinalSyncDate; }

    public String getAvatar() { return avatar; }
    public void setAvatar(String avatar) { this.avatar = avatar; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public int getInitialAbsoluteLp() {
        return toAbsoluteLp(initialTier, initialRank, initialLp);
    }

    public int getCurrentAbsoluteLp() {
        return toAbsoluteLp(currentTier, currentRank, currentLp);
    }

    public int getNetLpGain() {
        return getCurrentAbsoluteLp() - getInitialAbsoluteLp();
    }

    public static int toAbsoluteLp(String tier, String rank, int lp) {
        if (tier == null) return lp;
        int tierBase = switch (tier.toUpperCase()) {
            case "IRON" -> 0;
            case "BRONZE" -> 400;
            case "SILVER" -> 800;
            case "GOLD" -> 1200;
            case "PLATINUM" -> 1600;
            case "EMERALD" -> 2000;
            case "DIAMOND" -> 2400;
            default -> 2800; // Master, Grandmaster, Challenger
        };
        int rankBase = 0;
        if (rank != null && tierBase < 2800) {
            rankBase = switch (rank.toUpperCase()) {
                case "III" -> 100;
                case "II" -> 200;
                case "I" -> 300;
                default -> 0; // IV
            };
        }
        return tierBase + rankBase + lp;
    }
}