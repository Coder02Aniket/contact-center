package com.anike.contactcenter.routing.repository;

import com.anike.contactcenter.routing.domain.Skill;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SkillRepository extends JpaRepository<Skill, UUID> {

    List<Skill> findAllByOrderByNameAsc();

    /**
     * Case-insensitive lookup that can still use the lower(name) unique index,
     * unlike the derived IgnoreCase query which lower-cases the parameter only.
     */
    @Query("select s from Skill s where lower(s.name) = lower(:name)")
    Optional<Skill> findByNameIgnoreCase(@Param("name") String name);

    /**
     * Race-safe skill creation. A plain save would fail on the case-insensitive unique
     * index when two supervisors provision the same new skill at the same time.
     */
    @Modifying
    @Query(value = "insert into skills (id, name) values (:id, :name) on conflict do nothing", nativeQuery = true)
    void insertIfAbsent(@Param("id") UUID id, @Param("name") String name);
}
