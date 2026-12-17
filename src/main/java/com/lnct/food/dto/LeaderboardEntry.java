package com.lnct.food.dto;

/** One row of the leaderboard: who has handed over / collected the most servings. */
public record LeaderboardEntry(String name, Long servings, Long donations) {
}
