package com.smartrecruitassistant.service;

import com.smartrecruitassistant.entity.Application;
import com.smartrecruitassistant.entity.Candidate;
import com.smartrecruitassistant.entity.FollowUp;
import com.smartrecruitassistant.entity.Interview;
import com.smartrecruitassistant.entity.JobOpening;
import com.smartrecruitassistant.entity.JobSkill;
import com.smartrecruitassistant.entity.Skill;
import com.smartrecruitassistant.entity.UserAccount;
import com.smartrecruitassistant.repository.ApplicationRepository;
import com.smartrecruitassistant.repository.CandidateRepository;
import com.smartrecruitassistant.repository.FollowUpRepository;
import com.smartrecruitassistant.repository.InterviewRepository;
import com.smartrecruitassistant.repository.JobOpeningRepository;
import com.smartrecruitassistant.repository.UserAccountRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("!test")
public class DemoDataSeeder implements CommandLineRunner {

    private final UserAccountRepository userAccountRepository;
    private final CandidateRepository candidateRepository;
    private final JobOpeningRepository jobOpeningRepository;
    private final ApplicationRepository applicationRepository;
    private final InterviewRepository interviewRepository;
    private final FollowUpRepository followUpRepository;
    private final SkillService skillService;
    private final ActivityService activityService;
    private final PasswordEncoder passwordEncoder;
    private final com.smartrecruitassistant.repository.ApplicationStatusHistoryRepository historyRepository;

    public DemoDataSeeder(
            UserAccountRepository userAccountRepository,
            CandidateRepository candidateRepository,
            JobOpeningRepository jobOpeningRepository,
            ApplicationRepository applicationRepository,
            InterviewRepository interviewRepository,
            FollowUpRepository followUpRepository,
            SkillService skillService,
            ActivityService activityService,
            PasswordEncoder passwordEncoder,
            com.smartrecruitassistant.repository.ApplicationStatusHistoryRepository historyRepository
    ) {
        this.userAccountRepository = userAccountRepository;
        this.candidateRepository = candidateRepository;
        this.jobOpeningRepository = jobOpeningRepository;
        this.applicationRepository = applicationRepository;
        this.interviewRepository = interviewRepository;
        this.followUpRepository = followUpRepository;
        this.skillService = skillService;
        this.activityService = activityService;
        this.passwordEncoder = passwordEncoder;
        this.historyRepository = historyRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userAccountRepository.count() > 0) {
            backfillJourney();
            return;
        }
        UserAccount recruiter = user("Alea Rahman", "alea@smartrecruit.local", "RECRUITER");
        user("Admin User", "admin@smartrecruit.local", "ADMIN");

        JobOpening javaJob = job(recruiter, "Frontend Developer",
                "Build recruiter dashboards with React, JavaScript and REST APIs.",
                "Bengaluru", "FULL_TIME", "2.0", "6.0",
                List.of("React", "JavaScript", "HTML"), List.of("CSS", "Git"));
        job(recruiter, "Java Backend Engineer",
                "Design Spring Boot APIs, MySQL schemas and secure recruiter workflows.",
                "Bengaluru", "FULL_TIME", "3.0", "8.0",
                List.of("Java", "Spring Boot", "SQL"), List.of("Docker", "AWS"));
        job(recruiter, "UI Designer Remote",
                "Design hiring workflows and candidate profile screens.",
                "Remote", "REMOTE", "2.0", "5.0",
                List.of("Figma", "UI Design"), List.of("HTML", "CSS"));

        Candidate alex = candidate("Alex Dom Bringer", "alex.dom@example.com", "Bengaluru", "4.0",
                List.of("React", "JavaScript", "HTML", "CSS"), true);
        Candidate priya = candidate("Priya Shah", "priya.shah@example.com", "Bengaluru", "5.0",
                List.of("Java", "Spring Boot", "SQL", "Docker"), true);
        Candidate kevin = candidate("Kevin Liu", "kevin.liu@example.com", "Hyderabad", "3.0",
                List.of("Java", "SQL"), true);
        Candidate meera = candidate("Meera Nair", "meera.nair@example.com", "Bengaluru", "2.5",
                List.of("React", "JavaScript", "CSS"), true);
        Candidate john = candidate("John Miller", "john.miller@example.com", "Pune", "6.0",
                List.of("Java", "Spring Boot", "AWS"), true);
        candidate("Sara Khan", "sara.khan@example.com", "Chennai", "1.5",
                List.of("HTML", "CSS", "JavaScript"), true);
        candidate("Rohit Verma", "rohit.verma@example.com", "Bengaluru", "7.0",
                List.of("Java", "Spring Boot", "SQL", "Docker", "AWS"), true);
        candidate("Nina Patel", "nina.patel@example.com", "Remote", "3.0",
                List.of("Figma", "UI Design", "HTML"), true);
        Candidate hidden = candidate("Noah Consent", "noah.consent@example.com", "Bengaluru", "4.0",
                List.of("React", "JavaScript"), false);

