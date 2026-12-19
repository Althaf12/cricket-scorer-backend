package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.dto.TeamDto;
import com.eternivity.cricketscorer.exception.BadRequestException;
import com.eternivity.cricketscorer.exception.ResourceNotFoundException;
import com.eternivity.cricketscorer.model.*;
import com.eternivity.cricketscorer.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class TeamService {

    private static final int MAX_ROSTER = 50;

    private final TeamRepository teams;
    private final TeamPlayerRepository rosters;
    private final PlayerRepository players;

    public TeamService(TeamRepository teams, TeamPlayerRepository rosters, PlayerRepository players) {
        this.teams = teams;
        this.rosters = rosters;
        this.players = players;
    }

    @Transactional(readOnly = true)
    public List<TeamDto.Response> list(String ownerId) {
        List<Team> owned = teams.findByOwnerIdAndDeletedFalseOrderByCreatedAtDesc(ownerId);
        Map<UUID, List<TeamPlayer>> members = rosters.findByTeam_IdIn(owned.stream().map(Team::getId).toList())
                .stream().collect(Collectors.groupingBy(m -> m.getTeam().getId()));
        return owned.stream().map(t -> response(t, members.getOrDefault(t.getId(), List.of()))).toList();
    }

    @Transactional(readOnly = true)
    public TeamDto.Response get(String ownerId, UUID id) {
        return response(owned(ownerId, id), rosters.findByTeam_IdIn(List.of(id)));
    }

    public TeamDto.Response create(String ownerId, TeamDto.Request request, String clientRef) {
        Team team = new Team();
        team.setOwnerId(ownerId);
        team.setClientRef(clientRef);
        apply(ownerId, team, request);
        return response(teams.saveAndFlush(team), List.of());
    }

    public TeamDto.Response update(String ownerId, UUID id, TeamDto.Request request) {
        Team team = owned(ownerId, id);
        apply(ownerId, team, request);
        teams.saveAndFlush(team);
        return get(ownerId, id);
    }

    /** Replaces the whole roster. */
    public TeamDto.Response setPlayers(String ownerId, UUID id, List<TeamDto.Member> members) {
        Team team = owned(ownerId, id);
        if (members.size() > MAX_ROSTER) throw new BadRequestException("A team can have at most " + MAX_ROSTER + " players");
        Set<UUID> ids = members.stream().map(TeamDto.Member::playerId).collect(Collectors.toSet());
        if (ids.size() != members.size()) throw new BadRequestException("A player can only be in a team once");
        if (members.stream().filter(TeamDto.Member::captain).count() > 1
                || members.stream().filter(TeamDto.Member::viceCaptain).count() > 1
                || members.stream().filter(TeamDto.Member::keeper).count() > 1) {
            throw new BadRequestException("Only one captain, vice-captain and wicketkeeper are allowed");
        }
        Map<UUID, Player> known = players.findByOwnerIdAndIdInAndDeletedFalse(ownerId, ids).stream()
                .collect(Collectors.toMap(Player::getId, Function.identity()));
        rosters.deleteAllInBatch(rosters.findByTeam_IdIn(List.of(id)));
        for (TeamDto.Member m : members) {
            Player player = known.get(m.playerId());
            if (player == null) throw new ResourceNotFoundException("Player", "id", m.playerId());
            TeamPlayer entry = new TeamPlayer();
            entry.setTeam(team);
            entry.setPlayer(player);
            entry.setRoleInTeam(role(m));
            rosters.save(entry);
        }
        rosters.flush();
        return get(ownerId, id);
    }

    public void delete(String ownerId, UUID id) {
        owned(ownerId, id).setDeleted(true);
    }

    private Team owned(String ownerId, UUID id) {
        return teams.findByOwnerIdAndIdAndDeletedFalse(ownerId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Team", "id", id));
    }

    private void apply(String ownerId, Team team, TeamDto.Request r) {
        String name = r.name().trim();
        teams.findByOwnerIdAndNameIgnoreCaseAndDeletedFalse(ownerId, name).filter(t -> !t.getId().equals(team.getId()))
                .ifPresent(t -> { throw new BadRequestException("A team with this name already exists"); });
        team.setName(name);
        team.setShortName(r.shortName());
        team.setDescription(r.description());
        team.setLogoUrl(r.logoUrl());
        team.setHomeGround(r.homeGround());
    }

    /** Stored in the 30 character role_in_team column, for example "C,WK". */
    private static String role(TeamDto.Member m) {
        List<String> roles = new ArrayList<>();
        if (m.captain()) roles.add("C");
        if (m.viceCaptain()) roles.add("VC");
        if (m.keeper()) roles.add("WK");
        return roles.isEmpty() ? null : String.join(",", roles);
    }

    private static TeamDto.Response response(Team t, List<TeamPlayer> members) {
        return new TeamDto.Response(t.getId(), t.getName(), t.getShortName(), t.getDescription(), t.getLogoUrl(),
                t.getHomeGround(), members.stream().filter(m -> !m.getPlayer().isDeleted()).map(m -> {
                    List<String> roles = m.getRoleInTeam() == null ? List.of() : List.of(m.getRoleInTeam().split(","));
                    return new TeamDto.Member(m.getPlayer().getId(), roles.contains("C"), roles.contains("VC"), roles.contains("WK"));
                }).toList(), t.getCreatedAt());
    }
}
