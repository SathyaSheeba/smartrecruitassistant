package com.smartrecruitassistant.matching;

import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class SkillNormalizer {

    private static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry("js", "javascript"),
            Map.entry("spring", "spring boot"),
            Map.entry("springboot", "spring boot"),
            Map.entry("reactjs", "react"),
            Map.entry("nodejs", "node.js"),
            Map.entry("node", "node.js"),
            Map.entry("postgres", "postgresql"),
            Map.entry("k8s", "kubernetes")
    );

    public String normalize(String skill) {
        if (skill == null) {
            return "";
        }
        String cleaned = skill.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9.+# ]", " ").replaceAll("\\s+", " ").trim();
        return ALIASES.getOrDefault(cleaned, cleaned);
    }

    public String displayName(String skill) {
        String normalized = normalize(skill);
        if (normalized.isBlank()) {
            return skill;
        }
        return Character.toUpperCase(normalized.charAt(0)) + normalized.substring(1);
    }
}
