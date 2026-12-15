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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EmailAssistantIntegrationTest {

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
        if (!userAccountRepository.existsByEmailIgnoreCase("mailer@test.local")) {
            UserAccount user = new UserAccount();
            user.setFullName("Mail Recruiter");
            user.setEmail("mailer@test.local");
            user.setPasswordHash(passwordEncoder.encode("Password123!"));
            user.setRole("RECRUITER");
            user.setActive(true);
            userAccountRepository.save(user);
        }
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "mailer@test.local",
                                "password", "Password123!"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        token = objectMapper.readTree(login.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void screeningInviteIsCheckedAndSentOnce() throws Exception {
        MvcResult candidateResult = mockMvc.perform(post("/api/v1/candidates")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Asha Screening",
                                "email", "asha.screening@example.com",
                                "location", "Bengaluru",
                                "experienceYears", 4,
                                "skills", List.of("Java", "Spring Boot", "SQL"),
                                "consentToContact", true
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long candidateId = objectMapper.readTree(candidateResult.getResponse().getContentAsString()).get("id").asLong();

        MvcResult jobResult = mockMvc.perform(post("/api/v1/jobs")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Java Screening Role",
                                "description", "Java Spring Boot SQL role",
                                "location", "Bengaluru",
                                "employmentType", "FULL_TIME",
                                "minExperience", 3,
                                "requiredSkills", List.of("Java", "Spring Boot", "SQL")
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long jobId = objectMapper.readTree(jobResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/v1/applications")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "candidateId", candidateId,
                                "jobId", jobId,
                                "source", "RECRUITER"
                        ))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/email-assistant/jobs/" + jobId + "/check")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.readyCount").value(1));

        mockMvc.perform(post("/api/v1/email-assistant/jobs/" + jobId + "/send-screening")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sentCount").value(1))
                .andExpect(jsonPath("$.sent[0].recipient").value("asha.screening@example.com"))
                .andExpect(jsonPath("$.sent[0].deliveryChannel").value("LOCAL_OUTBOX"));

        mockMvc.perform(post("/api/v1/email-assistant/jobs/" + jobId + "/send-screening")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sentCount").value(0))
                .andExpect(jsonPath("$.alreadySentCount").value(1));
    }
}
