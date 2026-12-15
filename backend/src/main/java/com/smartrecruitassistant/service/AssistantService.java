package com.smartrecruitassistant.service;

import com.smartrecruitassistant.dto.ApplicationRequest;
import com.smartrecruitassistant.dto.AssistantAction;
import com.smartrecruitassistant.dto.AssistantAskRequest;
import com.smartrecruitassistant.dto.CandidateRequest;
import com.smartrecruitassistant.dto.DashboardSummary;
import com.smartrecruitassistant.dto.FollowUpRequest;
import com.smartrecruitassistant.dto.FollowUpResponse;
import com.smartrecruitassistant.dto.InterviewRequest;
import com.smartrecruitassistant.dto.InterviewResponse;
import com.smartrecruitassistant.dto.JobResponse;
import com.smartrecruitassistant.dto.MatchResponse;
import com.smartrecruitassistant.entity.Application;
import com.smartrecruitassistant.entity.Candidate;
import com.smartrecruitassistant.entity.Interview;
import com.smartrecruitassistant.entity.JobOpening;
import com.smartrecruitassistant.security.CurrentUserService;
import com.smartrecruitassistant.exception.ApiException;
import com.smartrecruitassistant.llm.LlmGateway;
import com.smartrecruitassistant.llm.RagIndexService;
import com.smartrecruitassistant.llm.RetrievedChunk;
import com.smartrecruitassistant.ml.OnnxMatchPredictor;
import com.smartrecruitassistant.ml.TrainedModel;
import com.smartrecruitassistant.repository.ApplicationRepository;
import com.smartrecruitassistant.repository.CandidateRepository;
import com.smartrecruitassistant.repository.InterviewRepository;
import com.smartrecruitassistant.repository.JobOpeningRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Local recruiting assistant. It answers from live hiring data and ONNX rankings.
 * It does not call an external LLM and it never changes a hiring decision.
 */
@Service
public class AssistantService {

    private final JobOpeningRepository jobOpeningRepository;
    private final CandidateRepository candidateRepository;
    private final MatchingService matchingService;
    private final DashboardService dashboardService;
    private final OnnxMatchPredictor onnxMatchPredictor;
    private final ModelTrainingService modelTrainingService;
    private final ScreeningService screeningService;
    private final RagIndexService ragIndexService;
    private final LlmGateway llmGateway;
    private final InterviewRepository interviewRepository;
    private final ApplicationRepository applicationRepository;
    private final JobService jobService;
    private final FollowUpService followUpService;
    private final CandidateService candidateService;
    private final ApplicationService applicationService;
    private final EmailAssistantService emailAssistantService;
    private final InterviewService interviewService;
    private final CurrentUserService currentUserService;

    public AssistantService(
            JobOpeningRepository jobOpeningRepository,
            CandidateRepository candidateRepository,
            MatchingService matchingService,
            DashboardService dashboardService,
            OnnxMatchPredictor onnxMatchPredictor,
            ModelTrainingService modelTrainingService,
            ScreeningService screeningService,
            RagIndexService ragIndexService,
            LlmGateway llmGateway,
            InterviewRepository interviewRepository,
            ApplicationRepository applicationRepository,
            JobService jobService,
            FollowUpService followUpService,
            CandidateService candidateService,
            ApplicationService applicationService,
            EmailAssistantService emailAssistantService,
            InterviewService interviewService,
            CurrentUserService currentUserService
    ) {
        this.jobOpeningRepository = jobOpeningRepository;
        this.candidateRepository = candidateRepository;
        this.matchingService = matchingService;
        this.dashboardService = dashboardService;
        this.onnxMatchPredictor = onnxMatchPredictor;
        this.modelTrainingService = modelTrainingService;
        this.screeningService = screeningService;
        this.ragIndexService = ragIndexService;
        this.llmGateway = llmGateway;
        this.interviewRepository = interviewRepository;
        this.applicationRepository = applicationRepository;
        this.jobService = jobService;
        this.followUpService = followUpService;
        this.candidateService = candidateService;
        this.applicationService = applicationService;
        this.emailAssistantService = emailAssistantService;
        this.interviewService = interviewService;
        this.currentUserService = currentUserService;
    }

    public Map<String, Object> status() {
        Map<String, Object> body = new LinkedHashMap<>(llmGateway.status());
        body.put("ragDocuments", ragIndexService.documentCount());
        body.put("matchingModel", onnxMatchPredictor.getModelName());
        body.put("onnxReady", onnxMatchPredictor.isOnnxReady());
        return body;
    }

    public Map<String, Object> ask(AssistantAskRequest request) {
        if (request.action() != null && request.action().type() != null && !request.action().type().isBlank()) {
            return runAction(request.action());
        }
        if (request.question() == null || request.question().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ask a question or choose one of the assistant options");
        }
        String question = request.question().trim();
        String lower = question.toLowerCase(Locale.ROOT);
        JobOpening job = resolveJob(request.jobId(), lower);

        Map<String, Object> hr = hrAnswer(request, question, lower, job);
        if (hr != null) {
            return hr;
        }

        if (isDateQuestion(lower)) {
            return chatAnswer("today", dateAnswer(lower), List.of());
        }

        Map<String, Object> direct = directAnswer(question, lower, job);
        if (direct != null) {
            return direct;
        }

        List<RetrievedChunk> retrieved = ragIndexService.retrieve(question);

        if (llmGateway.ready()) {
            try {
                return llmAnswer(request, question, lower, job, retrieved);
            } catch (RuntimeException ex) {
                Map<String, Object> fallback = ruleAnswer(question, lower, job);
                fallback.put("llmReady", false);
                fallback.put("llmError", ex.getMessage());
                fallback.put("sources", sourcePayload(retrieved));
                return fallback;
            }
        }
        Map<String, Object> fallback = ruleAnswer(question, lower, job);
        fallback.put("llmReady", false);
        fallback.put("sources", sourcePayload(retrieved));
        fallback.put("answer", fallback.get("answer") + " RAG retrieved " + retrieved.size()
                + " hiring documents. Start the local LLM to get a ChatGPT-style answer grounded in those sources.");
        return fallback;
    }

    private Map<String, Object> llmAnswer(
            AssistantAskRequest request,
            String question,
            String lower,
            JobOpening job,
            List<RetrievedChunk> retrieved
    ) {
        StringBuilder context = new StringBuilder();
        retrieved.forEach(chunk -> context.append("[").append(chunk.sourceType()).append("] ")
                .append(chunk.title()).append(": ").append(chunk.text()).append('\n'));
        boolean rankingQuestion = job != null && containsAny(lower, "suggest", "recommend", "best", "strongest", "rank", "who should", "shortlist", "who looks");
        List<MatchResponse> ranking = List.of();
        if (rankingQuestion) {
            ranking = safeMatch(job.getId());
            context.append("[ranking] ONNX ranking for ").append(job.getTitle()).append(": ");
            ranking.forEach(match -> context.append(match.candidateName())
                    .append(" score ").append(match.finalScore())
                    .append("% matched ").append(String.join(", ", match.matchedSkills()))
                    .append("; "));
            context.append('\n');
        }
        String system = """
                You are a recruiting chat assistant.
                Reply to the user's latest message only.
                Keep answers short and conversational.
                Use only the retrieved hiring context. Do not invent candidates, scores, interviews, rounds or dates.
                Copy job titles, round names and statuses exactly as written in the context.
                Today's date is %s. Use this date whenever the user asks what day or date it is.
                If the user greets you, greet them back. Do not guess a job question.
                Recruiters make the hiring decision.
                """.formatted(todayLabel());
        String userPrompt = "User message: " + question + "\nToday is " + todayLabel() + ".\n\nRetrieved context:\n" + context;
        String text = groundAnswer(question, llmGateway.chat(system, request.history(), userPrompt), retrieved);
        Map<String, Object> body = answer("llm_rag", text, ranking.stream().limit(5).toList(), List.of());
        body.put("llmReady", true);
        body.put("provider", llmGateway.status().get("provider"));
        body.put("chatModel", llmGateway.status().get("chatModel"));
        body.put("rag", true);
        body.put("items", List.of());
        return body;
    }

    public Map<String, Object> upload(MultipartFile file, String question) {
        String text = screeningService.extractUpload(file);
        String filename = file.getOriginalFilename() == null ? "upload" : file.getOriginalFilename();
        Map<String, Object> analysis = screeningService.analyzeUpload(filename, text);
        if ("JOB_DESCRIPTION".equals(analysis.get("documentType"))) {
            @SuppressWarnings("unchecked")
            Map<String, Object> draft = (Map<String, Object>) analysis.get("draft");
            Map<String, Object> body = chatAnswer("upload_jd",
                    "I read " + filename + " as a job description for " + draft.get("title")
                            + " in " + draft.get("location") + ". Required skills: "
                            + String.join(", ", ((List<?>) draft.get("requiredSkills")).stream().map(String::valueOf).toList())
                            + ". Choose what HR should do next.",
                    List.of());
            body.put("draft", draft);
            body.put("options", List.of(
                    option("POST_JOB", "Post this job", draft),
                    option("SCREEN_DRAFT", "Screen candidates without posting", draft),
                    option("CANCEL", "Cancel", Map.of())
            ));
            return body;
        }
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> matches = (List<Map<String, Object>>) analysis.get("roleMatches");
        Map<String, Object> best = matches.isEmpty() ? null : matches.get(0);
        String answer = "I read " + filename + " as a resume for " + analysis.get("candidateName") + ". "
                + (best == null
                ? "There is no open role to compare yet."
                : "The closest open role is " + best.get("jobTitle") + " at " + best.get("score") + "%.");
        Map<String, Object> body = chatAnswer("upload_resume", answer, matches.stream()
                .map(match -> listItem(
                        "job",
                        ((Number) match.get("jobId")).longValue(),
                        String.valueOf(match.get("jobTitle")),
                        match.get("score") + "% role match",
                        "Matched: " + String.join(", ", ((List<?>) match.get("matchedSkills")).stream().map(String::valueOf).toList()),
                        "/jobs"
                ))
                .toList());
        body.put("charts", List.of(barChart("Role match", matches)));
        body.put("resume", analysis);
        List<Map<String, Object>> options = new ArrayList<>();
        options.add(option("CREATE_CANDIDATE", "Save this candidate", analysis));
        if (best != null) {
            Map<String, Object> apply = new LinkedHashMap<>(analysis);
            apply.put("jobId", best.get("jobId"));
            options.add(option("SAVE_AND_APPLY", "Save and apply to " + best.get("jobTitle"), apply));
        }
        options.add(option("CANCEL", "Keep this as a preview only", Map.of()));
        body.put("options", options);
        return body;
    }

