package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.dto.TournamentDto;
import com.eternivity.cricketscorer.exception.BadRequestException;
import com.eternivity.cricketscorer.exception.ResourceNotFoundException;
import com.eternivity.cricketscorer.model.Tournament;
import com.eternivity.cricketscorer.repository.TournamentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class TournamentService {

    private final TournamentRepository tournamentRepository;

    public TournamentService(TournamentRepository tournamentRepository) {
        this.tournamentRepository = tournamentRepository;
    }

    public List<TournamentDto.Response> list(String ownerId) {
        return tournamentRepository.findByOwnerIdAndDeletedFalseOrderByCreatedAtDesc(ownerId).stream().map(this::toResponse).toList();
    }

    public TournamentDto.Response get(String ownerId, UUID id) {
        return toResponse(tournamentRepository.findByOwnerIdAndIdAndDeletedFalse(ownerId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Tournament", "id", id)));
    }

    @Transactional
    public TournamentDto.Response create(String ownerId, TournamentDto.Request request) {
        validate(request);
        if (tournamentRepository.existsByOwnerIdAndNameIgnoreCaseAndDeletedFalse(ownerId, request.getName().trim())) {
            throw new BadRequestException("A tournament with this name already exists");
        }
        Tournament tournament = new Tournament();
        tournament.setOwnerId(ownerId);
        apply(tournament, request);
        return toResponse(tournamentRepository.save(tournament));
    }

    @Transactional
    public TournamentDto.Response update(String ownerId, UUID id, TournamentDto.Request request) {
        validate(request);
        Tournament tournament = tournamentRepository.findByOwnerIdAndIdAndDeletedFalse(ownerId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Tournament", "id", id));
        apply(tournament, request);
        tournament.setUpdatedAt(LocalDateTime.now());
        return toResponse(tournamentRepository.save(tournament));
    }

    @Transactional
    public void delete(String ownerId, UUID id) {
        Tournament tournament = tournamentRepository.findByOwnerIdAndIdAndDeletedFalse(ownerId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Tournament", "id", id));
        tournament.setDeleted(true);
        tournament.setUpdatedAt(LocalDateTime.now());
        tournamentRepository.save(tournament);
    }

    private void validate(TournamentDto.Request request) {
        if (request == null || request.getName() == null || request.getName().isBlank()) {
            throw new BadRequestException("name is required");
        }
        if (request.getStartDate() != null && request.getEndDate() != null
                && request.getStartDate().isAfter(request.getEndDate())) {
            throw new BadRequestException("startDate cannot be after endDate");
        }
    }

    private void apply(Tournament tournament, TournamentDto.Request request) {
        tournament.setName(request.getName().trim());
        tournament.setDescription(request.getDescription());
        tournament.setLogoUrl(request.getLogoUrl());
        tournament.setStartDate(request.getStartDate());
        tournament.setEndDate(request.getEndDate());
        tournament.setVenue(request.getVenue());
        tournament.setFormat(request.getFormat());
        tournament.setStatus(request.getStatus() == null ? "PLANNED" : request.getStatus());
    }

    public TournamentDto.Response toResponse(Tournament tournament) {
        TournamentDto.Response response = new TournamentDto.Response();
        response.setId(tournament.getId());
        response.setOwnerId(tournament.getOwnerId());
        response.setName(tournament.getName());
        response.setDescription(tournament.getDescription());
        response.setLogoUrl(tournament.getLogoUrl());
        response.setStartDate(tournament.getStartDate());
        response.setEndDate(tournament.getEndDate());
        response.setVenue(tournament.getVenue());
        response.setFormat(tournament.getFormat());
        response.setStatus(tournament.getStatus());
        response.setCreatedAt(tournament.getCreatedAt());
        response.setUpdatedAt(tournament.getUpdatedAt());
        return response;
    }
}
