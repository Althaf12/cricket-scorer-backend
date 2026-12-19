package com.eternivity.cricketscorer.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public final class TeamDto {

    private TeamDto() {}

    public record Request(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 20) String shortName,
            @Size(max = 500) String description,
            @Size(max = 500) @Pattern(regexp = "https?://.+") String logoUrl,
            @Size(max = 200) String homeGround) {}

    public record Response(UUID id, String name, String shortName, String description, String logoUrl, String homeGround,
                           List<Member> players,
                           @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime createdAt) {}

    /** One roster entry, used for both reading and writing. */
    public record Member(@NotNull UUID playerId, boolean captain, boolean viceCaptain, boolean keeper) {}
}
