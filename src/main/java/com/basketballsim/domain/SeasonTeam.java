package com.basketballsim.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A team's place in a season: which conference and which division (1..3). */
@Entity
@Table(name = "season_teams")
@Getter
@Setter
@NoArgsConstructor
public class SeasonTeam {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "season_id")
    private Season season;

    @ManyToOne(optional = false)
    @JoinColumn(name = "team_id")
    private Team team;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Conference conference;

    @Column(nullable = false)
    private int division;

    public SeasonTeam(Season season, Team team, Conference conference, int division) {
        this.season = season;
        this.team = team;
        this.conference = conference;
        this.division = division;
    }
}
