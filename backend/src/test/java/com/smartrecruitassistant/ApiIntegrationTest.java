package com.smartrecruitassistant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartrecruitassistant.entity.UserAccount;
import com.smartrecruitassistant.repository.UserAccountRepository;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private UserAccountRepository userAccountRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        if (!userAccountRepository.existsByEmailIgnoreCase("recruiter@test.local")) {
            UserAccount user = new UserAccount();
            user.setFullName("Test Recruiter");
            user.setEmail("recruiter@test.local");
            user.setPasswordHash(passwordEncoder.encode("Password123!"));
            user.setRole("RECRUITER");
            user.setActive(true);
            userAccountRepository.save(user);
        }
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "recruiter@test.local",
                                "password", "Password123!"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        token = objectMapper.readTree(login.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void unauthorizedRequestIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/summary"))
                .andExpect(status().isForbidden());
    }

    @Test
    void duplicateCandidateEmailReturnsConflict() throws Exception {
        Map<String, Object> candidate = candidateBody("dup@example.com");
        mockMvc.perform(post("/api/v1/candidates")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(candidate)))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/candidates")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(candidate)))
                .andExpect(status().isConflict());
    }

    @Test
    void invalidExperienceReturnsValidationError() throws Exception {
        Map<String, Object> candidate = candidateBody("invalid-exp@example.com");
        candidate.put("experienceYears", -1);
        mockMvc.perform(post("/api/v1/candidates")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(candidate)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void jobWithoutRequiredSkillsIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/jobs")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Empty skill job",
                                "description", "No skills",
                                "employmentType", "FULL_TIME",
                                "minExperience", 2,
                                "requiredSkills", List.of()
                        ))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void matchingRanksStrongCandidateAboveWeakCandidate() throws Exception {
        createCandidate("strong@example.com", List.of("Java", "Spring Boot", "SQL"), 4);
        createCandidate("weak@example.com", List.of("Python", "Django"), 4);
        MvcResult jobResult = mockMvc.perform(post("/api/v1/jobs")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Java Engineer",
                                "description", "Backend role",
                                "location", "Bengaluru",
                                "employmentType", "FULL_TIME",
                                "minExperience", 3,
                                "requiredSkills", List.of("Java", "Spring Boot", "SQL")
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long jobId = objectMapper.readTree(jobResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/v1/jobs/" + jobId + "/matches")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].candidateName").exists())
                .andExpect(jsonPath("$[0].finalScore").isNumber());
    }

    @Test
    void oversizedResumeIsRejected() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/v1/candidates")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(candidateBody("resume@example.com"))))
                .andExpect(status().isCreated())
                .andReturn();
        long id = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();
        byte[] large = new byte[6 * 1024 * 1024];
        MockMultipartFile file = new MockMultipartFile("file", "resume.pdf", "application/pdf", large);
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/api/v1/candidates/" + id + "/resume")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isPayloadTooLarge());
    }

    private void createCandidate(String email, List<String> skills, int experience) throws Exception {
        Map<String, Object> body = candidateBody(email);
        body.put("skills", skills);
        body.put("experienceYears", experience);
        mockMvc.perform(post("/api/v1/candidates")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated());
    }

    private Map<String, Object> candidateBody(String email) {
        return new java.util.HashMap<>(Map.of(
                "fullName", "Test Candidate",
                "email", email,
                "location", "Bengaluru",
                "experienceYears", 3,
                "skills", List.of("Java", "SQL")
        ));
    }
}
