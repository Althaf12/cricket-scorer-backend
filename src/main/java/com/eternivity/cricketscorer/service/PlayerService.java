package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.dto.PlayerDto;
import com.eternivity.cricketscorer.exception.BadRequestException;
import com.eternivity.cricketscorer.exception.ResourceNotFoundException;
import com.eternivity.cricketscorer.model.Player;
import com.eternivity.cricketscorer.repository.PlayerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class PlayerService {

    private final PlayerRepository playerRepository;

    public PlayerService(PlayerRepository playerRepository) {
        this.playerRepository = playerRepository;
    }

    public List<PlayerDto.Response> list(String ownerId) {
        return playerRepository.findByOwnerIdAndDeletedFalseOrderByFullName(ownerId).stream().map(this::toResponse).toList();
    }

    public PlayerDto.Response get(String ownerId, UUID id) {
        return toResponse(playerRepository.findByOwnerIdAndIdAndDeletedFalse(ownerId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Player", "id", id)));
    }

    @Transactional
    public PlayerDto.Response create(String ownerId, PlayerDto.Request request) {
        validate(request);
        if (playerRepository.existsByOwnerIdAndFullNameIgnoreCaseAndDeletedFalse(ownerId, request.getFullName().trim())) {
            throw new BadRequestException("A player with this name already exists");
        }
        Player player = new Player();
        player.setOwnerId(ownerId);
        apply(player, request);
        return toResponse(playerRepository.save(player));
    }

    @Transactional
    public PlayerDto.Response update(String ownerId, UUID id, PlayerDto.Request request) {
        validate(request);
        Player player = playerRepository.findByOwnerIdAndIdAndDeletedFalse(ownerId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Player", "id", id));
        apply(player, request);
        player.setUpdatedAt(LocalDateTime.now());
        return toResponse(playerRepository.save(player));
    }

    @Transactional
    public void delete(String ownerId, UUID id) {
        Player player = playerRepository.findByOwnerIdAndIdAndDeletedFalse(ownerId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Player", "id", id));
        player.setDeleted(true);
        player.setUpdatedAt(LocalDateTime.now());
        playerRepository.save(player);
    }

    private void validate(PlayerDto.Request request) {
        if (request == null || request.getFullName() == null || request.getFullName().isBlank()) {
            throw new BadRequestException("fullName is required");
        }
    }

    private void apply(Player player, PlayerDto.Request request) {
        player.setFullName(request.getFullName().trim());
        player.setDisplayName(request.getDisplayName());
        player.setProfileImageUrl(request.getProfileImageUrl());
        player.setBattingStyle(request.getBattingStyle());
        player.setBowlingStyle(request.getBowlingStyle());
        player.setPrimaryRole(request.getPrimaryRole());
        player.setJerseyNumber(request.getJerseyNumber());
        player.setDateOfBirth(request.getDateOfBirth());
        player.setNotes(request.getNotes());
    }

    public PlayerDto.Response toResponse(Player player) {
        PlayerDto.Response response = new PlayerDto.Response();
        response.setId(player.getId());
        response.setOwnerId(player.getOwnerId());
        response.setFullName(player.getFullName());
        response.setDisplayName(player.getDisplayName());
        response.setProfileImageUrl(player.getProfileImageUrl());
        response.setBattingStyle(player.getBattingStyle());
        response.setBowlingStyle(player.getBowlingStyle());
        response.setPrimaryRole(player.getPrimaryRole());
        response.setJerseyNumber(player.getJerseyNumber());
        response.setDateOfBirth(player.getDateOfBirth());
        response.setNotes(player.getNotes());
        response.setCreatedAt(player.getCreatedAt());
        response.setUpdatedAt(player.getUpdatedAt());
        return response;
    }
}
