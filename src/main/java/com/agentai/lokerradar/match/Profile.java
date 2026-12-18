package com.agentai.lokerradar.match;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "profile")
public class Profile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private int version;

    @Column(nullable = false)
    private String headline;

    private String summary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<String> skills;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "preferred_locations", nullable = false)
    private List<String> preferredLocations;

    @Column(name = "remote_ok", nullable = false)
    private boolean remoteOk;

    @Column(name = "min_salary")
    private Long minSalary;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Profile() {
        // for JPA
    }

    public static Profile of(ProfileProperties properties, Instant updatedAt) {
        return of(properties, null, 1, updatedAt);
    }

    public static Profile of(ProfileProperties properties, String summary, int version, Instant updatedAt) {
        Profile profile = new Profile();
        profile.version = version;
        profile.headline = properties.headline();
        profile.summary = summary;
        profile.skills = properties.skills();
        profile.preferredLocations = properties.preferredLocations();
        profile.remoteOk = properties.remoteOk();
        profile.minSalary = properties.minSalary();
        profile.updatedAt = updatedAt;
        return profile;
    }

    public Long id() {
        return id;
    }

    public int version() {
        return version;
    }

    public String headline() {
        return headline;
    }

    public String summary() {
        return summary;
    }

    public List<String> skills() {
        return skills;
    }

    public List<String> preferredLocations() {
        return preferredLocations;
    }

    public boolean remoteOk() {
        return remoteOk;
    }

    public Long minSalary() {
        return minSalary;
    }

    public Instant updatedAt() {
        return updatedAt;
    }
}
