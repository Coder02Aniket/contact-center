package com.anike.contactcenter.routing.api;

import com.anike.contactcenter.routing.service.SkillQueryService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/skills")
public class SkillController {

    private final SkillQueryService skillQueryService;

    public SkillController(SkillQueryService skillQueryService) {
        this.skillQueryService = skillQueryService;
    }

    @GetMapping
    public List<SkillResponse> list() {
        return skillQueryService.list();
    }
}
