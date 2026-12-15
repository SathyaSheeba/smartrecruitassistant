package com.smartrecruitassistant;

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
class AssistantHrOperationsTest {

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
        if (!userAccountRepository.existsByEmailIgnoreCase("hrdesk@test.local")) {
            UserAccount user = new UserAccount();
            user.setFullName("HR Desk");
            user.setEmail("hrdesk@test.local");
            user.setPasswordHash(passwordEncoder.encode("Password123!"));
            user.setRole("RECRUITER");
            user.setActive(true);
            userAccountRepository.save(user);
        }
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "hrdesk@test.local",
                                "password", "Password123!"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        token = objectMapper.readTree(login.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void assistantListsMatchLevelsAndSchedulesAfterConfirmation() throws Exception {
        MvcResult candidateResult = mockMvc.perform(post("/api/v1/candidates")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Priya Shah",
                                "email", "priya.hrdesk@example.com",
                                "location", "Bengaluru",
                                "experienceYears", 5,
                                "skills", List.of("Java", "Spring Boot", "SQL"),
                                "consentToContact", true
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long candidateId = objectMapper.readTree(candidateResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/v1/candidates")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Meera Nair",
                                "email", "meera.hrdesk@example.com",
                                "location", "Bengaluru",
                                "experienceYears", 3,
                                "skills", List.of("React", "JavaScript"),
                                "consentToContact", true
                        ))))
                .andExpect(status().isCreated());

        MvcResult jobResult = mockMvc.perform(post("/api/v1/jobs")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Java HR Role",
                                "description", "Java Spring Boot SQL role for assistant scheduling",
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

        mockMvc.perform(post("/api/v1/assistant/ask")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "question", "list candidates"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("match level")))
                .andExpect(jsonPath("$.items[0].subtitle").value(org.hamcrest.Matchers.containsString("STRONG")));

        mockMvc.perform(post("/api/v1/assistant/ask")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "question", "match level"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("Priya Shah")))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("Meera Nair")))
                .andExpect(jsonPath("$.items.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)));

        MvcResult prompt = mockMvc.perform(post("/api/v1/assistant/ask")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "question", "schedule the interview to Priya Shah for Java HR Role"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("Should I schedule")))
                .andExpect(jsonPath("$.options[0].type").value("SCHEDULE_INTERVIEW"))
                .andReturn();

        String promptAnswer = objectMapper.readTree(prompt.getResponse().getContentAsString()).get("answer").asText();

        mockMvc.perform(post("/api/v1/assistant/ask")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "question", "can you schedule?",
                                "history", List.of(
                                        Map.of("role", "user", "content", "schedule the interview to Priya Shah for Java HR Role"),
                                        Map.of("role", "assistant", "content", promptAnswer)
                                )
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intent").value("interview_scheduled"))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("Scheduled a technical interview for Priya Shah")));

        MvcResult scheduled = mockMvc.perform(post("/api/v1/assistant/ask")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "question", "schedule the interview to Priya Shah for Java HR Role"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intent").value("interview_exists"))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("already has a scheduled")))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("10:00")))
                .andReturn();

        String existsAnswer = objectMapper.readTree(scheduled.getResponse().getContentAsString()).get("answer").asText();

        mockMvc.perform(post("/api/v1/assistant/ask")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "question", "when",
                                "history", List.of(
                                        Map.of("role", "user", "content", "schedule the interview to Priya Shah for Java HR Role"),
                                        Map.of("role", "assistant", "content", existsAnswer)
                                )
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intent").value("interview_time"))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("Priya Shah")))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("10:00")))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("You want to reschedule"))));

        mockMvc.perform(post("/api/v1/assistant/ask")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("question", "help"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intent").value("help"))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("HR operations assistant")));

        mockMvc.perform(post("/api/v1/assistant/ask")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("question", "show follow-ups"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intent").value("list_follow_ups"));

        mockMvc.perform(post("/api/v1/assistant/ask")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("question", "How many interviews are scheduled?"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intent").value("interviews"))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("scheduled interviews")));

        mockMvc.perform(post("/api/v1/assistant/ask")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("question", "reschedule Priya Shah for Java HR Role"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intent").value("confirm_reschedule"));

        mockMvc.perform(post("/api/v1/assistant/ask")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("question", "search java candidates"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intent").value("search_candidates"))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("matching candidates")));

        mockMvc.perform(post("/api/v1/assistant/ask")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("question", "what is Priya Shah email"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intent").value("candidate_contact"))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("priya.hrdesk@example.com")));
    }
}