    private Map<String, Object> hrAnswer(AssistantAskRequest request, String question, String lower, JobOpening job) {
        if (isMatchLevelRequest(lower)) {
            return matchLevelAnswer(lower, request.history(), explicitJob(lower, request.history()));
        }
        AssistantAction confirmed = pendingConfirmation(request, lower);
        if (confirmed != null) {
            return runAction(confirmed);
        }
        if (isRescheduleRequest(lower)) {
            return reschedulePrompt(lower, request.history());
        }
        if (isScheduleRequest(lower)) {
            return schedulePrompt(lower, request.history(), explicitJob(lower, request.history()));
        }
        if (isInterviewTimeRequest(lower, request.history())) {
            return interviewTimeAnswer(lower, request.history());
        }
        Map<String, Object> desk = hrDeskAnswer(request, question, lower);
        if (desk != null) {
            return desk;
        }
        if (isStageMoveRequest(lower)) {
            return stageMovePrompt(lower, request.history(), explicitJob(lower, request.history()));
        }
        if (containsAny(lower, "how it will work", "how will it work", "how does posting", "how do we post", "how do i post", "when we post a job", "how posting works")) {
            return chatAnswer("post_job_help",
                    "To post a job, send the title and description, for example: post a job Mobile QA Engineer description: Looking for 3+ years. Required skills: Java, SQL, Git. "
                            + "I read the skills, location and experience, then save the job as OPEN. "
                            + "The posted date is the server clock at save time, which is now " + todayLabel() + ". "
                            + "If the title is unclear I ask you with options before posting. After it is posted I can screen candidates or start the initial screen.",
                    List.of());
        }
        if (containsAny(lower, "post a job", "post job", "create a job", "create job", "publish a job", "publish job", "open a job")) {
            String description = extractDescription(question);
            String title = extractTitle(question);
            if (description.isBlank() || description.length() < 24) {
                Map<String, Object> body = chatAnswer("need_jd",
                        "I can post the job as soon as I have the description. Paste the JD, upload the file, or pick one of these next steps.",
                        List.of());
                body.put("options", List.of(
                        option("PROMPT_UPLOAD", "I will upload the JD", Map.of()),
                        option("LIST_JOBS", "Show current jobs first", Map.of()),
                        option("CANCEL", "Cancel", Map.of())
                ));
                return body;
            }
            Map<String, Object> draft = screeningService.draftJob(title, extractLocation(question), description);
            if (title == null || title.isBlank()) {
                Map<String, Object> body = chatAnswer("confirm_job",
                        "I read the description and I can post it as " + draft.get("title") + " in " + draft.get("location")
                                + " with required skills " + String.join(", ", ((List<?>) draft.get("requiredSkills")).stream().map(String::valueOf).toList())
                                + ". Should I post this job?",
                        List.of());
                body.put("draft", draft);
                body.put("options", List.of(
                        option("POST_JOB", "Post this job", draft),
                        option("SCREEN_DRAFT", "Screen candidates only", draft),
                        option("CANCEL", "Cancel", Map.of())
                ));
                return body;
            }
            return runAction(new AssistantAction("POST_JOB", draft));
        }
        if (containsAny(lower, "complete follow", "close follow", "mark follow") ) {
            List<FollowUpResponse> pending = followUpService.list("PENDING");
            if (pending.isEmpty()) {
                return chatAnswer("follow_ups", "There are no pending follow-ups to complete.", List.of());
            }
            if (pending.size() == 1 || findCandidate(lower) != null) {
                FollowUpResponse target = findCandidate(lower) == null
                        ? pending.get(0)
                        : pending.stream().filter(item -> item.candidateName().equalsIgnoreCase(findCandidate(lower).getFullName())).findFirst().orElse(pending.get(0));
                Map<String, Object> body = chatAnswer("confirm_follow_up",
                        "I can complete the follow-up \"" + target.title() + "\" for " + target.candidateName() + ". Confirm and I will update the database.",
                        List.of());
                body.put("options", List.of(
                        option("COMPLETE_FOLLOW_UP", "Complete this follow-up", Map.of("followUpId", target.id())),
                        option("CANCEL", "Leave it pending", Map.of())
                ));
                return body;
            }
            Map<String, Object> body = chatAnswer("choose_follow_up", "Which follow-up should I complete?", pending.stream()
                    .map(item -> listItem("followup", item.id(), item.title(), item.candidateName(), item.overdue() ? "Overdue" : "Pending", "/follow-ups"))
                    .toList());
            body.put("options", pending.stream()
                    .limit(5)
                    .map(item -> option("COMPLETE_FOLLOW_UP", "Complete " + item.candidateName(), Map.of("followUpId", item.id())))
                    .toList());
            return body;
        }
        if (containsAny(lower, "create follow", "create a follow", "add follow", "add a follow", "remind me", "follow up with", "follow-up with", "follow up for", "follow-up for")) {
            Candidate named = findCandidate(lower);
            if (named == null) {
                Map<String, Object> body = chatAnswer("choose_candidate_follow_up",
                        "Tell me which candidate this follow-up is for, or pick one.",
                        candidateRepository.findAll().stream().filter(Candidate::isActive).limit(8)
                                .map(candidate -> listItem("candidate", candidate.getId(), candidate.getFullName(),
                                        nullToEmpty(candidate.getLocation()), "Create a follow-up", "/candidates/" + candidate.getId()))
                                .toList());
                body.put("options", candidateRepository.findAll().stream().filter(Candidate::isActive).limit(5)
                        .map(candidate -> option("CREATE_FOLLOW_UP", "Follow up with " + candidate.getFullName(),
                                Map.of("candidateId", candidate.getId(), "title", "Follow up with " + candidate.getFullName())))
                        .toList());
                return body;
            }
            Map<String, Object> body = chatAnswer("confirm_follow_up_create",
                    "I can create a follow-up for " + named.getFullName() + ". Should I create it?",
                    List.of(listItem("candidate", named.getId(), named.getFullName(),
                            nullToEmpty(named.getLocation()), "Ready for a follow-up", "/candidates/" + named.getId())));
            body.put("options", List.of(
                    option("CREATE_FOLLOW_UP", "Create follow-up", Map.of(
                            "candidateId", named.getId(),
                            "title", "Follow up with " + named.getFullName()
                    )),
                    option("CANCEL", "Do not create yet", Map.of())
            ));
            return body;
        }
        if (isFollowUpListRequest(lower)) {
            return followUpCards(containsAny(lower, "overdue"));
        }
        if (containsAny(lower, "what can you", "who are you", "what do you do", "how do you work") || lower.equals("help") || lower.equals("help?")) {
            return chatAnswer("help", helpText(), List.of());
        }
        if (containsAny(lower, "how do i screen", "how to screen", "screen a job description", "screen a jd")) {
            return chatAnswer("screening", screeningHelp(), List.of());
        }
        if (containsAny(lower, "drop-off", "drop off", "dropoff", "why is there a drop")) {
            Map<String, Object> drop = dropOffAnswer();
            return chatAnswer("drop_off", String.valueOf(drop.get("answer")), List.of());
        }
        if (containsAny(lower, "matching model", "model status", "onnx", "retrain")) {
            Map<String, Object> model = modelAnswer();
            return chatAnswer("model_status", String.valueOf(model.get("answer")), List.of());
        }
        if (containsAny(lower, "how many interview", "interviews are scheduled", "scheduled interviews", "how many interviews")) {
            Map<String, Object> interviews = interviewAnswer();
            Map<String, Object> body = chatAnswer("interviews", String.valueOf(interviews.get("answer")),
                    interviewRepository.findByStatusOrderByScheduledAtAsc("SCHEDULED").stream()
                            .map(interview -> listItem("interview", interview.getId(),
                                    interview.getApplication().getCandidate().getFullName(),
                                    interview.getRoundName() + " · " + interview.getStatus() + " · " + formatInstant(interview.getScheduledAt()),
                                    interview.getApplication().getJob().getTitle() + " · " + interview.getInterviewerName(),
                                    "/interviews"))
                            .toList());
            return body;
        }
        if (containsAny(lower, "how many", "how many active", "how many open", "hiring picture", "pipeline summary")) {
            Map<String, Object> summary = summaryAnswer();
            return chatAnswer("summary", String.valueOf(summary.get("answer")), List.of());
        }
        Candidate named = findCandidate(lower);
        JobOpening namedJob = explicitJob(lower, request.history());
        if (named != null && containsAny(lower, "who is", "tell me about", "profile", "history", "journey")) {
            Map<String, Object> journey = candidateJourneyAnswer(named);
            return chatAnswer("candidate_journey", String.valueOf(journey.get("answer")), List.of(
                    listItem("candidate", named.getId(), named.getFullName(),
                            nullToEmpty(named.getLocation()) + " · " + named.getExperienceYears() + " years",
                            "Open profile, rounds and interview history",
                            "/candidates/" + named.getId())
            ));
        }
        if (named != null && namedJob != null && containsAny(lower, "why", "fit", "match", "for ")) {
            Map<String, Object> fit = candidateAnswer(namedJob, named);
            return chatAnswer("candidate", String.valueOf(fit.get("answer")), List.of(
                    listItem("candidate", named.getId(), named.getFullName(),
                            namedJob.getTitle(),
                            "Open profile and match explanation",
                            "/candidates/" + named.getId())
            ));
        }
        if (isSuggestRequest(lower)) {
            if (namedJob == null) {
                List<JobOpening> openJobs = jobOpeningRepository.findAll().stream()
                        .filter(item -> "OPEN".equals(item.getStatus()))
                        .toList();
                Map<String, Object> body = chatAnswer("choose_suggest_job",
                        "Which role should I rank candidates for?",
                        openJobs.stream().map(item -> listItem("job", item.getId(), item.getTitle(),
                                item.getStatus() + " · " + nullToEmpty(item.getLocation()),
                                "Rank candidates", "/jobs")).toList());
                body.put("options", openJobs.stream().limit(6)
                        .map(item -> option("SUGGEST_JOB", "Rank " + item.getTitle(), Map.of("jobId", item.getId())))
                        .toList());
                return body;
            }
            return suggestionCards(namedJob);
        }
        if (containsAny(lower, "send screening email", "send screening emails", "email assistant", "check screening email", "screening invite", "send invite")) {
            if (job == null) {
                return chatAnswer("need_job_email", "Tell me which open job the screening emails are for.", List.of());
            }
            Map<String, Object> queue = emailAssistantService.checkScreeningQueue(job.getId());
            Map<String, Object> body = chatAnswer("email_check",
                    "I checked the initial screen for " + job.getTitle() + ". "
                            + queue.get("readyCount") + " candidates are ready, "
                            + queue.get("alreadySentCount") + " already have an invite, and "
                            + queue.get("skippedCount") + " were skipped. Should I send the ready screening emails?",
                    emailCards(queue));
            body.put("options", List.of(
                    option("SEND_SCREENING_EMAILS", "Send ready screening emails", Map.of("jobId", job.getId())),
                    option("CHECK_SCREENING_EMAILS", "Show the email check only", Map.of("jobId", job.getId())),
                    option("CANCEL", "Do not send yet", Map.of())
            ));
            return body;
        }
        if (containsAny(lower, "start initial screen", "start screening", "begin screening") && job != null) {
            Map<String, Object> body = chatAnswer("confirm_screen",
                    "I can start the initial screen for " + job.getTitle() + " and create screening applications for validated candidates.",
                    List.of());
            body.put("options", List.of(
                    option("START_SCREEN", "Start initial screen", Map.of("jobId", job.getId())),
                    option("SCREEN_JOB", "Show validated candidates first", Map.of("jobId", job.getId())),
                    option("CANCEL", "Cancel", Map.of())
            ));
            return body;
        }
        if (containsAny(lower, "what should i do", "next action", "hr help", "help me hire", "today work", "daily queue", "what should i do today")) {
            DashboardSummary summary = dashboardService.summary();
            Map<String, Object> body = chatAnswer("hr_next",
                    "Here is the HR queue. " + summary.activeJobs() + " open jobs, " + summary.totalCandidates()
                            + " active candidates, " + summary.scheduledInterviews() + " scheduled interviews, and "
                            + summary.overdueFollowUps() + " overdue follow-ups. Choose the next action.",
                    List.of());
            body.put("options", List.of(
                    option("LIST_JOBS", "Fetch open jobs", Map.of()),
                    option("LIST_CANDIDATES", "Fetch candidates", Map.of()),
                    option("LIST_FOLLOW_UPS", "Show follow-ups", Map.of()),
                    option("PROMPT_UPLOAD", "Upload a JD or resume", Map.of()),
                    option("CHECK_SCREENING_EMAILS", "Check screening emails", Map.of())
            ));
            return body;
        }
        return null;
    }

    private Map<String, Object> hrDeskAnswer(AssistantAskRequest request, String question, String lower) {
        if (containsAny(lower, "today interviews", "who is interviewing today", "interviews today", "today's interviews", "todays interviews")) {
            return todayInterviewAnswer();
        }
        if (containsAny(lower, "cancel interview", "cancel the interview", "cancel priya", "cancel ") && containsAny(lower, "interview", "slot")) {
            return cancelInterviewPrompt(lower, request.history());
        }
        if (containsAny(lower, "job details", "show job", "open job details") || (namedJob(lower) != null && containsAny(lower, "show ", "details", "about the job", "job for"))) {
            JobOpening job = namedJob(lower);
            if (job != null) {
                return jobDetailsAnswer(job);
            }
        }
        if (containsAny(lower, "open jobs", "list open jobs", "current openings")) {
            return jobsByStatus("OPEN", "Here are the open jobs.");
        }
        if (containsAny(lower, "closed jobs", "list closed jobs")) {
            return jobsByStatus("CLOSED", "Here are the closed jobs.");
        }
        if (containsAny(lower, "close job", "close the job", "hold ", "hold job", "reopen job", "reopen ")) {
            return jobStatusPrompt(lower);
        }
        Candidate named = findCandidate(lower);
        if (named != null && containsAny(lower, "email", "contact", "phone", "reach")) {
            return contactAnswer(named);
        }
        if (named != null && containsAny(lower, "availability", "available")) {
            return chatAnswer("availability",
                    named.getFullName() + " is " + named.getAvailability().toLowerCase(Locale.ROOT)
                            + ". Consent to contact: " + (named.isConsentToContact() ? "yes" : "no")
                            + ". Preferred contact: " + named.getContactPreference() + ".",
                    List.of(listItem("candidate", named.getId(), named.getFullName(),
                            named.getAvailability() + " · " + nullToEmpty(named.getLocation()),
                            "Open profile", "/candidates/" + named.getId())));
        }
        if (named != null && containsAny(lower, "what is next", "next step", "next for")) {
            return nextStepAnswer(named);
        }
        if (containsAny(lower, "compare ") ) {
            return compareCandidates(lower);
        }
        if (containsAny(lower, "search ", "find candidates", "candidates in", "candidates with", "java candidates", "react candidates")) {
            return searchCandidates(lower);
        }
        if (containsAny(lower, "pipeline for", "who is in", "who is on", "interview stage", "selected candidates", "who was rejected", "list selected", "list rejected")) {
            return pipelineDeskAnswer(lower);
        }
        if (containsAny(lower, "add candidate", "create candidate", "new candidate")) {
            Map<String, Object> body = chatAnswer("need_candidate",
                    "I can add a candidate from a resume. Upload the PDF, DOCX or TXT file, or paste the name, email, location, experience and skills.",
                    List.of());
            body.put("options", List.of(
                    option("PROMPT_UPLOAD", "I will upload the resume", Map.of()),
                    option("LIST_CANDIDATES", "Show current candidates first", Map.of()),
                    option("CANCEL", "Cancel", Map.of())
            ));
            return body;
        }
        if (named != null && containsAny(lower, "offer", "send offer")) {
            return stageMovePrompt(named.getFullName().toLowerCase(Locale.ROOT) + " select " + (namedJob(lower) == null ? "" : namedJob(lower).getTitle().toLowerCase(Locale.ROOT)),
                    request.history(), namedJob(lower));
        }
        if (named != null && containsAny(lower, "feedback", "interview feedback")) {
            return feedbackPrompt(named, lower, explicitJob(lower, request.history()));
        }
        return null;
    }

