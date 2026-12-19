package com.eternivity.cricketscorer.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public final class PlayerDto {

    private PlayerDto() {}

    public record Request(
            @NotBlank @Size(max = 100) String fullName,
            @Size(max = 100) String displayName,
            @Size(max = 500) @Pattern(regexp = "https?://.+") String profileImageUrl,
            String battingStyle,
            String bowlingStyle,
            String primaryRole,
            @Size(max = 10) String jerseyNumber,
            @Past LocalDate dateOfBirth,
            @Size(max = 1000) String notes) {}

    public record Response(UUID id, String fullName, String displayName, String profileImageUrl, String battingStyle,
                           String bowlingStyle, String primaryRole, String jerseyNumber, LocalDate dateOfBirth, String notes,
                           @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime createdAt) {}
}
