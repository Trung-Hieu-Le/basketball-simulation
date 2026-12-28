package com.basketballsim.repo;

/** The final score of one played game, as the statistics pages need it (JPQL constructor projection). */
public record ScoreLine(Long seasonId, Long homeId, Long awayId, Integer homeScore, Integer awayScore) {
}