    private Map<String, Object> todayInterviewAnswer() {
        LocalDate today = LocalDate.now(ZoneId.systemDefault());
        List<Interview> interviews = interviewRepository.findByStatusOrderByScheduledAtAsc("SCHEDULED").stream()
                .filter(interview -> interview.getScheduledAt().atZone(ZoneId.systemDefault()).toLocalDate().equals(today))
                .toList();
        if (interviews.isEmpty()) {
            List<Interview> upcoming = interviewRepository.findByStatusOrderByScheduledAtAsc("SCHEDULED");
            String next = upcoming.isEmpty()
                    ? "There are no scheduled interviews."
                    : "No interviews are scheduled today. Next: " + interviewTimeText(upcoming.get(0));
            return chatAnswer("today_interviews", next, upcoming.stream().limit(5)
                    .map(interview -> listItem("interview", interview.getId(),
                            interview.getApplication().getCandidate().getFullName(),
                            interview.getRoundName() + " · " + formatInstant(interview.getScheduledAt()),
                            interview.getApplication().getJob().getTitle(),
                            "/interviews"))
                    .toList());
        }
        return chatAnswer("today_interviews",
                "Today there " + (interviews.size() == 1 ? "is 1 interview" : "are " + interviews.size() + " interviews") + ".",
                interviews.stream().map(interview -> listItem("interview", interview.getId(),
                        interview.getApplication().getCandidate().getFullName(),
                        interview.getRoundName() + " · " + formatInstant(interview.getScheduledAt()),
                        interview.getApplication().getJob().getTitle() + " · " + interview.getInterviewerName(),
                        "/interviews")).toList());
    }

    private Map<String, Object> cancelInterviewPrompt(String lower, List<AssistantAskRequest.ChatTurn> history) {
        Candidate candidate = findCandidate(lower);
        if (candidate == null) {
            candidate = candidateFromHistory(history);
        }
        if (candidate == null) {
            return chatAnswer("need_cancel_candidate", "Tell me which interview to cancel, for example: cancel interview for Priya Shah Frontend Developer.", List.of());
        }
        List<Interview> interviews = scheduledInterviews(candidate, explicitJob(lower, history));
        if (interviews.isEmpty()) {
            interviews = scheduledInterviews(candidate, null);
        }
        if (interviews.isEmpty()) {
            return chatAnswer("no_interview_to_cancel", candidate.getFullName() + " has no scheduled interview to cancel.", List.of());
        }
        if (interviews.size() > 1 && namedJob(lower) == null) {
            Candidate chosen = candidate;
            Map<String, Object> body = chatAnswer("choose_interview_to_cancel",
                    chosen.getFullName() + " has more than one scheduled interview. Which one should I cancel?",
                    interviews.stream().map(interview -> listItem("interview", interview.getId(),
                            interview.getApplication().getJob().getTitle(),
                            formatInstant(interview.getScheduledAt()),
                            interview.getRoundName(), "/interviews")).toList());
            body.put("options", interviews.stream()
                    .map(interview -> option("CANCEL_INTERVIEW", "Cancel " + interview.getApplication().getJob().getTitle(),
                            Map.of("interviewId", interview.getId())))
                    .toList());
            return body;
        }
        Interview interview = interviews.get(0);
        Map<String, Object> body = chatAnswer("confirm_cancel_interview",
                "I can cancel " + interview.getApplication().getCandidate().getFullName() + "'s "
                        + interview.getApplication().getJob().getTitle() + " interview on "
                        + formatInstant(interview.getScheduledAt()) + ". Should I cancel it?",
                List.of(listItem("interview", interview.getId(), interview.getApplication().getCandidate().getFullName(),
                        formatInstant(interview.getScheduledAt()), interview.getApplication().getJob().getTitle(), "/interviews")));
        body.put("options", List.of(
                option("CANCEL_INTERVIEW", "Cancel interview", Map.of("interviewId", interview.getId())),
                option("CANCEL", "Keep the interview", Map.of())
        ));
        return body;
    }

    private Map<String, Object> cancelInterview(Map<String, Object> payload) {
        Long interviewId = longValue(payload.get("interviewId"));
        InterviewResponse saved = interviewService.cancel(interviewId);
        return chatAnswer("interview_cancelled",
                "Cancelled " + saved.candidateName() + "'s " + saved.jobTitle() + " interview. The slot is no longer scheduled.",
                List.of(listItem("interview", saved.id(), saved.candidateName(), saved.status(), saved.jobTitle(), "/interviews")));
    }

    private Map<String, Object> jobDetailsAnswer(JobOpening job) {
        return chatAnswer("job_details",
                job.getTitle() + " is " + job.getStatus() + " in " + nullToEmpty(job.getLocation())
                        + ". Minimum experience: " + job.getMinExperience() + " years. Required skills: "
                        + job.getJobSkills().stream().filter(skill -> skill.isRequired()).map(skill -> skill.getSkill().getName())
                        .reduce((left, right) -> left + ", " + right).orElse("none listed")
                        + ". Posted " + formatInstant(job.getCreatedAt()) + ".",
                List.of(listItem("job", job.getId(), job.getTitle(),
                        job.getStatus() + " · " + nullToEmpty(job.getLocation()) + " · posted " + formatInstant(job.getCreatedAt()),
                        job.getDescription() == null ? "" : job.getDescription(),
                        "/jobs")));
    }

    private Map<String, Object> jobsByStatus(String status, String answer) {
        List<Map<String, Object>> items = jobOpeningRepository.findAll().stream()
                .filter(job -> status.equals(job.getStatus()))
                .map(job -> listItem("job", job.getId(), job.getTitle(),
                        job.getStatus() + " · " + nullToEmpty(job.getLocation()) + " · posted " + formatInstant(job.getCreatedAt()),
                        job.getMinExperience() + "+ years", "/jobs"))
                .toList();
        return chatAnswer("list_jobs", items.isEmpty() ? "There are no " + status.toLowerCase(Locale.ROOT) + " jobs." : answer, items);
    }

    private Map<String, Object> jobStatusPrompt(String lower) {
        JobOpening job = namedJob(lower);
        if (job == null) {
            return chatAnswer("need_job_status", "Tell me which job to close, hold or reopen.", List.of());
        }
        String status = containsAny(lower, "reopen") ? "OPEN" : containsAny(lower, "hold") ? "ON_HOLD" : "CLOSED";
        String verb = "OPEN".equals(status) ? "reopen" : "ON_HOLD".equals(status) ? "hold" : "close";
        Map<String, Object> body = chatAnswer("confirm_job_status",
                "I can " + verb + " " + job.getTitle() + ". Should I " + verb + " it?",
                List.of(listItem("job", job.getId(), job.getTitle(), job.getStatus(), nullToEmpty(job.getLocation()), "/jobs")));
        body.put("options", List.of(
                option("CHANGE_JOB_STATUS", verb.substring(0, 1).toUpperCase(Locale.ROOT) + verb.substring(1) + " job",
                        Map.of("jobId", job.getId(), "status", status)),
                option("CANCEL", "Leave the job unchanged", Map.of())
        ));
        return body;
    }

    private Map<String, Object> changeJobStatus(Map<String, Object> payload) {
        JobResponse job = jobService.changeStatus(longValue(payload.get("jobId")), stringValue(payload.get("status")));
        return chatAnswer("job_status_changed",
                job.title() + " is now " + job.status() + ".",
                List.of(listItem("job", job.id(), job.title(), job.status() + " · " + job.location(), "Open jobs", "/jobs")));
    }

    private Map<String, Object> contactAnswer(Candidate candidate) {
        if (!candidate.isConsentToContact()) {
            return chatAnswer("no_consent",
                    candidate.getFullName() + " has not given consent to contact. I will not share contact details.",
                    List.of(listItem("candidate", candidate.getId(), candidate.getFullName(), "No consent", "Open profile", "/candidates/" + candidate.getId())));
        }
        String phone = candidate.getPhone() == null || candidate.getPhone().isBlank() ? "no phone on file" : candidate.getPhone();
        return chatAnswer("candidate_contact",
                candidate.getFullName() + " can be reached at " + candidate.getEmail() + ". Phone: " + phone
                        + ". Preferred contact: " + candidate.getContactPreference() + ".",
                List.of(listItem("candidate", candidate.getId(), candidate.getFullName(), candidate.getEmail(), phone, "/candidates/" + candidate.getId())));
    }

    private Map<String, Object> nextStepAnswer(Candidate candidate) {
        List<Application> applications = applicationRepository.findByCandidateId(candidate.getId());
        if (applications.isEmpty()) {
            return chatAnswer("next_step",
                    candidate.getFullName() + " has no application yet. Screen the candidate against an open job, then start the initial screen.",
                    List.of());
        }
        StringBuilder text = new StringBuilder(candidate.getFullName() + " next steps: ");
        for (Application application : applications) {
            text.append(application.getJob().getTitle()).append(" is ").append(application.getStatus()).append(". ");
            text.append(switch (application.getStatus()) {
                case "APPLIED", "SCREENING" -> "Finish the initial screen, then shortlist or reject. ";
                case "SHORTLISTED" -> "Schedule the technical interview. ";
                case "INTERVIEW" -> "Record interview feedback, then select or reject. ";
                case "SELECTED" -> "The recruiter can prepare the offer. ";
                case "REJECTED" -> "No further hiring step unless you reopen the application. ";
                default -> "Review the pipeline card. ";
            });
        }
        return chatAnswer("next_step", text.toString().trim(), applications.stream()
                .map(application -> listItem("application", application.getId(), candidate.getFullName(),
                        application.getStatus(), application.getJob().getTitle(), "/pipeline"))
                .toList());
    }

    private Map<String, Object> compareCandidates(String lower) {
        List<Candidate> found = candidateRepository.findAll().stream()
                .filter(candidate -> lower.contains(candidate.getFullName().toLowerCase(Locale.ROOT)))
                .toList();
        if (found.size() < 2) {
            return chatAnswer("need_compare", "Name two candidates to compare, for example: compare Priya Shah and Meera Nair.", List.of());
        }
        JobOpening job = namedJob(lower);
        if (job == null) {
            job = bestJob(found.get(0));
        }
        Candidate left = found.get(0);
        Candidate right = found.get(1);
        if (job == null) {
            return chatAnswer("compare",
                    left.getFullName() + " has " + left.getExperienceYears() + " years in " + left.getLocation()
                            + ". " + right.getFullName() + " has " + right.getExperienceYears() + " years in " + right.getLocation() + ".",
                    List.of());
        }
        MatchResponse leftMatch = matchingService.preview(job, left);
        MatchResponse rightMatch = matchingService.preview(job, right);
        String winner = leftMatch.finalScore() >= rightMatch.finalScore() ? left.getFullName() : right.getFullName();
        return chatAnswer("compare",
                "For " + job.getTitle() + ", " + left.getFullName() + " is " + matchLabel(left, job) + " at " + leftMatch.finalScore()
                        + "% and " + right.getFullName() + " is " + matchLabel(right, job) + " at " + rightMatch.finalScore()
                        + "%. " + winner + " currently ranks higher. You still decide who moves forward.",
                List.of(
                        listItem("candidate", left.getId(), left.getFullName(), leftMatch.finalScore() + "% · " + matchLabel(left, job),
                                String.join(", ", leftMatch.matchedSkills()), "/candidates/" + left.getId()),
                        listItem("candidate", right.getId(), right.getFullName(), rightMatch.finalScore() + "% · " + matchLabel(right, job),
                                String.join(", ", rightMatch.matchedSkills()), "/candidates/" + right.getId())
                ));
    }

    private Map<String, Object> searchCandidates(String lower) {
        String location = List.of("bengaluru", "hyderabad", "pune", "chennai", "remote").stream()
                .filter(lower::contains)
                .findFirst()
                .orElse(null);
        List<Candidate> matches = candidateRepository.findAll().stream()
                .filter(Candidate::isActive)
                .filter(candidate -> location == null || nullToEmpty(candidate.getLocation()).toLowerCase(Locale.ROOT).contains(location))
                .filter(candidate -> candidate.getSkills().stream().anyMatch(skill -> lower.contains(skill.getName().toLowerCase(Locale.ROOT)))
                        || location != null && candidate.getSkills().stream().noneMatch(skill -> lower.contains("candidates with")))
                .toList();
        if (location == null) {
            matches = candidateRepository.findAll().stream()
                    .filter(Candidate::isActive)
                    .filter(candidate -> candidate.getSkills().stream().anyMatch(skill -> lower.contains(skill.getName().toLowerCase(Locale.ROOT)))
                            || lower.contains(candidate.getFullName().toLowerCase(Locale.ROOT)))
                    .toList();
        }
        return chatAnswer("search_candidates",
                matches.isEmpty() ? "I found no active candidates for that search." : "Here are the matching candidates.",
                matches.stream().map(candidate -> listItem("candidate", candidate.getId(), candidate.getFullName(),
                        nullToEmpty(candidate.getLocation()) + " · " + candidate.getExperienceYears() + " years · " + matchLabel(candidate, explicitJob(lower, null)),
                        candidate.getSkills().stream().map(skill -> skill.getName()).sorted().reduce((left, right) -> left + ", " + right).orElse("No skills"),
                        "/candidates/" + candidate.getId())).toList());
    }

    private Map<String, Object> pipelineDeskAnswer(String lower) {
        String status = null;
        if (containsAny(lower, "interview")) status = "INTERVIEW";
        else if (containsAny(lower, "shortlist")) status = "SHORTLISTED";
        else if (containsAny(lower, "selected")) status = "SELECTED";
        else if (containsAny(lower, "reject")) status = "REJECTED";
        else if (containsAny(lower, "screen")) status = "SCREENING";
        JobOpening job = namedJob(lower);
        String wanted = status;
        List<Application> applications = applicationRepository.findAll().stream()
                .filter(application -> job == null || application.getJob().getId().equals(job.getId()))
                .filter(application -> wanted == null || wanted.equals(application.getStatus()))
                .toList();
        String scope = (job == null ? "the pipeline" : job.getTitle()) + (wanted == null ? "" : " · " + wanted);
        return chatAnswer("pipeline_desk",
                applications.isEmpty() ? "No applications match " + scope + "." : "Here is " + scope + ".",
                applications.stream().map(application -> listItem("application", application.getId(),
                        application.getCandidate().getFullName(), application.getStatus(), application.getJob().getTitle(), "/pipeline")).toList());
    }

