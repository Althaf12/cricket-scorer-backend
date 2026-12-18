package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.dto.TeamDto;
import com.eternivity.cricketscorer.exception.BadRequestException;
import com.eternivity.cricketscorer.exception.ResourceNotFoundException;
import com.eternivity.cricketscorer.model.Team;
import com.eternivity.cricketscorer.repository.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class TeamService {

    private final TeamRepository teamRepository;

    public TeamService(TeamRepository teamRepository) {
        this.teamRepository = teamRepository;
    }

    public List<TeamDto.Response> list(String ownerId) {
        return teamRepository.findByOwnerIdAndDeletedFalseOrderByCreatedAtDesc(ownerId).stream().map(this::toResponse).toList();
    }

    public TeamDto.Response get(String ownerId, UUID id) {
        return toResponse(teamRepository.findByOwnerIdAndIdAndDeletedFalse(ownerId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Team", "id", id)));
    }

    @Transactional
    public TeamDto.Response create(String ownerId, TeamDto.Request request) {
        validate(request);
        if (teamRepository.existsByOwnerIdAndNameIgnoreCaseAndDeletedFalse(ownerId, request.getName().trim())) {
            throw new BadRequestException("A team with this name already exists");
        }
        Team team = new Team();
        team.setOwnerId(ownerId);
        team.setName(request.getName().trim());
        team.setShortName(request.getShortName());
        team.setDescription(request.getDescription());
        team.setLogoUrl(request.getLogoUrl());
        team.setHomeGround(request.getHomeGround());
        return toResponse(teamRepository.save(team));
    }

    @Transactional
    public TeamDto.Response update(String ownerId, UUID id, TeamDto.Request request) {
        validate(request);
        Team team = teamRepository.findByOwnerIdAndIdAndDeletedFalse(ownerId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Team", "id", id));
        team.setName(request.getName().trim());
        team.setShortName(request.getShortName());
        team.setDescription(request.getDescription());
        team.setLogoUrl(request.getLogoUrl());
        team.setHomeGround(request.getHomeGround());
        team.setUpdatedAt(LocalDateTime.now());
        return toResponse(teamRepository.save(team));
    }

    @Transactional
    public void delete(String ownerId, UUID id) {
        Team team = teamRepository.findByOwnerIdAndIdAndDeletedFalse(ownerId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Team", "id", id));
        team.setDeleted(true);
        team.setUpdatedAt(LocalDateTime.now());
        teamRepository.save(team);
    }

    private void validate(TeamDto.Request request) {
        if (request == null || request.getName() == null || request.getName().isBlank()) {
            throw new BadRequestException("name is required");
        }
    }

    public TeamDto.Response toResponse(Team team) {
        TeamDto.Response response = new TeamDto.Response();
        response.setId(team.getId());
        response.setOwnerId(team.getOwnerId());
        response.setName(team.getName());
        response.setShortName(team.getShortName());
        response.setDescription(team.getDescription());
        response.setLogoUrl(team.getLogoUrl());
        response.setHomeGround(team.getHomeGround());
        response.setCreatedAt(team.getCreatedAt());
        response.setUpdatedAt(team.getUpdatedAt());
        return response;
    }
}
