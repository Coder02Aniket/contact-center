package com.anike.contactcenter.routing.api;

import com.anike.contactcenter.routing.domain.Skill;

/** The widget only needs names; ids are routing's concern. */
public record SkillResponse(String name) {

    public static SkillResponse from(Skill skill) {
        return new SkillResponse(skill.getName());
    }
}
