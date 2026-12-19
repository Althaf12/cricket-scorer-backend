package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.dto.PlayerDto;
import com.eternivity.cricketscorer.exception.BadRequestException;
import com.eternivity.cricketscorer.exception.ResourceNotFoundException;
import com.eternivity.cricketscorer.model.Player;
import com.eternivity.cricketscorer.repository.PlayerRepository;
import com.eternivity.cricketscorer.util.Constants;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class PlayerService {

    private final PlayerRepository players;

    public PlayerService(PlayerRepository players) {
        this.players = players;
    }

    @Transactional(readOnly = true)
    public List<PlayerDto.Response> list(String ownerId) {
        return players.findByOwnerIdAndDeletedFalseOrderByFullName(ownerId).stream().map(PlayerService::response).toList();
    }

    @Transactional(readOnly = true)
    public PlayerDto.Response get(String ownerId, UUID id) {
        return response(owned(ownerId, id));
    }

    public PlayerDto.Response create(String ownerId, PlayerDto.Request request, String clientRef) {
        Player player = new Player();
        player.setOwnerId(ownerId);
        player.setClientRef(clientRef);
        apply(ownerId, player, request);
        return response(players.saveAndFlush(player));
    }

    public PlayerDto.Response update(String ownerId, UUID id, PlayerDto.Request request) {
        Player player = owned(ownerId, id);
        apply(ownerId, player, request);
        return response(players.saveAndFlush(player));
    }

    public void delete(String ownerId, UUID id) {
        owned(ownerId, id).setDeleted(true);
    }

    Player owned(String ownerId, UUID id) {
        return players.findByOwnerIdAndIdAndDeletedFalse(ownerId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Player", "id", id));
    }

    private void apply(String ownerId, Player player, PlayerDto.Request r) {
        Constants.check(r.battingStyle(), Constants.VALID_BATTING_STYLES, "battingStyle");
        Constants.check(r.bowlingStyle(), Constants.VALID_BOWLING_STYLES, "bowlingStyle");
        Constants.check(r.primaryRole(), Constants.VALID_PRIMARY_ROLES, "primaryRole");
        String name = r.fullName().trim();
        players.findByOwnerIdAndFullNameIgnoreCaseAndDeletedFalse(ownerId, name).filter(p -> !p.getId().equals(player.getId()))
                .ifPresent(p -> { throw new BadRequestException("A player with this name already exists"); });
        player.setFullName(name);
        player.setDisplayName(r.displayName());
        player.setProfileImageUrl(r.profileImageUrl());
        player.setBattingStyle(r.battingStyle());
        player.setBowlingStyle(r.bowlingStyle());
        player.setPrimaryRole(r.primaryRole());
        player.setJerseyNumber(r.jerseyNumber());
        player.setDateOfBirth(r.dateOfBirth());
        player.setNotes(r.notes());
    }

    private static PlayerDto.Response response(Player p) {
        return new PlayerDto.Response(p.getId(), p.getFullName(), p.getDisplayName(), p.getProfileImageUrl(),
                p.getBattingStyle(), p.getBowlingStyle(), p.getPrimaryRole(), p.getJerseyNumber(), p.getDateOfBirth(),
                p.getNotes(), p.getCreatedAt());
    }
}
