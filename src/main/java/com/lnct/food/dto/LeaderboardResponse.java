package com.lnct.food.dto;

import java.util.List;

public record LeaderboardResponse(List<LeaderboardEntry> topDonors, List<LeaderboardEntry> topNgos) {
}
