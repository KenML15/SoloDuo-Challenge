package com.kenml.soloduo.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.HttpStatus;
import jakarta.validation.Valid;
import org.springframework.web.server.ResponseStatusException;

import com.kenml.soloduo.model.Player;
import com.kenml.soloduo.repository.PlayerRepository;
import com.kenml.soloduo.service.AdminAuthorizationService;

@RestController
@RequestMapping("/api/players")
public class PlayerController {

    private final PlayerRepository playerRepository;
    private final AdminAuthorizationService adminAuthorizationService;

    public PlayerController(PlayerRepository playerRepository, AdminAuthorizationService adminAuthorizationService) {
        this.playerRepository = playerRepository;
        this.adminAuthorizationService = adminAuthorizationService;
    }

    @GetMapping
    public List<PlayerSummary> getAllPlayers(
            @RequestParam(defaultValue = "false") boolean includeInactive,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        if (includeInactive) {
            adminAuthorizationService.requireAdmin(authorization);
        }
        List<Player> players = includeInactive
                ? playerRepository.findAllByOrderByIdAsc()
                : playerRepository.findAllByActiveTrue();
        return players.stream()
                .map(player -> new PlayerSummary(
                        player.getId(), player.getRiotId(), player.getMainRole(),
                        player.getCurrentTier(), player.getCurrentRank(), player.getCurrentLp(), player.isActive(), player.isBountyTarget()))
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlayerSummary createPlayer(@Valid @RequestBody Player player,
                                      @RequestHeader(value = "Authorization", required = false) String authorization) {
        adminAuthorizationService.requireAdmin(authorization);
        if (playerRepository.findByRiotId(player.getRiotId()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El Riot ID ya está registrado");
        }
        if (player.isBountyTarget() && playerRepository.findAllByActiveTrue().stream().anyMatch(Player::isBountyTarget)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un objetivo de recompensa activo");
        }
        Player savedPlayer = playerRepository.save(player);
        return new PlayerSummary(
                savedPlayer.getId(), savedPlayer.getRiotId(), savedPlayer.getMainRole(),
                savedPlayer.getCurrentTier(), savedPlayer.getCurrentRank(), savedPlayer.getCurrentLp(), savedPlayer.isActive(), savedPlayer.isBountyTarget());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivatePlayer(@PathVariable Long id,
                                 @RequestHeader(value = "Authorization", required = false) String authorization) {
        adminAuthorizationService.requireAdmin(authorization);
        Player player = playerRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Participante no encontrado"));
        player.setActive(false);
        playerRepository.save(player);
    }

    @PatchMapping("/{id}/active")
    public PlayerSummary setPlayerActive(@PathVariable Long id,
                                         @RequestBody PlayerStatusUpdate update,
                                         @RequestHeader(value = "Authorization", required = false) String authorization) {
        adminAuthorizationService.requireAdmin(authorization);
        Player player = playerRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Participante no encontrado"));
        if (update.active() && player.isBountyTarget()
                && playerRepository.findAllByActiveTrue().stream()
                .anyMatch(existing -> !existing.getId().equals(player.getId()) && existing.isBountyTarget())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un objetivo de recompensa activo");
        }
        player.setActive(update.active());
        Player savedPlayer = playerRepository.save(player);
        return new PlayerSummary(
                savedPlayer.getId(), savedPlayer.getRiotId(), savedPlayer.getMainRole(),
                savedPlayer.getCurrentTier(), savedPlayer.getCurrentRank(), savedPlayer.getCurrentLp(), savedPlayer.isActive(), savedPlayer.isBountyTarget());
    }

    @org.springframework.web.bind.annotation.PutMapping("/{id}/avatar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setAvatar(@PathVariable Long id, @RequestBody AvatarUpdate update,
                          @RequestHeader(value = "Authorization", required = false) String authorization) {
        adminAuthorizationService.requireAdmin(authorization);
        String image = update.image();
        if (image == null || image.length() > 100000
                || !image.matches("data:image/jpeg;base64,[A-Za-z0-9+/]+={0,2}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Imagen inválida");
        }
        Player player = find(id);
        player.setAvatar(image);
        playerRepository.save(player);
    }

    @GetMapping(value = "/{id}/avatar", produces = "image/jpeg")
    public byte[] getAvatar(@PathVariable Long id) {
        String image = find(id).getAvatar();
        if (image == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return java.util.Base64.getDecoder().decode(image.substring(image.indexOf(',') + 1));
    }

    @org.springframework.web.bind.annotation.PutMapping("/{id}/bounty")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setBounty(@PathVariable Long id,
                          @RequestHeader(value = "Authorization", required = false) String authorization) {
        adminAuthorizationService.requireAdmin(authorization);
        Player chosen = find(id);
        List<Player> players = playerRepository.findAllByOrderByIdAsc();
        players.forEach(p -> p.setBountyTarget(p.getId().equals(chosen.getId())));
        playerRepository.saveAll(players);
    }

    private Player find(Long id) {
        return playerRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Participante no encontrado"));
    }

    public record AvatarUpdate(String image) {}

    public record PlayerSummary(
            Long id,
            String riotId,
            String mainRole,
            String tier,
            String rank,
            int currentLp,
            boolean active,
            boolean bountyTarget
    ) {}

    public record PlayerStatusUpdate(boolean active) {}
}