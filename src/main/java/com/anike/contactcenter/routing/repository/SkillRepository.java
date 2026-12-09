package com.anike.contactcenter.routing.repository;

import com.anike.contactcenter.routing.domain.Skill;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SkillRepository extends JpaRepository<Skill, UUID> {

    /**
     * Case-insensitive lookup that can still use the lower(name) unique index,
     * unlike the derived IgnoreCase query which lower-cases the parameter only.
     */
    @Query("select s from Skill s where lower(s.name) = lower(:name)")
    Optional<Skill> findByNameIgnoreCase(@Param("name") String name);
}
