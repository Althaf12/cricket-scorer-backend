package com.eternivity.cricketscorer.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class ScorecardDto {
    private int runs;
    private int wickets;
    private int legalBalls;
    private double overs;
    private int extras;
    private List<DeliveryDto.Response> recentDeliveries = new ArrayList<>();
}
