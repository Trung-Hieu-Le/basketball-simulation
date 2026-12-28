package com.basketballsim.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.util.LinkedHashSet;
import java.util.Set;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A group of teams that are rivals of each other. Intensity 1..10 scales the effect on the match engine.
 * The member set is LAZY: load it with the join-fetch queries in RivalryRepository (open-in-view is off).
 */
@Entity
@Table(name = "rivalries")
@Getter
@Setter
@NoArgsConstructor
public class Rivalry {

    public static final int INTENSITY_MIN = 1;
    public static final int INTENSITY_MAX = 10;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    private int intensity = 5;

    @Column(length = 255)
    private String description;

    @ManyToMany
    @JoinTable(name = "rivalry_teams",
            joinColumns = @JoinColumn(name = "rivalry_id"),
            inverseJoinColumns = @JoinColumn(name = "team_id"))
    private Set<Team> teams = new LinkedHashSet<>();
}
