package com.anike.contactcenter.routing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "skills")
public class Skill {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(nullable = false, length = 60)
    private String name;

    protected Skill() {
        // Required by JPA.
    }

    private Skill(UUID id, String name) {
        String trimmed = Objects.requireNonNull(name, "name").trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("skill name must not be blank");
        }
        this.id = Objects.requireNonNull(id, "id");
        this.name = trimmed;
    }

    public static Skill named(String name) {
        return new Skill(UUID.randomUUID(), name);
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Skill skill && id.equals(skill.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