    private Map<String, Object> feedbackPrompt(Candidate candidate, String lower, JobOpening job) {
        List<Interview> interviews = scheduledInterviews(candidate, job);
        if (interviews.isEmpty()) {
            interviews = interviewRepository.findAll().stream()
                    .filter(interview -> interview.getApplication().getCandidate().getId().equals(candidate.getId()))
                    .filter(interview -> job == null || interview.getApplication().getJob().getId().equals(job.getId()))
                    .toList();
        }
        if (interviews.isEmpty()) {
            return chatAnswer("need_feedback_interview", candidate.getFullName() + " has no interview to record feedback against.", List.of());
        }
        String feedback = extractFeedback(lower);
        if (feedback.isBlank()) {
            return chatAnswer("need_feedback_text",
                    "Paste the interview feedback for " + candidate.getFullName() + ", and include a rating from 1 to 5. Example: feedback: strong React answers. rating 4",
                    List.of(listItem("candidate", candidate.getId(), candidate.getFullName(), "Interview feedback needed", "Open Interview", "/interviews")));
        }
        int rating = extractRating(lower);
        Interview interview = interviews.get(0);
        Map<String, Object> body = chatAnswer("confirm_feedback",
                "I can save feedback for " + candidate.getFullName() + " on " + interview.getApplication().getJob().getTitle()
                        + " with rating " + rating + ". Should I save it?",
                List.of());
        body.put("options", List.of(
                option("SAVE_FEEDBACK", "Save interview feedback", Map.of(
                        "interviewId", interview.getId(),
                        "feedback", feedback,
                        "rating", rating
                )),
                option("CANCEL", "Do not save yet", Map.of())
        ));
        return body;
    }

    private Map<String, Object> saveInterviewFeedback(Map<String, Object> payload) {
        InterviewResponse saved = interviewService.feedback(longValue(payload.get("interviewId")),
                new com.smartrecruitassistant.dto.InterviewFeedbackRequest(stringValue(payload.get("feedback")),
                        payload.get("rating") == null ? 3 : Integer.parseInt(String.valueOf(payload.get("rating")))));
        return chatAnswer("feedback_saved",
                "Saved interview feedback for " + saved.candidateName() + ". Status is now " + saved.status() + ".",
                List.of(listItem("interview", saved.id(), saved.candidateName(), saved.status(), saved.jobTitle(), "/interviews")));
    }

    private String extractFeedback(String lower) {
        int index = lower.indexOf("feedback:");
        if (index < 0) {
            return "";
        }
        return lower.substring(index + 9).replaceAll("rating\\s*[1-5]", "").trim();
    }

    private int extractRating(String lower) {
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("rating\\s*([1-5])").matcher(lower);
        return matcher.find() ? Integer.parseInt(matcher.group(1)) : 3;
    }

    private Map<String, Object> runAction(AssistantAction action) {
        String type = action.type().toUpperCase(Locale.ROOT);
        Map<String, Object> payload = action.payload() == null ? Map.of() : action.payload();
        return switch (type) {
            case "CANCEL" -> chatAnswer("cancelled", "Okay. I left the hiring records unchanged.", List.of());
            case "PROMPT_UPLOAD" -> chatAnswer("prompt_upload", "Use the upload button in the chat box and attach a PDF, DOCX or TXT file. I will decide whether it is a JD or a resume, then compare it with open roles.", List.of());
            case "LIST_JOBS" -> directAnswer("list jobs", "list jobs", null);
            case "LIST_CANDIDATES" -> directAnswer("list candidates", "list candidates", null);
            case "LIST_FOLLOW_UPS" -> followUpCards(false);
            case "SUGGEST_JOB" -> suggestionCards(jobService.require(longValue(payload.get("jobId"))));
            case "POST_JOB" -> postJob(payload);
            case "SCREEN_DRAFT" -> screenDraft(payload);
            case "SCREEN_JOB" -> screenExisting(longValue(payload.get("jobId")));
            case "START_SCREEN" -> startScreen(longValue(payload.get("jobId")));
            case "SEND_SCREENING_EMAILS" -> sendScreeningEmails(longValue(payload.get("jobId")));
            case "CHECK_SCREENING_EMAILS" -> checkScreeningEmails(longValue(payload.get("jobId")));
            case "CREATE_CANDIDATE" -> saveResumeCandidate(payload, null);
            case "SAVE_AND_APPLY" -> saveResumeCandidate(payload, longValue(payload.get("jobId")));
            case "COMPLETE_FOLLOW_UP" -> completeFollowUp(longValue(payload.get("followUpId")));
            case "CREATE_FOLLOW_UP" -> createFollowUp(payload);
            case "SCHEDULE_INTERVIEW" -> scheduleInterview(payload);
            case "SHOW_INTERVIEW_TIME" -> showInterviewTime(payload);
            case "RESCHEDULE_INTERVIEW" -> rescheduleInterview(payload);
            case "CANCEL_INTERVIEW" -> cancelInterview(payload);
            case "CHANGE_JOB_STATUS" -> changeJobStatus(payload);
            case "SAVE_FEEDBACK" -> saveInterviewFeedback(payload);
            case "MOVE_STAGE" -> moveStage(payload);
            default -> chatAnswer("unknown_action", "I could not run that option. Ask me again or pick another action.", List.of());
        };
    }

    private Map<String, Object> postJob(Map<String, Object> draft) {
        JobResponse job = screeningService.postDraft(draft);
        Map<String, Object> body = chatAnswer("job_posted",
                "Posted " + job.title() + " in " + job.location() + " on " + formatInstant(job.createdAt())
                        + ". Required skills: " + String.join(", ", job.requiredSkills())
                        + ". The job is open in the database.",
                List.of(listItem("job", job.id(), job.title(), job.status() + " · " + job.location() + " · posted " + formatInstant(job.createdAt()),
                        String.join(", ", job.requiredSkills()), "/jobs")));
        body.put("options", List.of(
                option("SCREEN_JOB", "Screen candidates for this job", Map.of("jobId", job.id())),
                option("START_SCREEN", "Start initial screen", Map.of("jobId", job.id())),
                option("LIST_JOBS", "Show all jobs", Map.of())
        ));
        return body;
    }

    private Map<String, Object> screenDraft(Map<String, Object> draft) {
        List<Map<String, Object>> ranking = screeningService.rankAgainstDraft(draft).stream().limit(8).toList();
        Map<String, Object> body = chatAnswer("screen_draft",
                "I compared active candidates with the draft role " + draft.get("title") + " and did not post the job.",
                ranking.stream().map(item -> listItem(
                        "candidate",
                        ((Number) item.get("candidateId")).longValue(),
                        String.valueOf(item.get("candidateName")),
                        item.get("finalScore") + "% · " + item.get("validationStatus"),
                        String.valueOf(item.get("validationReason")),
                        "/candidates/" + item.get("candidateId")
                )).toList());
        body.put("charts", List.of(Map.of(
                "kind", "bar",
                "title", "Draft role match",
                "labels", ranking.stream().map(item -> String.valueOf(item.get("candidateName"))).toList(),
                "values", ranking.stream().map(item -> item.get("finalScore")).toList()
        )));
        body.put("options", List.of(
                option("POST_JOB", "Post this job now", draft),
                option("CANCEL", "Stop here", Map.of())
        ));
        return body;
    }

    private Map<String, Object> screenExisting(Long jobId) {
        JobOpening job = jobService.require(jobId);
        List<MatchResponse> ranking = safeMatch(jobId).stream().limit(8).toList();
        Map<String, Object> body = chatAnswer("screen_job",
                "I compared active candidates with " + job.getTitle() + ". Review the ranked list, then start the initial screen if you want those applications created.",
                ranking.stream().map(match -> listItem(
                        "candidate",
                        match.candidateId(),
                        match.candidateName(),
                        match.finalScore() + "% · " + nullToEmpty(match.location()),
                        String.join(", ", match.matchedSkills()),
                        "/candidates/" + match.candidateId()
                )).toList());
        body.put("charts", List.of(Map.of(
                "kind", "bar",
                "title", "Candidate match",
                "labels", ranking.stream().map(MatchResponse::candidateName).toList(),
                "values", ranking.stream().map(MatchResponse::finalScore).toList()
        )));
        body.put("options", List.of(
                option("START_SCREEN", "Start initial screen", Map.of("jobId", jobId)),
                option("CANCEL", "Stop here", Map.of())
        ));
        return body;
    }

    private Map<String, Object> startScreen(Long jobId) {
        Map<String, Object> started = screeningService.startInitialScreen(jobId);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> candidates = (List<Map<String, Object>>) started.get("candidates");
        return chatAnswer("screen_started",
                "Initial screen is open for " + started.get("startedCount") + " validated candidates on " + started.get("jobTitle")
                        + ". The email assistant checked consent and sent " + started.get("emailsSent") + " screening invites.",
                candidates.stream().map(item -> listItem(
                        "candidate",
                        ((Number) item.get("candidateId")).longValue(),
                        String.valueOf(item.get("candidateName")),
                        String.valueOf(item.get("currentRound")),
                        String.valueOf(item.get("validationStatus")),
                        "/candidates/" + item.get("candidateId")
                )).toList());
    }

    private Map<String, Object> sendScreeningEmails(Long jobId) {
        JobOpening job = resolveJob(jobId, "");
        if (job == null) {
            return chatAnswer("need_job_email", "Open a job first, then I can send screening emails.", List.of());
        }
        Map<String, Object> result = emailAssistantService.sendScreeningInvites(job.getId());
        return chatAnswer("screening_emails_sent",
                "Email assistant sent " + result.get("sentCount") + " screening invites for " + result.get("jobTitle")
                        + ". " + result.get("alreadySentCount") + " were already sent and " + result.get("skippedCount")
                        + " were skipped after the consent and email checks.",
                emailCards(result));
    }

    private Map<String, Object> checkScreeningEmails(Long jobId) {
        JobOpening job = resolveJob(jobId, "");
        if (job == null) {
            return chatAnswer("need_job_email", "Open a job first, then I can check screening emails.", List.of());
        }
        Map<String, Object> queue = emailAssistantService.checkScreeningQueue(job.getId());
        return chatAnswer("screening_emails_checked",
                "For " + queue.get("jobTitle") + ", " + queue.get("readyCount") + " screening emails are ready, "
                        + queue.get("alreadySentCount") + " are already sent, and " + queue.get("skippedCount") + " were skipped.",
                emailCards(queue));
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> emailCards(Map<String, Object> queue) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (String key : List.of("sent", "ready", "alreadySent", "skipped")) {
            Object raw = queue.get(key);
            if (!(raw instanceof List<?> rows)) {
                continue;
            }
            for (Object row : rows) {
                if (row instanceof Map<?, ?> map) {
                    Map<String, Object> item = (Map<String, Object>) map;
                    items.add(listItem(
                            "email",
                            item.get("candidateId") instanceof Number number ? number.longValue() : 0L,
                            String.valueOf(item.get("candidateName")),
                            String.valueOf(item.get("email") == null ? item.get("recipient") : item.get("email")),
                            String.valueOf(item.get("reason") == null ? item.get("status") : item.get("reason")),
                            "/email-assistant"
                    ));
                }
            }
        }
        return items.stream().limit(8).toList();
    }

    private Map<String, Object> saveResumeCandidate(Map<String, Object> payload, Long jobId) {
        String email = stringValue(payload.get("email"));
        String name = stringValue(payload.get("candidateName"));
        if (email.isBlank()) {
            Map<String, Object> body = chatAnswer("need_email",
                    "I extracted the resume, but there is no email. I cannot save the candidate until an email is available.",
                    List.of());
            body.put("options", List.of(option("CANCEL", "Keep the preview only", Map.of())));
            return body;
        }
        Candidate existing = candidateRepository.findByEmailIgnoreCase(email).orElse(null);
        Long candidateId;
        if (existing != null) {
            candidateId = existing.getId();
        } else {
            @SuppressWarnings("unchecked")
            List<String> skills = ((List<?>) payload.getOrDefault("skills", List.of("Communication"))).stream().map(String::valueOf).toList();
            if (skills.isEmpty()) {
                skills = List.of("Communication");
            }
            candidateId = candidateService.create(new CandidateRequest(
                    name.isBlank() ? "Uploaded candidate" : name,
                    email,
                    null,
                    stringValue(payload.get("location")).isBlank() ? "Bengaluru" : stringValue(payload.get("location")),
                    payload.get("experienceYears") instanceof Number number ? BigDecimal.valueOf(number.doubleValue()) : new BigDecimal("2"),
                    null,
                    "AVAILABLE",
                    true,
                    "EMAIL",
                    "Created from an uploaded resume by the AI assistant.",
                    skills
            )).id();
        }
        if (jobId != null) {
            applicationService.create(new ApplicationRequest(candidateId, jobId, "AI_UPLOAD"));
        }
        Map<String, Object> body = chatAnswer("candidate_saved",
                (existing == null ? "Saved " : "Found existing profile ") + name + " in the candidate database."
                        + (jobId == null ? "" : " I also created an application for the matched role."),
                List.of(listItem("candidate", candidateId, name, email, "Open profile", "/candidates/" + candidateId)));
        return body;
    }

    private Map<String, Object> completeFollowUp(Long id) {
        FollowUpResponse completed = followUpService.complete(id);
        return chatAnswer("follow_up_completed",
                "Completed \"" + completed.title() + "\" for " + completed.candidateName() + ".",
                List.of(listItem("followup", completed.id(), completed.title(), completed.candidateName(), "Completed", "/follow-ups")));
    }

    private Map<String, Object> createFollowUp(Map<String, Object> payload) {
        Long candidateId = longValue(payload.get("candidateId"));
        String title = stringValue(payload.get("title"));
        FollowUpResponse created = followUpService.create(new FollowUpRequest(
                candidateId,
                null,
                null,
                title.isBlank() ? "Recruiter follow-up" : title,
                "Created by the AI assistant",
                Instant.now().plus(1, ChronoUnit.DAYS)
        ));
        return chatAnswer("follow_up_created",
                "Created a follow-up for " + created.candidateName() + ", due tomorrow.",
                List.of(listItem("followup", created.id(), created.title(), created.candidateName(), "Pending", "/follow-ups")));
    }

