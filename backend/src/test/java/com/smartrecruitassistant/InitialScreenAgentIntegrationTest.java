package com.smartrecruitassistant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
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
class InitialScreenAgentIntegrationTest {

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
        if (!userAccountRepository.existsByEmailIgnoreCase("screener@test.local")) {
            UserAccount user = new UserAccount();
            user.setFullName("Screen Recruiter");
            user.setEmail("screener@test.local");
            user.setPasswordHash(passwordEncoder.encode("Password123!"));
            user.setRole("RECRUITER");
            user.setActive(true);
            userAccountRepository.save(user);
        }
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "screener@test.local",
                                "password", "Password123!"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        token = objectMapper.readTree(login.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void typedInterviewEvaluatesAnswersAndUpdatesCandidate() throws Exception {
        MvcResult candidateResult = mockMvc.perform(post("/api/v1/candidates")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Nila Screen",
                                "email", "nila.screen@example.com",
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
                                "title", "Java Screen Role",
                                "description", "Java Spring Boot SQL role for typed initial screen",
                                "location", "Bengaluru",
                                "employmentType", "FULL_TIME",
                                "minExperience", 3,
                                "requiredSkills", List.of("Java", "Spring Boot", "SQL")
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long jobId = objectMapper.readTree(jobResult.getResponse().getContentAsString()).get("id").asLong();

        MvcResult applicationResult = mockMvc.perform(post("/api/v1/applications")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "candidateId", candidateId,
                                "jobId", jobId,
                                "source", "RECRUITER"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SCREENING"))
                .andReturn();
        long applicationId = objectMapper.readTree(applicationResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/v1/initial-screen/jobs/" + jobId + "/candidates")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].candidateId").value(candidateId))
                .andExpect(jsonPath("$[0].status").value("SCREENING"));

        MvcResult sessionResult = mockMvc.perform(post("/api/v1/initial-screen/sessions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "jobId", jobId,
                                "candidateId", candidateId
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questionCount").value(4))
                .andExpect(jsonPath("$.questions[0].prompt").isNotEmpty())
                .andReturn();
        JsonNode session = objectMapper.readTree(sessionResult.getResponse().getContentAsString());
        long sessionId = session.get("id").asLong();

        mockMvc.perform(post("/api/v1/initial-screen/sessions/" + sessionId + "/answers")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "questionIndex", 0,
                                "answer", "short"
                        ))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/initial-screen/sessions/" + sessionId + "/evaluate")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());

        String[] answers = {
                "I built a Java payment service for a recent project and delivered a stable API used by internal teams.",
                "I used Spring Boot with Java in production, implemented REST endpoints, and improved latency for users.",
                "I have 4 years of Java work. I owned a billing module and the result reduced manual processing by 30 percent.",
                "In the first 30 days of this Java Screen Role I would check the current SQL quality, users, and delivery risks."
        };
        for (int index = 0; index < answers.length; index++) {
            mockMvc.perform(post("/api/v1/initial-screen/sessions/" + sessionId + "/answers")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "questionIndex", index,
                                    "answer", answers[index]
                            ))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.questions[" + index + "].answer").value(answers[index]));
        }

        mockMvc.perform(post("/api/v1/initial-screen/sessions/" + sessionId + "/evaluate")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EVALUATED"))
                .andExpect(jsonPath("$.overallScore").isNumber())
                .andExpect(jsonPath("$.recommendation").isNotEmpty())
                .andExpect(jsonPath("$.candidateSummary").value(org.hamcrest.Matchers.containsString("Initial screen for Java Screen Role")));

        mockMvc.perform(get("/api/v1/candidates/" + candidateId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary").value(org.hamcrest.Matchers.containsString("Initial screen for Java Screen Role")));

        mockMvc.perform(get("/api/v1/initial-screen/candidates/" + candidateId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("EVALUATED"))
                .andExpect(jsonPath("$[0].questions[0].score").isNumber());

        mockMvc.perform(get("/api/v1/candidates/" + candidateId + "/insight")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.journey.interviews[0].roundName").value("INITIAL_SCREEN"))
                .andExpect(jsonPath("$.journey.interviews[0].status").value("COMPLETED"));

        mockMvc.perform(get("/api/v1/applications/" + applicationId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SCREENING"))
                .andExpect(jsonPath("$.decisionNotes").value(org.hamcrest.Matchers.containsString("initial screen")));
    }
}