        Application alexApp = application(alex, javaJob, "INTERVIEW");
        Application meeraApp = application(meera, javaJob, "SHORTLISTED");
        application(priya, javaJob, "SCREENING");
        application(kevin, javaJob, "REJECTED").setRejectionReason("Missing React experience");
        application(john, javaJob, "SELECTED");
        application(hidden, javaJob, "APPLIED");

        interview(alexApp, "John Miller", Instant.now().plus(1, ChronoUnit.DAYS));
        interview(meeraApp, "Kevin Liu", Instant.now().plus(2, ChronoUnit.DAYS));

        followUp(recruiter, alex, alexApp, "Collect interview feedback", Instant.now().plus(1, ChronoUnit.DAYS));
        followUp(recruiter, meera, meeraApp, "Confirm availability", Instant.now().minus(1, ChronoUnit.DAYS));
        followUp(recruiter, kevin, null, "Share rejection note", Instant.now().plus(3, ChronoUnit.DAYS));

        activityService.record(recruiter, alex, alexApp, "AI_ACTION", "Matching ranked Alex Dom Bringer for Frontend Developer");
        activityService.record(recruiter, meera, meeraApp, "AI_ACTION", "Shortlisted Meera Nair after skill review");
        activityService.record(recruiter, priya, null, "RESUME", "Resume details verified for Priya Shah");
    }

    private UserAccount user(String name, String email, String role) {
        UserAccount user = new UserAccount();
        user.setFullName(name);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode("Password123!"));
        user.setRole(role);
        user.setActive(true);
        return userAccountRepository.save(user);
    }

    private Candidate candidate(String name, String email, String location, String years, List<String> skills, boolean consent) {
        Candidate candidate = new Candidate();
        candidate.setFullName(name);
        candidate.setEmail(email);
        candidate.setLocation(location);
        candidate.setExperienceYears(new BigDecimal(years));
        candidate.setEducation("B.Tech");
        candidate.setAvailability("AVAILABLE");
        candidate.setConsentToContact(consent);
        candidate.setContactPreference("EMAIL");
        candidate.setSummary(name + " is an active profile in the talent database.");
        candidate.setSkills(skillService.resolveSkills(skills));
        candidate.setActive(true);
        return candidateRepository.save(candidate);
    }

    private JobOpening job(UserAccount recruiter, String title, String description, String location, String type,
                           String min, String max, List<String> required, List<String> preferred) {
        JobOpening job = new JobOpening();
        job.setTitle(title);
        job.setDescription(description);
        job.setLocation(location);
        job.setEmploymentType(type);
        job.setMinExperience(new BigDecimal(min));
        job.setMaxExperience(new BigDecimal(max));
        job.setSalaryMin(800000);
        job.setSalaryMax(1800000);
        job.setStatus("OPEN");
        job.setCreatedBy(recruiter);
        for (Skill skill : skillService.resolveSkills(required)) {
            JobSkill jobSkill = new JobSkill();
            jobSkill.setSkill(skill);
            jobSkill.setRequired(true);
            job.addSkill(jobSkill);
        }
        for (Skill skill : skillService.resolveSkills(preferred)) {
            JobSkill jobSkill = new JobSkill();
            jobSkill.setSkill(skill);
            jobSkill.setRequired(false);
            job.addSkill(jobSkill);
        }
        return jobOpeningRepository.save(job);
    }

    private Application application(Candidate candidate, JobOpening job, String status) {
        Application application = new Application();
        application.setCandidate(candidate);
        application.setJob(job);
        application.setStatus(status);
        application.setSource("TALENT_POOL");
        return applicationRepository.save(application);
    }

    private void interview(Application application, String interviewer, Instant when) {
        Interview interview = new Interview();
        interview.setApplication(application);
        interview.setInterviewerName(interviewer);
        interview.setScheduledAt(when);
        interview.setDurationMinutes(60);
        interview.setMode("VIDEO");
        interview.setRoundName("TECHNICAL");
        interview.setStatus("SCHEDULED");
        interviewRepository.save(interview);
    }

    private void backfillJourney() {
        for (Application application : applicationRepository.findAll()) {
            if (historyRepository.findByApplicationIdOrderByChangedAtDesc(application.getId()).isEmpty()) {
                recordHistory(application);
            }
        }
        for (Interview interview : interviewRepository.findAll()) {
            if (interview.getRoundName() == null || interview.getRoundName().isBlank()) {
                interview.setRoundName("TECHNICAL");
                interviewRepository.save(interview);
            }
        }
    }

    private void recordHistory(Application application) {
        com.smartrecruitassistant.entity.ApplicationStatusHistory history = new com.smartrecruitassistant.entity.ApplicationStatusHistory();
        history.setApplication(application);
        history.setFromStatus(null);
        history.setToStatus(application.getStatus());
        history.setNotes("Demo hiring round");
        historyRepository.save(history);
    }

    private void followUp(UserAccount recruiter, Candidate candidate, Application application, String title, Instant due) {
        FollowUp followUp = new FollowUp();
        followUp.setCandidate(candidate);
        followUp.setApplication(application);
        followUp.setAssignedTo(recruiter);
        followUp.setTitle(title);
        followUp.setNotes("Demo follow-up");
        followUp.setDueAt(due);
        followUp.setStatus("PENDING");
        followUpRepository.save(followUp);
    }
}