    private Map<String, Object> followUpCards() {
        return followUpCards(false);
    }

    private Map<String, Object> followUpCards(boolean overdueOnly) {
        List<FollowUpResponse> items = followUpService.list(null).stream()
                .filter(item -> !overdueOnly || item.overdue())
                .toList();
        String answer = items.isEmpty()
                ? (overdueOnly ? "There are no overdue follow-ups." : "There are no follow-ups yet.")
                : (overdueOnly ? "Here are the overdue follow-ups." : "Here are the follow-ups.");
        return chatAnswer("list_follow_ups", answer,
                items.stream().map(item -> listItem(
                        "followup",
                        item.id(),
                        item.title(),
                        item.candidateName() + " · " + (item.overdue() ? "Overdue" : item.status()),
                        item.dueAt() == null ? "" : item.dueAt().toString(),
                        "/follow-ups"
                )).toList());
    }

    private Map<String, Object> suggestionCards(JobOpening job) {
        Map<String, Object> ranking = suggestionAnswer(job, "suggest_candidates");
        @SuppressWarnings("unchecked")
        List<MatchResponse> matches = (List<MatchResponse>) ranking.getOrDefault("suggestions", List.of());
        return chatAnswer("suggest_candidates", String.valueOf(ranking.get("answer")), matches.stream()
                .map(match -> listItem(
                        "candidate",
                        match.candidateId(),
                        match.candidateName(),
                        match.finalScore() + "% · " + nullToEmpty(match.location()),
                        String.join(", ", match.matchedSkills()),
                        "/candidates/" + match.candidateId()
                ))
                .toList());
    }

    private Map<String, Object> option(String type, String label, Map<String, Object> payload) {
        Map<String, Object> option = new LinkedHashMap<>();
        option.put("type", type);
        option.put("label", label);
        option.put("payload", payload);
        return option;
    }

    private Map<String, Object> barChart(String title, List<Map<String, Object>> matches) {
        Map<String, Object> chart = new LinkedHashMap<>();
        chart.put("kind", "bar");
        chart.put("title", title);
        chart.put("labels", matches.stream().map(item -> String.valueOf(item.get("jobTitle"))).toList());
        chart.put("values", matches.stream().map(item -> item.get("score")).toList());
        return chart;
    }

    private String extractDescription(String question) {
        String lower = question.toLowerCase(Locale.ROOT);
        for (String marker : List.of("description:", "jd:", "job description:")) {
            int index = lower.indexOf(marker);
            if (index >= 0) {
                return question.substring(index + marker.length()).trim();
            }
        }
        int colon = question.indexOf(':');
        if (colon >= 0 && colon < question.length() - 12) {
            return question.substring(colon + 1).trim();
        }
        return question.replaceAll("(?i)(please )?(post|create|publish|open)( a)? job", "").trim();
    }

    private String extractTitle(String question) {
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("(?i)(?:post|create|publish|open)(?: a)? job(?: for| called|:)?\\s+([A-Za-z][A-Za-z0-9 +/#.-]{2,60}?)(?=\\s+(?:with|description|jd|in)\\b|:|$)")
                .matcher(question);
        if (matcher.find()) {
            String title = matcher.group(1).trim();
            if (!title.toLowerCase(Locale.ROOT).startsWith("with") && !title.toLowerCase(Locale.ROOT).startsWith("description")) {
                return title;
            }
        }
        return "";
    }

    private String extractLocation(String question) {
        String lower = question.toLowerCase(Locale.ROOT);
        if (lower.contains("remote")) return "Remote";
        if (lower.contains("bengaluru") || lower.contains("bangalore")) return "Bengaluru";
        if (lower.contains("hyderabad")) return "Hyderabad";
        if (lower.contains("pune")) return "Pune";
        if (lower.contains("chennai")) return "Chennai";
        return "";
    }

    private Long longValue(Object value) {
        if (value == null) return null;
        if (value instanceof Number number) return number.longValue();
        return Long.valueOf(String.valueOf(value));
    }

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private Map<String, Object> directAnswer(String question, String lower, JobOpening job) {
        if (isGreeting(lower)) {
            return chatAnswer("greeting", "Hi. I can fetch jobs, candidates, interviews, or help you screen a role. What should I pull up?", List.of());
        }
        if (containsAny(lower, "thank", "thanks")) {
            return chatAnswer("thanks", "You're welcome. Tell me what you want to fetch next.", List.of());
        }
        if (isListRequest(lower) && containsAny(lower, "job", "jobs", "work", "opening", "openings", "role", "roles")) {
            List<Map<String, Object>> items = jobOpeningRepository.findAll().stream()
                    .sorted((left, right) -> right.getCreatedAt().compareTo(left.getCreatedAt()))
                    .map(item -> listItem(
                            "job",
                            item.getId(),
                            item.getTitle(),
                            item.getStatus() + " · " + nullToEmpty(item.getLocation()) + " · posted " + formatInstant(item.getCreatedAt()),
                            item.getMinExperience() + "+ years · " + item.getJobSkills().stream()
                                    .filter(skill -> skill.isRequired())
                                    .map(skill -> skill.getSkill().getName())
                                    .reduce((a, b) -> a + ", " + b)
                                    .orElse("No required skills"),
                            "/jobs"
                    ))
                    .toList();
            return chatAnswer("list_jobs", "Here are the current jobs.", items);
        }
        if (isListRequest(lower) && containsAny(lower, "candidate", "candidates", "people", "talent", "profile", "profiles")) {
            List<Map<String, Object>> items = candidateRepository.findAll().stream()
                    .filter(candidate -> candidate.isActive())
                    .map(candidate -> listItem(
                            "candidate",
                            candidate.getId(),
                            candidate.getFullName(),
                            nullToEmpty(candidate.getLocation()) + " · " + candidate.getExperienceYears() + " years · " + matchLabel(candidate, explicitJob(lower, null)),
                            candidate.getSkills().stream().map(skill -> skill.getName()).sorted()
                                    .reduce((a, b) -> a + ", " + b)
                                    .orElse("No skills listed"),
                            "/candidates/" + candidate.getId()
                    ))
                    .toList();
            return chatAnswer("list_candidates", "Here are the active candidates with match level.", items);
        }
        Candidate named = findCandidate(lower);
        if (named != null && containsAny(lower, "history", "round", "selected", "journey", "profile", "interview")) {
            Map<String, Object> body = candidateJourneyAnswer(named);
            body.put("items", List.of(listItem(
                    "candidate",
                    named.getId(),
                    named.getFullName(),
                    nullToEmpty(named.getLocation()) + " · " + named.getExperienceYears() + " years",
                    "Open profile, rounds and interview history",
                    "/candidates/" + named.getId()
            )));
            return body;
        }
        if (isListRequest(lower) && containsAny(lower, "interview", "interviews")) {
            List<Map<String, Object>> items = interviewRepository.findAll().stream()
                    .map(interview -> listItem(
                            "interview",
                            interview.getId(),
                            interview.getApplication().getCandidate().getFullName(),
                            interview.getRoundName() + " · " + interview.getStatus() + " · " + formatInstant(interview.getScheduledAt()),
                            interview.getApplication().getJob().getTitle() + " · " + interview.getInterviewerName(),
                            "/interviews"
                    ))
                    .toList();
            return chatAnswer("list_interviews", items.isEmpty() ? "There are no interviews yet." : "Here are the interviews.", items);
        }
        if (isListRequest(lower) && containsAny(lower, "application", "applications", "pipeline")) {
            List<Map<String, Object>> items = applicationRepository.findAll().stream()
                    .map(application -> listItem(
                            "application",
                            application.getId(),
                            application.getCandidate().getFullName(),
                            application.getStatus(),
                            application.getJob().getTitle(),
                            "/pipeline"
                    ))
                    .toList();
            return chatAnswer("list_applications", "Here is the current pipeline.", items);
        }
        if (containsAny(lower, "who should", "review first", "strongest", "best candidate", "suggest candidate", "rank candidate") && job != null) {
            List<MatchResponse> ranking = safeMatch(job.getId()).stream().limit(5).toList();
            String text = ranking.isEmpty()
                    ? "I could not rank candidates for " + job.getTitle() + " yet."
                    : "For " + job.getTitle() + ", start with " + ranking.get(0).candidateName() + ".";
            Map<String, Object> body = chatAnswer("suggest_candidates", text, ranking.stream()
                    .map(match -> listItem(
                            "candidate",
                            match.candidateId(),
                            match.candidateName(),
                            match.finalScore() + "% · " + nullToEmpty(match.location()),
                            String.join(", ", match.matchedSkills()),
                            "/candidates/" + match.candidateId()
                    ))
                    .toList());
            body.put("suggestions", ranking);
            return body;
        }
        return null;
    }

    private boolean isListRequest(String lower) {
        return containsAny(lower, "list", "fetch", "show", "get", "give me", "what are", "which", "all ");
    }

    private Map<String, Object> chatAnswer(String intent, String text, List<Map<String, Object>> items) {
        Map<String, Object> body = answer(intent, text, List.of(), List.of());
        body.put("items", items);
        body.put("llmReady", llmGateway.ready());
        body.put("provider", llmGateway.status().get("provider"));
        body.put("chatModel", llmGateway.status().get("chatModel"));
        return body;
    }

    private Map<String, Object> listItem(String kind, Long id, String title, String subtitle, String detail, String href) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("kind", kind);
        item.put("id", id);
        item.put("title", title);
        item.put("subtitle", subtitle);
        item.put("detail", detail);
        item.put("href", href);
        return item;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private Map<String, Object> ruleAnswer(String question, String lower, JobOpening job) {
        if (isGreeting(lower)) {
            return answer("greeting", greet(), List.of(), starterPrompts());
        }
        if (containsAny(lower, "thank", "thanks")) {
            return answer("thanks", "You're welcome. I can keep helping with screening, candidate questions, interviews, follow-ups or the matching model. What should we look at next?", List.of(), starterPrompts());
        }
        if (containsAny(lower, "what can you", "who are you", "help me", "how do you work", "what do you do")) {
            return answer("help", helpText(), List.of(), starterPrompts());
        }
        if (containsAny(lower, "screen", "job description", "jd", "validate candidate", "initial screen")) {
            return answer("screening", screeningHelp(), List.of(), List.of(
                    "Suggest candidates for the latest job",
                    "How many candidates are active?",
                    "What is the matching model status?"
            ));
        }
        if (containsAny(lower, "suggest", "recommend", "best candidate", "who should", "rank", "top candidate", "shortlist")) {
            return suggestionAnswer(job, "suggest_candidates");
        }
        if (containsAny(lower, "drop", "drop-off", "drop off", "funnel", "conversion")) {
            return dropOffAnswer();
        }
        if (containsAny(lower, "model", "onnx", "train", "retrain", "f1", "accuracy")) {
            return modelAnswer();
        }
        if (containsAny(lower, "follow-up", "follow up", "overdue")) {
            return followUpAnswer();
        }

        Candidate named = findCandidate(lower);
        if (named != null) {
            if (containsAny(lower, "history", "round", "selected", "journey", "profile", "interview")) {
                return candidateJourneyAnswer(named);
            }
            if (job != null) {
                return candidateAnswer(job, named);
            }
        }
        if (containsAny(lower, "interview")) {
            return interviewAnswer();
        }
        if (containsAny(lower, "how many", "pipeline", "summary", "dashboard", "status", "open jobs", "active candidates")) {
            return summaryAnswer();
        }
        if (job != null && containsAny(lower, job.getTitle().toLowerCase(Locale.ROOT), "job", "role", "opening")) {
            return suggestionAnswer(job, "job_suggestions");
        }
        return generalAnswer(question, job);
    }

    @Transactional
    public Map<String, Object> suggestions(Long jobId) {
        JobOpening job = resolveJob(jobId, "");
        return suggestionAnswer(job, "suggest_candidates");
    }

    private Map<String, Object> suggestionAnswer(JobOpening job, String intent) {
        if (job == null) {
            return answer(intent, "I can rank people as soon as there is an open job. Create a role first, or upload a job description on this page, and I will compare every active candidate against it. After that I can tell you who looks strongest and why.", List.of(), List.of(
                    "How many active jobs do we have?",
                    "What is the matching model status?"
            ));
        }
        List<MatchResponse> matches = matchingService.matchJob(job.getId(), false).stream().limit(5).toList();
        StringBuilder text = new StringBuilder();
        text.append("Here is a practical shortlist for ").append(job.getTitle()).append(". ");
        text.append("I ranked these profiles with the explainable Java score and the ONNX matching model. ");
        text.append("This is advice for your review, not an automatic hiring decision.");
        if (!matches.isEmpty()) {
            MatchResponse top = matches.get(0);
            text.append(" The strongest current suggestion is ").append(top.candidateName())
                    .append(" at ").append(top.finalScore()).append("%. ")
                    .append(top.explanation());
        } else {
            text.append(" I could not find consented active candidates for this role yet.");
        }
        return answer(intent, text.toString(), matches, List.of(
                "Why is there a drop-off before interviews?",
                "What is the matching model status?",
                "How many interviews are scheduled?"
        ));
    }

    private Map<String, Object> dropOffAnswer() {
        Map<String, Object> insights = dashboardService.insights();
        @SuppressWarnings("unchecked")
        Map<String, Object> drop = (Map<String, Object>) insights.get("dropOff");
        String text = "The main drop-off I can see is between " + drop.get("from") + " and " + drop.get("to")
                + ", at " + drop.get("dropPercent") + "%. " + drop.get("explanation")
                + " A useful next step is to review the candidates stuck before interviews, confirm availability, and schedule the next round only for people you still want to move forward.";
        return answer("drop_off", text, List.of(), List.of("Suggest candidates for the latest job", "Show overdue follow-ups"));
    }

