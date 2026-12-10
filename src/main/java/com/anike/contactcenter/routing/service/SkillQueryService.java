package com.anike.contactcenter.routing.service;

import com.anike.contactcenter.routing.api.SkillResponse;
import com.anike.contactcenter.routing.repository.SkillRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read side of the skill catalog. The widget offers the names that exist so a customer
 * cannot type a skill no agent has, which would create a chat that never matches.
 */
@Service
public class SkillQueryService {

    private final SkillRepository skillRepository;

    public SkillQueryService(SkillRepository skillRepository) {
        this.skillRepository = skillRepository;
    }

    @Transactional(readOnly = true)
    public List<SkillResponse> list() {
        return skillRepository.findAllByOrderByNameAsc().stream().map(SkillResponse::from).toList();
    }
}
