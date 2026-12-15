package com.smartrecruitassistant.service;

import com.smartrecruitassistant.entity.Skill;
import com.smartrecruitassistant.matching.SkillNormalizer;
import com.smartrecruitassistant.repository.SkillRepository;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SkillService {

    private final SkillRepository skillRepository;
    private final SkillNormalizer skillNormalizer;

    public SkillService(SkillRepository skillRepository, SkillNormalizer skillNormalizer) {
        this.skillRepository = skillRepository;
        this.skillNormalizer = skillNormalizer;
    }

    @Transactional
    public Set<Skill> resolveSkills(List<String> names) {
        Set<Skill> skills = new LinkedHashSet<>();
        for (String name : names) {
            String normalized = skillNormalizer.normalize(name);
            if (normalized.isBlank()) {
                continue;
            }
            Skill skill = skillRepository.findByNormalizedName(normalized).orElseGet(() -> {
                Skill created = new Skill();
                created.setName(skillNormalizer.displayName(name));
                created.setNormalizedName(normalized);
                return skillRepository.save(created);
            });
            skills.add(skill);
        }
        return skills;
    }

    public List<String> allSkillNames() {
        return skillRepository.findAll().stream().map(Skill::getName).sorted().toList();
    }
}