    private Map<String, Object> modelAnswer() {
        TrainedModel last = onnxMatchPredictor.getLastTraining();
        StringBuilder text = new StringBuilder();
        text.append("The matching model runs inside this application with ONNX Runtime. ");
        text.append(onnxMatchPredictor.isOnnxReady() ? "The active model is " : "ONNX is not ready, so ranking is using fallback coefficients from ");
        text.append(onnxMatchPredictor.getModelName()).append(". ");
        if (last != null) {
            text.append("The latest retrain used ").append(last.rows()).append(" rows and reached F1 ")
                    .append(last.f1()).append(". That retrain happened because ").append(modelTrainingService.getLastReason()).append(". ");
        }
        text.append("The model estimates shortlist probability. It never rejects or selects a candidate on its own.");
        return answer("model_status", text.toString(), List.of(), List.of("Suggest the best candidates", "Show pipeline summary"));
    }

    private Map<String, Object> followUpAnswer() {
        DashboardSummary summary = dashboardService.summary();
        String text = "You currently have " + summary.pendingFollowUps() + " pending follow-ups, and "
                + summary.overdueFollowUps() + " of them are overdue. "
                + "I would clear the overdue items first so candidates do not go quiet, then continue sourcing. "
                + "Open Follow-ups if you want to complete a task now.";
        return answer("follow_ups", text, List.of(), List.of("Why is there a drop-off?", "Suggest candidates"));
    }

    private Map<String, Object> interviewAnswer() {
        DashboardSummary summary = dashboardService.summary();
        String text = "There are " + summary.scheduledInterviews() + " scheduled interviews right now. "
                + "You can open Interview to reschedule, cancel or add feedback. "
                + "If you want, I can also suggest who should move into the next interview round.";
        return answer("interviews", text, List.of(), List.of("Suggest candidates for interview", "Show pipeline summary"));
    }

    private Map<String, Object> summaryAnswer() {
        DashboardSummary summary = dashboardService.summary();
        String text = "Here is the current hiring picture. You have " + summary.activeJobs() + " open jobs, "
                + summary.totalCandidates() + " active candidates, " + summary.totalApplications()
                + " applications, " + summary.shortlistedCandidates() + " people shortlisted or further along, and "
                + summary.selectedCandidates() + " selected. I can go deeper on any one of those numbers.";
        return answer("summary", text, List.of(), List.of("Suggest candidates", "What caused the drop-off?"));
    }

    private Map<String, Object> candidateAnswer(JobOpening job, Candidate candidate) {
        List<MatchResponse> matches = matchingService.matchJob(job.getId(), false);
        MatchResponse match = matches.stream()
                .filter(item -> item.candidateId().equals(candidate.getId()))
                .findFirst()
                .orElse(null);
        if (match == null) {
            return answer("candidate", candidate.getFullName() + " is in the talent database, but this profile is not in the current match list for "
                    + job.getTitle() + ". That usually means the person is inactive or has not given consent to contact. I can still talk about other candidates for this role.",
                    List.of(), List.of("Suggest candidates for " + job.getTitle()));
        }
        String text = candidate.getFullName() + " is a " + candidate.getExperienceYears() + "-year profile in "
                + candidate.getLocation() + ". For " + job.getTitle() + ", the combined score is "
                + match.finalScore() + "%, made from a rule score of " + match.ruleScore()
                + "% and an ONNX shortlist probability of " + Math.round(match.mlProbability() * 100) + "%. "
                + match.explanation() + " You decide whether this person should move to the next round.";
        return answer("candidate", text, List.of(match), List.of("Suggest other candidates", "Show interview history for " + candidate.getFullName()));
    }

    private Map<String, Object> candidateJourneyAnswer(Candidate candidate) {
        var journey = screeningService.journey(candidate.getId());
        String selected = journey.rounds().stream()
                .filter(round -> "SELECTED".equals(round.toStatus()))
                .map(round -> round.jobTitle())
                .findFirst()
                .orElse(null);
        StringBuilder text = new StringBuilder();
        text.append(candidate.getFullName()).append(" is based in ").append(candidate.getLocation())
                .append(" with ").append(candidate.getExperienceYears()).append(" years of experience. ");
        text.append("The current round is ").append(journey.currentRound()).append(". ");
        if (selected != null) {
            text.append("This candidate was selected for ").append(selected).append(". ");
        } else {
            text.append("This candidate has not been marked selected yet. ");
        }
        if (journey.rounds().isEmpty()) {
            text.append("There are no recorded hiring rounds. ");
        } else {
            text.append("Recorded rounds: ");
            text.append(journey.rounds().stream()
                    .map(round -> round.jobTitle() + " / " + round.roundLabel())
                    .distinct()
                    .reduce((left, right) -> left + "; " + right)
                    .orElse("none"));
            text.append(". ");
        }
        if (journey.interviews().isEmpty()) {
            text.append("No interviews are recorded for this profile yet.");
        } else {
            text.append("Interview history: ");
            text.append(journey.interviews().stream()
                    .map(item -> item.roundName() + " with " + item.interviewerName() + " for " + item.jobTitle() + " (" + item.status() + ")")
                    .reduce((left, right) -> left + "; " + right)
                    .orElse("none"));
            text.append(".");
        }
        return answer("candidate_journey", text.toString(), List.of(), List.of(
                "How does " + candidate.getFullName() + " match the latest job?",
                "Suggest candidates"
        ));
    }

    private Map<String, Object> generalAnswer(String question, JobOpening job) {
        DashboardSummary summary = dashboardService.summary();
        StringBuilder text = new StringBuilder();
        text.append("I can answer that from the hiring workspace rather than guessing. ");
        text.append("You asked: \"").append(question).append("\". ");
        text.append("Right now there are ").append(summary.activeJobs()).append(" open jobs and ")
                .append(summary.totalCandidates()).append(" active candidates. ");
        if (job != null) {
            text.append("The latest open role I can use as context is ").append(job.getTitle()).append(". ");
        }
        text.append("If you want a specific answer, ask me to screen a JD, rank candidates, explain a person's fit, review interviews, check follow-ups, or describe the matching model. ");
        text.append("I will keep the explanation plain and leave the hiring decision with you.");
        return answer("general", text.toString(), List.of(), starterPrompts());
    }

    private String greet() {
        return "Hello. I am your recruiting assistant. Ask me anything about candidates, jobs, screening, interviews or the matching model, and I will answer in plain language using the live hiring data. I suggest and explain; you make the hiring decision.";
    }

    private String helpText() {
        return "I am the HR operations assistant. I can post jobs, search candidates, show match levels, screen a JD, send screening emails, move pipeline stages, schedule or cancel interviews, create follow-ups, and summarise today's hiring queue. I ask before I change a record. Recruiters still make the hire or reject decision.";
    }

    private String screeningHelp() {
        return "To screen a role, enter the job title, paste or upload the job description, then choose Fetch and validate candidates. I will read the JD, find the required skills and experience, check every active candidate, and mark each person as validated, needs review, or blocked. After you review the list, start the initial screen. Then click a candidate to see profile details, the rounds they reached, whether they were selected, and their interview history.";
    }

    private List<String> starterPrompts() {
        return List.of(
                "Who should I review first?",
                "How do I screen a job description?",
                "Why is there a drop-off before interviews?",
                "What is the matching model status?"
        );
    }

    private boolean isDateQuestion(String lower) {
        String cleaned = lower.replace("?", "").trim();
        return cleaned.equals("today")
                || cleaned.equals("date")
                || cleaned.equals("what date")
                || cleaned.equals("what the date")
                || cleaned.equals("what's the date")
                || cleaned.equals("whats the date")
                || containsAny(cleaned, "today's date", "todays date", "current date", "what day is it", "what is the date", "what's today", "whats today");
    }

    private String dateAnswer(String lower) {
        if (containsAny(lower, "time")) {
            return "Today is " + todayLabel() + ".";
        }
        return "Today is " + todayLabel() + ".";
    }

    private String todayLabel() {
        return ZonedDateTime.now(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy, h:mm a z"));
    }

    private String formatInstant(Instant instant) {
        if (instant == null) {
            return todayLabel();
        }
        return instant.atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("d MMMM yyyy, h:mm a z"));
    }

    private boolean isGreeting(String lower) {
        return lower.equals("hi") || lower.equals("hello") || lower.equals("hey")
                || lower.startsWith("hi ") || lower.startsWith("hello ") || lower.startsWith("hey ")
                || containsAny(lower, "good morning", "good afternoon", "good evening");
    }

    private JobOpening resolveJob(Long jobId, String lower) {
        if (jobId != null) {
            return jobOpeningRepository.findById(jobId).orElse(null);
        }
        List<JobOpening> jobs = jobOpeningRepository.findAll();
        for (JobOpening job : jobs) {
            if (containsTitle(lower, job.getTitle())) {
                return job;
            }
        }
        return jobOpeningRepository.findFirstByStatusOrderByCreatedAtDesc("OPEN");
    }

    private boolean isMatchLevelRequest(String lower) {
        return containsAny(lower, "match level", "match levels", "fit level", "matching level");
    }

    private boolean isScheduleRequest(String lower) {
        if (isRescheduleRequest(lower) || lower.contains("scheduled")) {
            return false;
        }
        return lower.startsWith("schedule ")
                || (lower.matches(".*\\bschedule\\b.*") && containsAny(lower, "interview", "interfview", "round"));
    }

    private boolean isSuggestRequest(String lower) {
        return containsAny(lower, "who should i review", "review first", "suggest candidate", "suggest candidates", "best candidate", "rank candidate", "shortlist for");
    }

    private boolean isFollowUpListRequest(String lower) {
        return containsAny(lower, "follow-up", "follow up", "followups")
                && (isListRequest(lower) || containsAny(lower, "overdue", "pending", "show", "list"));
    }

    private boolean isStageMoveRequest(String lower) {
        if (isListRequest(lower) || containsAny(lower, "who was", "who is in", "list selected", "list rejected")) {
            return false;
        }
        return containsAny(lower, "shortlist", "short list", "reject", "select", "move to", "move ")
                && (findCandidate(lower) != null || containsAny(lower, "candidate", "him", "her"));
    }

    private boolean isConfirm(String lower) {
        return lower.matches("yes|yep|yeah|do it|go ahead|ok|okay|confirm|please|schedule it|please schedule|can you schedule\\??|reschedule it|please reschedule|cancel it|close it|create it|yes,? schedule.*|yes please");
    }

    private boolean isInterviewTimeRequest(String lower, List<AssistantAskRequest.ChatTurn> history) {
        String cleaned = lower.replace("?", "").trim();
        if (cleaned.equals("when") || cleaned.equals("when?") || cleaned.equals("what time") || cleaned.equals("which time")) {
            return true;
        }
        return containsAny(cleaned, "when is", "when was", "what time", "which time", "interview time", "scheduled for", "when the interview", "when priya", "when is the interview")
                && (containsAny(cleaned, "interview", "scheduled", "slot", "round") || findCandidate(cleaned) != null || candidateFromHistory(history) != null);
    }

    private boolean isRescheduleRequest(String lower) {
        return containsAny(lower, "reschedule", "re-schedule", "move the interview", "change the interview", "new interview time");
    }

    private Map<String, Object> matchLevelAnswer(String lower, List<AssistantAskRequest.ChatTurn> history, JobOpening job) {
        JobOpening target = job != null ? job : explicitJob(lower, history);
        List<Candidate> candidates = candidateRepository.findAll().stream().filter(Candidate::isActive).toList();
        StringBuilder text = new StringBuilder(target == null
                ? "Match level for each active candidate, using the best open role:"
                : "Match level for each active candidate against " + target.getTitle() + ":");
        List<Map<String, Object>> items = new ArrayList<>();
        for (Candidate candidate : candidates) {
            JobOpening scoredJob = target;
            MatchResponse match;
            if (scoredJob == null) {
                scoredJob = bestJob(candidate);
                match = scoredJob == null ? null : matchingService.preview(scoredJob, candidate);
            } else {
                match = matchingService.preview(scoredJob, candidate);
            }
            String level = match == null ? "UNSCORED" : matchLevel(match.finalScore());
            String detail = match == null
                    ? "No open role to score"
                    : level + " · " + Math.round(match.finalScore()) + "% · " + scoredJob.getTitle();
            text.append("\n- ").append(candidate.getFullName()).append(": ").append(level);
            if (match != null && target == null) {
                text.append(" for ").append(scoredJob.getTitle());
            }
            items.add(listItem(
                    "candidate",
                    candidate.getId(),
                    candidate.getFullName(),
                    nullToEmpty(candidate.getLocation()) + " · " + candidate.getExperienceYears() + " years · " + level,
                    detail,
                    "/candidates/" + candidate.getId()
            ));
        }
        return chatAnswer("match_levels", text.toString(), items);
    }

    private String matchLabel(Candidate candidate, JobOpening job) {
        if (job != null) {
            MatchResponse match = matchingService.preview(job, candidate);
            return matchLevel(match.finalScore()) + " · " + Math.round(match.finalScore()) + "%";
        }
        JobOpening best = bestJob(candidate);
        if (best == null) {
            return "UNSCORED";
        }
        MatchResponse match = matchingService.preview(best, candidate);
        return matchLevel(match.finalScore()) + " · " + best.getTitle();
    }

    private JobOpening bestJob(Candidate candidate) {
        JobOpening best = null;
        double bestScore = -1;
        for (JobOpening job : jobOpeningRepository.findAll()) {
            if (!"OPEN".equals(job.getStatus())) {
                continue;
            }
            double score = matchingService.preview(job, candidate).finalScore();
            if (score > bestScore) {
                bestScore = score;
                best = job;
            }
        }
        return best;
    }

    private String matchLevel(double score) {
        if (score >= 75) {
            return "STRONG";
        }
        if (score >= 55) {
            return "REVIEW";
        }
        return "WEAK";
    }

    private JobOpening explicitJob(String lower, List<AssistantAskRequest.ChatTurn> history) {
        JobOpening named = namedJob(lower);
        if (named != null) {
            return named;
        }
        if (history == null) {
            return null;
        }
        for (int index = history.size() - 1; index >= 0; index--) {
            String content = history.get(index).content();
            if (content == null) {
                continue;
            }
            JobOpening fromHistory = namedJob(content.toLowerCase(Locale.ROOT));
            if (fromHistory != null) {
                return fromHistory;
            }
        }
        return null;
    }

    private JobOpening namedJob(String lower) {
        return jobOpeningRepository.findAll().stream()
                .filter(job -> containsTitle(lower, job.getTitle()))
                .findFirst()
                .orElse(null);
    }

    private boolean containsTitle(String lower, String title) {
        if (title == null || title.isBlank()) {
            return false;
        }
        return java.util.regex.Pattern
                .compile("\\b" + java.util.regex.Pattern.quote(title.toLowerCase(Locale.ROOT)) + "\\b")
                .matcher(lower)
                .find();
    }

    private AssistantAction pendingConfirmation(AssistantAskRequest request, String lower) {
        if (!isConfirm(lower) || request.history() == null || request.history().isEmpty()) {
            return null;
        }
        String lastAssistant = "";
        String lastUser = "";
        for (int index = request.history().size() - 1; index >= 0; index--) {
            AssistantAskRequest.ChatTurn turn = request.history().get(index);
            if (lastAssistant.isBlank() && "assistant".equals(turn.role())) {
                lastAssistant = turn.content() == null ? "" : turn.content();
            } else if (lastUser.isBlank() && "user".equals(turn.role())) {
                lastUser = turn.content() == null ? "" : turn.content();
            }
            if (!lastAssistant.isBlank() && !lastUser.isBlank()) {
                break;
            }
        }
        String context = (lastAssistant + " " + lastUser).toLowerCase(Locale.ROOT);
        if (lastAssistant.toLowerCase(Locale.ROOT).contains("which role should i schedule")
                || lastAssistant.toLowerCase(Locale.ROOT).contains("should i schedule")) {
            Candidate candidate = findCandidate(context);
            JobOpening job = namedJob(context);
            if (candidate != null && job != null) {
                return new AssistantAction("SCHEDULE_INTERVIEW", Map.of(
                        "candidateId", candidate.getId(),
                        "jobId", job.getId()
                ));
            }
            if (candidate != null && lastAssistant.toLowerCase(Locale.ROOT).contains("which role should i schedule")) {
                return new AssistantAction("SCHEDULE_INTERVIEW", Map.of("candidateId", candidate.getId()));
            }
        }
        if (lastAssistant.toLowerCase(Locale.ROOT).contains("should i reschedule")) {
            Interview interview = interviewFromContext(context);
            Instant when = parseRequestedTime(lastUser.toLowerCase(Locale.ROOT), interview == null ? null : interview.getScheduledAt());
            if (interview != null) {
                return new AssistantAction("RESCHEDULE_INTERVIEW", Map.of(
                        "interviewId", interview.getId(),
                        "scheduledAt", when.toString()
                ));
            }
        }
        if (lastAssistant.toLowerCase(Locale.ROOT).contains("should i cancel")) {
            Interview interview = interviewFromContext(context);
            if (interview != null) {
                return new AssistantAction("CANCEL_INTERVIEW", Map.of("interviewId", interview.getId()));
            }
        }
        if (lastAssistant.toLowerCase(Locale.ROOT).contains("should i close")
                || lastAssistant.toLowerCase(Locale.ROOT).contains("should i reopen")
                || lastAssistant.toLowerCase(Locale.ROOT).contains("should i hold")) {
            JobOpening job = namedJob(context);
            if (job != null) {
                String status = lastAssistant.toLowerCase(Locale.ROOT).contains("reopen") ? "OPEN"
                        : lastAssistant.toLowerCase(Locale.ROOT).contains("hold") ? "ON_HOLD" : "CLOSED";
                return new AssistantAction("CHANGE_JOB_STATUS", Map.of("jobId", job.getId(), "status", status));
            }
        }
        if (lastAssistant.toLowerCase(Locale.ROOT).contains("should i create it")) {
            Candidate candidate = findCandidate(context);
            if (candidate != null) {
                return new AssistantAction("CREATE_FOLLOW_UP", Map.of(
                        "candidateId", candidate.getId(),
                        "title", "Follow up with " + candidate.getFullName()
                ));
            }
        }
        if (lastAssistant.toLowerCase(Locale.ROOT).contains("should i move")) {
            Candidate candidate = findCandidate(context);
            JobOpening job = namedJob(context);
            String status = statusFromText(context);
            if (candidate != null && job != null && status != null) {
                return new AssistantAction("MOVE_STAGE", Map.of(
                        "candidateId", candidate.getId(),
                        "jobId", job.getId(),
                        "status", status
                ));
            }
        }
        return null;
    }

    private Map<String, Object> schedulePrompt(String lower, List<AssistantAskRequest.ChatTurn> history, JobOpening namedJob) {
        Candidate candidate = findCandidate(lower);
        if (candidate == null && history != null) {
            for (int index = history.size() - 1; index >= 0 && candidate == null; index--) {
                String content = history.get(index).content();
                if (content != null) {
                    candidate = findCandidate(content.toLowerCase(Locale.ROOT));
                }
            }
        }
        if (candidate == null) {
            Map<String, Object> body = chatAnswer("choose_interview_candidate",
                    "Tell me which candidate to schedule, or pick one.",
                    candidateRepository.findAll().stream().filter(Candidate::isActive).limit(8)
                            .map(item -> listItem("candidate", item.getId(), item.getFullName(),
                                    nullToEmpty(item.getLocation()), "Schedule interview", "/candidates/" + item.getId()))
                            .toList());
            body.put("options", candidateRepository.findAll().stream().filter(Candidate::isActive).limit(6)
                    .map(item -> option("SCHEDULE_INTERVIEW", "Schedule " + item.getFullName(), Map.of("candidateId", item.getId())))
                    .toList());
            return body;
        }
        JobOpening job = namedJob;
        List<Application> openApplications = applicationRepository.findByCandidateId(candidate.getId()).stream()
                .filter(application -> !List.of("REJECTED", "WITHDRAWN", "SELECTED").contains(application.getStatus()))
                .toList();
        if (job == null && openApplications.size() > 1) {
            Candidate chosen = candidate;
            Map<String, Object> body = chatAnswer("choose_interview_job",
                    chosen.getFullName() + " has more than one active application. Which role should I schedule?",
                    openApplications.stream()
                            .map(application -> listItem("application", application.getId(), application.getJob().getTitle(),
                                    application.getStatus(), chosen.getFullName(), "/pipeline"))
                            .toList());
            body.put("options", openApplications.stream()
                    .map(application -> option("SCHEDULE_INTERVIEW",
                            "Schedule " + application.getJob().getTitle() + " #" + application.getJob().getId(),
                            Map.of("candidateId", chosen.getId(), "jobId", application.getJob().getId())))
                    .toList());
            return body;
        }
        if (job == null && openApplications.size() == 1) {
            job = openApplications.get(0).getJob();
        }
        if (job == null) {
            job = bestJob(candidate);
        }
        if (job == null) {
            return chatAnswer("need_interview_job", "There is no open job to schedule " + candidate.getFullName() + " against.", List.of());
        }
        Interview existing = existingScheduledInterview(candidate, job);
        if (existing != null) {
            return existingInterviewAnswer(existing);
        }
        Map<String, Object> body = chatAnswer("confirm_interview",
                "I can schedule a technical interview for " + candidate.getFullName() + " on " + job.getTitle()
                        + " tomorrow at 10:00 am. Should I schedule it?",
                List.of(listItem("candidate", candidate.getId(), candidate.getFullName(), job.getTitle(),
                        "Ready to schedule", "/candidates/" + candidate.getId())));
        body.put("options", List.of(
                option("SCHEDULE_INTERVIEW", "Schedule interview", Map.of("candidateId", candidate.getId(), "jobId", job.getId())),
                option("CANCEL", "Do not schedule yet", Map.of())
        ));
        return body;
    }

    private Map<String, Object> scheduleInterview(Map<String, Object> payload) {
        Long candidateId = longValue(payload.get("candidateId"));
        Long jobId = payload.get("jobId") == null ? null : longValue(payload.get("jobId"));
        Candidate candidate = candidateService.requireActive(candidateId);
        if (jobId == null) {
            return schedulePrompt(candidate.getFullName().toLowerCase(Locale.ROOT) + " schedule interview", List.of(), null);
        }
        JobOpening job = jobService.require(jobId);
        Application application = applicationRepository.findByCandidateIdAndJobId(candidateId, jobId)
                .orElseGet(() -> {
                    applicationService.create(new ApplicationRequest(candidateId, jobId, "ASSISTANT"));
                    return applicationRepository.findByCandidateIdAndJobId(candidateId, jobId).orElseThrow();
                });
        Interview existing = existingScheduledInterview(candidate, job);
        if (existing != null) {
            return existingInterviewAnswer(existing);
        }
        Instant when = ZonedDateTime.now(ZoneId.systemDefault()).plusDays(1).withHour(10).withMinute(0).withSecond(0).withNano(0).toInstant();
        InterviewResponse saved = interviewService.schedule(application.getId(), new InterviewRequest(
                currentUserService.requireCurrentUser().getFullName(),
                when,
                60,
                "VIDEO",
                "TECHNICAL"
        ));
        return chatAnswer("interview_scheduled",
                "Scheduled a technical interview for " + candidate.getFullName() + " on " + job.getTitle()
                        + " at " + formatInstant(saved.scheduledAt())
                        + " with " + saved.interviewerName()
                        + ". The application is now in Interview. You still decide the next hiring step.",
                List.of(listItem("interview", saved.id(), candidate.getFullName(),
                        saved.roundName() + " · " + saved.status(),
                        job.getTitle() + " · " + formatInstant(saved.scheduledAt()),
                        "/interviews")));
    }

    private Interview existingScheduledInterview(Candidate candidate, JobOpening job) {
        List<Interview> interviews = scheduledInterviews(candidate, job);
        return interviews.isEmpty() ? null : interviews.get(0);
    }

    private Map<String, Object> existingInterviewAnswer(Interview existing) {
        Candidate candidate = existing.getApplication().getCandidate();
        JobOpening job = existing.getApplication().getJob();
        Map<String, Object> body = chatAnswer("interview_exists",
                candidate.getFullName() + " already has a scheduled " + existing.getRoundName().toLowerCase(Locale.ROOT)
                        + " interview for " + job.getTitle() + " on " + formatInstant(existing.getScheduledAt())
                        + " with " + existing.getInterviewerName() + ". Ask when for the slot, or say reschedule to move it.",
                List.of(listItem("interview", existing.getId(), candidate.getFullName(),
                        existing.getRoundName() + " · SCHEDULED · " + formatInstant(existing.getScheduledAt()),
                        job.getTitle() + " · " + existing.getInterviewerName(),
                        "/interviews")));
        body.put("options", List.of(
                option("SHOW_INTERVIEW_TIME", "Show interview time", Map.of("interviewId", existing.getId())),
                option("RESCHEDULE_INTERVIEW", "Reschedule interview", Map.of("interviewId", existing.getId()))
        ));
        return body;
    }

    private Map<String, Object> showInterviewTime(Map<String, Object> payload) {
        Long interviewId = payload.get("interviewId") == null ? null : longValue(payload.get("interviewId"));
        if (interviewId == null) {
            return interviewTimeAnswer("when", List.of());
        }
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Interview not found"));
        Map<String, Object> body = chatAnswer("interview_time", interviewTimeText(interview),
                List.of(listItem("interview", interview.getId(),
                        interview.getApplication().getCandidate().getFullName(),
                        interview.getRoundName() + " · " + interview.getStatus() + " · " + formatInstant(interview.getScheduledAt()),
                        interview.getApplication().getJob().getTitle() + " · " + interview.getInterviewerName(),
                        "/interviews")));
        body.put("options", List.of(
                option("RESCHEDULE_INTERVIEW", "Reschedule interview", Map.of("interviewId", interview.getId())),
                option("CANCEL", "Keep this time", Map.of())
        ));
        return body;
    }

    private Map<String, Object> interviewTimeAnswer(String lower, List<AssistantAskRequest.ChatTurn> history) {
        Candidate candidate = findCandidate(lower);
        if (candidate == null) {
            candidate = candidateFromHistory(history);
        }
        JobOpening job = explicitJob(lower, history);
        List<Interview> interviews = scheduledInterviews(candidate, job);
        if (candidate == null) {
            return chatAnswer("need_interview_candidate",
                    "Tell me which interview you mean, for example: when is Priya Shah's Frontend Developer interview?",
                    List.of());
        }
        if (interviews.isEmpty()) {
            interviews = scheduledInterviews(candidate, null);
        }
        if (interviews.isEmpty()) {
            return chatAnswer("no_interview_time",
                    "I do not have a scheduled interview for " + candidate.getFullName() + " yet. I can schedule one if you want.",
                    List.of());
        }
        String answer = interviews.size() == 1
                ? interviewTimeText(interviews.get(0))
                : interviews.stream().map(this::interviewTimeText).reduce((left, right) -> left + " " + right).orElse("");
        Map<String, Object> body = chatAnswer("interview_time", answer, interviews.stream()
                .map(interview -> listItem("interview", interview.getId(),
                        interview.getApplication().getCandidate().getFullName(),
                        interview.getRoundName() + " · " + interview.getStatus() + " · " + formatInstant(interview.getScheduledAt()),
                        interview.getApplication().getJob().getTitle() + " · " + interview.getInterviewerName(),
                        "/interviews"))
                .toList());
        Interview first = interviews.get(0);
        body.put("options", List.of(
                option("RESCHEDULE_INTERVIEW", "Reschedule interview", Map.of("interviewId", first.getId())),
                option("CANCEL", "Keep this time", Map.of())
        ));
        return body;
    }

    private Map<String, Object> reschedulePrompt(String lower, List<AssistantAskRequest.ChatTurn> history) {
        Candidate candidate = findCandidate(lower);
        if (candidate == null) {
            candidate = candidateFromHistory(history);
        }
        JobOpening job = explicitJob(lower, history);
        List<Interview> interviews = scheduledInterviews(candidate, job);
        if (candidate == null) {
            return chatAnswer("need_interview_to_reschedule",
                    "I need an existing scheduled interview before I can move it. Tell me the candidate, for example: reschedule Priya Shah for Frontend Developer.",
                    List.of());
        }
        if (interviews.isEmpty()) {
            interviews = scheduledInterviews(candidate, null);
        }
        if (interviews.isEmpty()) {
            return chatAnswer("need_interview_to_reschedule",
                    "I need an existing scheduled interview before I can move it. Tell me the candidate, for example: reschedule Priya Shah for Frontend Developer.",
                    List.of());
        }
        if (interviews.size() > 1 && job == null) {
            Candidate chosen = candidate;
            Map<String, Object> body = chatAnswer("choose_interview_to_reschedule",
                    chosen.getFullName() + " has more than one scheduled interview. Which one should I move?",
                    interviews.stream().map(interview -> listItem("interview", interview.getId(),
                            interview.getApplication().getJob().getTitle(),
                            formatInstant(interview.getScheduledAt()),
                            interview.getRoundName(),
                            "/interviews")).toList());
            body.put("options", interviews.stream()
                    .map(interview -> option("RESCHEDULE_INTERVIEW",
                            "Reschedule " + interview.getApplication().getJob().getTitle(),
                            Map.of("interviewId", interview.getId())))
                    .toList());
            return body;
        }
        Interview interview = interviews.get(0);
        Instant next = parseRequestedTime(lower, interview.getScheduledAt());
        if (next.equals(interview.getScheduledAt()) || !lower.matches(".*\\b(\\d{1,2}|tomorrow|today|monday|tuesday|wednesday|thursday|friday)\\b.*")) {
            next = interview.getScheduledAt().plus(1, ChronoUnit.DAYS);
        }
        Map<String, Object> body = chatAnswer("confirm_reschedule",
                "I can move " + interview.getApplication().getCandidate().getFullName()
                        + "'s " + interview.getApplication().getJob().getTitle()
                        + " interview from " + formatInstant(interview.getScheduledAt())
                        + " to " + formatInstant(next) + ". Should I reschedule it?",
                List.of(listItem("interview", interview.getId(),
                        interview.getApplication().getCandidate().getFullName(),
                        "Current · " + formatInstant(interview.getScheduledAt()),
                        "Proposed · " + formatInstant(next),
                        "/interviews")));
        body.put("options", List.of(
                option("RESCHEDULE_INTERVIEW", "Reschedule interview", Map.of(
                        "interviewId", interview.getId(),
                        "scheduledAt", next.toString()
                )),
                option("CANCEL", "Keep the current time", Map.of())
        ));
        return body;
    }

    private Map<String, Object> rescheduleInterview(Map<String, Object> payload) {
        Long interviewId = payload.get("interviewId") == null ? null : longValue(payload.get("interviewId"));
        if (interviewId == null) {
            return reschedulePrompt(stringValue(payload.get("candidateName")).toLowerCase(Locale.ROOT), List.of());
        }
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Interview not found"));
        if (payload.get("scheduledAt") == null) {
            return reschedulePrompt(
                    interview.getApplication().getCandidate().getFullName().toLowerCase(Locale.ROOT)
                            + " reschedule " + interview.getApplication().getJob().getTitle().toLowerCase(Locale.ROOT),
                    List.of());
        }
        Instant next = Instant.parse(String.valueOf(payload.get("scheduledAt")));
        InterviewResponse saved = interviewService.reschedule(interviewId, new InterviewRequest(
                interview.getInterviewerName(),
                next,
                interview.getDurationMinutes(),
                interview.getMode(),
                interview.getRoundName()
        ));
        return chatAnswer("interview_rescheduled",
                "Rescheduled " + saved.candidateName() + "'s " + saved.jobTitle()
                        + " interview to " + formatInstant(saved.scheduledAt())
                        + " with " + saved.interviewerName() + ". You still decide the next hiring step.",
                List.of(listItem("interview", saved.id(), saved.candidateName(),
                        saved.roundName() + " · " + saved.status() + " · " + formatInstant(saved.scheduledAt()),
                        saved.jobTitle() + " · " + saved.interviewerName(),
                        "/interviews")));
    }

    private List<Interview> scheduledInterviews(Candidate candidate, JobOpening job) {
        return interviewRepository.findByStatusOrderByScheduledAtAsc("SCHEDULED").stream()
                .filter(interview -> candidate == null || interview.getApplication().getCandidate().getId().equals(candidate.getId()))
                .filter(interview -> job == null || interview.getApplication().getJob().getId().equals(job.getId()))
                .filter(interview -> !"INITIAL_SCREEN".equals(interview.getRoundName()))
                .toList();
    }

    private Interview interviewFromContext(String context) {
        Candidate candidate = findCandidate(context);
        JobOpening job = namedJob(context);
        List<Interview> interviews = scheduledInterviews(candidate, job);
        if (interviews.isEmpty() && candidate != null) {
            interviews = scheduledInterviews(candidate, null);
        }
        return interviews.isEmpty() ? null : interviews.get(0);
    }

    private Candidate candidateFromHistory(List<AssistantAskRequest.ChatTurn> history) {
        if (history == null) {
            return null;
        }
        for (int index = history.size() - 1; index >= 0; index--) {
            String content = history.get(index).content();
            if (content == null) {
                continue;
            }
            Candidate candidate = findCandidate(content.toLowerCase(Locale.ROOT));
            if (candidate != null) {
                return candidate;
            }
        }
        return null;
    }

    private String interviewTimeText(Interview interview) {
        return interview.getApplication().getCandidate().getFullName()
                + "'s " + interview.getApplication().getJob().getTitle()
                + " interview is on " + formatInstant(interview.getScheduledAt())
                + " with " + interview.getInterviewerName()
                + ". Round: " + interview.getRoundName()
                + ". Mode: " + interview.getMode()
                + ". Duration: " + interview.getDurationMinutes() + " minutes.";
    }

    private Instant parseRequestedTime(String lower, Instant current) {
        ZoneId zone = ZoneId.systemDefault();
        ZonedDateTime base = current == null
                ? ZonedDateTime.now(zone).plusDays(1).withHour(10).withMinute(0).withSecond(0).withNano(0)
                : current.atZone(zone);
        if (lower != null && lower.contains("today")) {
            base = ZonedDateTime.now(zone).withHour(base.getHour()).withMinute(base.getMinute()).withSecond(0).withNano(0);
        } else if (lower != null && lower.contains("tomorrow")) {
            base = ZonedDateTime.now(zone).plusDays(1).withHour(base.getHour()).withMinute(base.getMinute()).withSecond(0).withNano(0);
        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("\\b(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?\\b")
                .matcher(lower == null ? "" : lower);
        if (matcher.find()) {
            int hour = Integer.parseInt(matcher.group(1));
            int minute = matcher.group(2) == null ? 0 : Integer.parseInt(matcher.group(2));
            String meridiem = matcher.group(3);
            if ("pm".equals(meridiem) && hour < 12) {
                hour += 12;
            } else if ("am".equals(meridiem) && hour == 12) {
                hour = 0;
            } else if (meridiem == null && hour <= 7) {
                hour += 12;
            }
            if (hour >= 0 && hour <= 23 && minute >= 0 && minute <= 59) {
                base = base.withHour(hour).withMinute(minute);
            }
        }
        return base.toInstant();
    }

    private Map<String, Object> stageMovePrompt(String lower, List<AssistantAskRequest.ChatTurn> history, JobOpening namedJob) {
        Candidate candidate = findCandidate(lower);
        String status = statusFromText(lower);
        if (candidate == null || status == null) {
            return chatAnswer("need_stage_move", "Tell me the candidate and the stage, for example: shortlist Priya Shah for Frontend Developer.", List.of());
        }
        JobOpening job = namedJob;
        List<Application> applications = applicationRepository.findByCandidateId(candidate.getId());
        if (job == null && applications.size() == 1) {
            job = applications.get(0).getJob();
        }
        if (job == null && applications.size() > 1) {
            Candidate chosen = candidate;
            String target = status;
            Map<String, Object> body = chatAnswer("choose_stage_job",
                    "Which application should I move for " + chosen.getFullName() + "?",
                    applications.stream().map(application -> listItem("application", application.getId(), application.getJob().getTitle(),
                            application.getStatus(), chosen.getFullName(), "/pipeline")).toList());
            body.put("options", applications.stream()
                    .map(application -> option("MOVE_STAGE", "Move " + application.getJob().getTitle(),
                            Map.of("candidateId", chosen.getId(), "jobId", application.getJob().getId(), "status", target)))
                    .toList());
            return body;
        }
        if (job == null) {
            return chatAnswer("need_stage_job", candidate.getFullName() + " has no application to move yet. Start the initial screen first.", List.of());
        }
        Map<String, Object> body = chatAnswer("confirm_stage_move",
                "I can move " + candidate.getFullName() + " to " + status + " for " + job.getTitle() + ". Should I move them?",
                List.of());
        body.put("options", List.of(
                option("MOVE_STAGE", "Move to " + status, Map.of("candidateId", candidate.getId(), "jobId", job.getId(), "status", status)),
                option("CANCEL", "Leave the stage unchanged", Map.of())
        ));
        return body;
    }

    private Map<String, Object> moveStage(Map<String, Object> payload) {
        Long candidateId = longValue(payload.get("candidateId"));
        Long jobId = longValue(payload.get("jobId"));
        String status = stringValue(payload.get("status"));
        Application application = applicationRepository.findByCandidateIdAndJobId(candidateId, jobId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "That candidate is not in the pipeline for this job"));
        applicationService.updateStatus(application.getId(), new com.smartrecruitassistant.dto.StatusUpdateRequest(status, "Updated by the AI assistant", null));
        Candidate candidate = candidateService.requireActiveOrAny(candidateId);
        JobOpening job = jobService.require(jobId);
        return chatAnswer("stage_moved",
                candidate.getFullName() + " is now " + status + " for " + job.getTitle() + ".",
                List.of(listItem("application", application.getId(), candidate.getFullName(), status, job.getTitle(), "/pipeline")));
    }

    private String statusFromText(String lower) {
        if (containsAny(lower, "shortlist", "short list")) {
            return "SHORTLISTED";
        }
        if (containsAny(lower, "reject")) {
            return "REJECTED";
        }
        if (containsAny(lower, "select")) {
            return "SELECTED";
        }
        if (containsAny(lower, "interview")) {
            return "INTERVIEW";
        }
        if (containsAny(lower, "screen")) {
            return "SCREENING";
        }
        return null;
    }

    private Candidate findCandidate(String lower) {
        return candidateRepository.findAll().stream()
                .filter(candidate -> lower.contains(candidate.getFullName().toLowerCase(Locale.ROOT)))
                .findFirst()
                .orElse(null);
    }

    private Map<String, Object> answer(String intent, String text, List<MatchResponse> suggestions, List<String> prompts) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("intent", intent);
        body.put("answer", text);
        body.put("suggestions", suggestions);
        body.put("followUps", prompts);
        body.put("model", onnxMatchPredictor.getModelName());
        body.put("onnxReady", onnxMatchPredictor.isOnnxReady());
        body.put("disclaimer", "I can suggest and explain. Recruiters make the hiring decision.");
        body.put("llmReady", llmGateway.ready());
        body.put("rag", true);
        return body;
    }

    private List<MatchResponse> safeMatch(Long jobId) {
        try {
            return matchingService.matchJob(jobId, false);
        } catch (RuntimeException first) {
            return matchingService.matchJob(jobId, false);
        }
    }

    private String groundAnswer(String question, String answer, List<RetrievedChunk> retrieved) {
        String lowerQuestion = question.toLowerCase(Locale.ROOT);
        String lowerAnswer = answer.toLowerCase(Locale.ROOT);
        if (isDateQuestion(lowerQuestion)) {
            return dateAnswer(lowerQuestion);
        }
        if (lowerQuestion.contains("selected") && !lowerAnswer.contains("selected") && !lowerAnswer.contains("frontend developer")) {
            String fact = retrieved.stream()
                    .map(RetrievedChunk::text)
                    .filter(text -> text.toUpperCase(Locale.ROOT).contains("SELECTED"))
                    .findFirst()
                    .orElse(null);
            if (fact != null) {
                return answer + " From the retrieved hiring records: " + fact;
            }
        }
        return answer;
    }

    private List<Map<String, Object>> sourcePayload(List<RetrievedChunk> retrieved) {
        return retrieved.stream().map(chunk -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", chunk.id());
            item.put("sourceType", chunk.sourceType());
            item.put("title", chunk.title());
            item.put("score", Math.round(chunk.score() * 1000.0) / 1000.0);
            item.put("excerpt", chunk.text().length() > 180 ? chunk.text().substring(0, 180) : chunk.text());
            return item;
        }).toList();
    }

    private boolean containsAny(String text, String... needles) {
        for (String needle : needles) {
            if (text.contains(needle)) {
                return true;
            }
        }
        return false;
    }
}
