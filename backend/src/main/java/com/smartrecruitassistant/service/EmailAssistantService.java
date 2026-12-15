package com.smartrecruitassistant.service;

import com.smartrecruitassistant.config.MailProperties;
import com.smartrecruitassistant.entity.Application;
import com.smartrecruitassistant.entity.Candidate;
import com.smartrecruitassistant.entity.EmailMessage;
import com.smartrecruitassistant.entity.JobOpening;
import com.smartrecruitassistant.exception.ApiException;
import com.smartrecruitassistant.repository.ApplicationRepository;
import com.smartrecruitassistant.repository.EmailMessageRepository;
import com.smartrecruitassistant.security.CurrentUserService;
import jakarta.mail.internet.MimeMessage;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmailAssistantService {

    public static final String SCREENING_INVITE = "SCREENING_INVITE";
    private static final Pattern EMAIL = Pattern.compile("^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$", Pattern.CASE_INSENSITIVE);
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a").withZone(ZoneId.systemDefault());

    private final EmailMessageRepository emailMessageRepository;
    private final ApplicationRepository applicationRepository;
    private final JobService jobService;
    private final CurrentUserService currentUserService;
    private final ActivityService activityService;
    private final MailProperties mailProperties;

    public EmailAssistantService(
            EmailMessageRepository emailMessageRepository,
            ApplicationRepository applicationRepository,
            JobService jobService,
            CurrentUserService currentUserService,
            ActivityService activityService,
            MailProperties mailProperties
    ) {
        this.emailMessageRepository = emailMessageRepository;
        this.applicationRepository = applicationRepository;
        this.jobService = jobService;
        this.currentUserService = currentUserService;
        this.activityService = activityService;
        this.mailProperties = mailProperties;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> status() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("enabled", mailProperties.isEnabled());
        body.put("from", mailProperties.getFrom());
        body.put("deliveryChannel", mailProperties.smtpReady() ? "SMTP" : "LOCAL_OUTBOX");
        body.put("smtpReady", mailProperties.smtpReady());
        body.put("sentCount", emailMessageRepository.countByStatus("SENT"));
        body.put("skippedCount", emailMessageRepository.countByStatus("SKIPPED"));
        body.put("failedCount", emailMessageRepository.countByStatus("FAILED"));
        body.put("note", mailProperties.smtpReady()
                ? "Screening emails are sent through SMTP."
                : "No SMTP host is configured, so screening emails are delivered to the local outbox.");
        return body;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> outbox(Long jobId) {
        List<EmailMessage> messages = jobId == null
                ? emailMessageRepository.findAllByOrderByCreatedAtDesc()
                : emailMessageRepository.findByJobIdOrderByCreatedAtDesc(jobId);
        return messages.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> checkScreeningQueue(Long jobId) {
        JobOpening job = jobService.require(jobId);
        List<Map<String, Object>> ready = new ArrayList<>();
        List<Map<String, Object>> skipped = new ArrayList<>();
        List<Map<String, Object>> alreadySent = new ArrayList<>();
        for (Application application : applicationRepository.findByJobId(jobId)) {
            Map<String, Object> row = review(application, job);
            switch (String.valueOf(row.get("decision"))) {
                case "READY" -> ready.add(row);
                case "ALREADY_SENT" -> alreadySent.add(row);
                default -> skipped.add(row);
            }
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("jobId", job.getId());
        body.put("jobTitle", job.getTitle());
        body.put("jobStatus", job.getStatus());
        body.put("round", "Initial screen");
        body.put("readyCount", ready.size());
        body.put("skippedCount", skipped.size());
        body.put("alreadySentCount", alreadySent.size());
        body.put("ready", ready);
        body.put("skipped", skipped);
        body.put("alreadySent", alreadySent);
        body.put("deliveryChannel", mailProperties.smtpReady() ? "SMTP" : "LOCAL_OUTBOX");
        body.put("note", "The email assistant checks consent, email, screening status and duplicate sends before any invite goes out.");
        return body;
    }

    @Transactional
    public Map<String, Object> sendScreeningInvites(Long jobId) {
        if (!mailProperties.isEnabled()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Email assistant is disabled");
        }
        JobOpening job = jobService.require(jobId);
        if (!"OPEN".equals(job.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Screening emails can be sent only for an open job");
        }
        Map<String, Object> queue = checkScreeningQueue(jobId);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> ready = (List<Map<String, Object>>) queue.get("ready");
        List<Map<String, Object>> sent = new ArrayList<>();
        List<Map<String, Object>> failed = new ArrayList<>();
        for (Map<String, Object> row : ready) {
            Application application = applicationRepository.findById(((Number) row.get("applicationId")).longValue()).orElse(null);
            if (application == null) {
                continue;
            }
            Map<String, Object> result = deliver(application, job);
            if ("SENT".equals(result.get("status"))) {
                sent.add(result);
            } else {
                failed.add(result);
            }
        }
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> skipped = (List<Map<String, Object>>) queue.get("skipped");
        for (Map<String, Object> row : skipped) {
            if ("SCREENING".equals(row.get("applicationStatus"))) {
                persistSkip(row, job);
            }
        }
        Map<String, Object> body = checkScreeningQueue(jobId);
        body.put("sentCount", sent.size());
        body.put("failedCount", failed.size());
        body.put("sent", sent);
        body.put("failed", failed);
        body.put("note", sent.isEmpty()
                ? "No new screening emails were sent. Review skipped candidates or wait until the initial screen is open."
                : "Screening invites were sent for validated candidates already in the initial screen.");
        return body;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> preview(Long applicationId) {
        Application application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Application not found"));
        JobOpening job = application.getJob();
        Map<String, Object> body = review(application, job);
        body.put("subject", subject(job));
        body.put("body", draft(application.getCandidate(), job));
        body.put("from", mailProperties.getFrom());
        return body;
    }

    public String latestStatus(Long applicationId) {
        if (applicationId == null) {
            return "NOT_SENT";
        }
        if (emailMessageRepository.existsByApplicationIdAndEmailTypeAndStatus(applicationId, SCREENING_INVITE, "SENT")) {
            return "SENT";
        }
        return emailMessageRepository.findFirstByApplicationIdAndEmailTypeAndStatusOrderByCreatedAtDesc(
                        applicationId, SCREENING_INVITE, "FAILED")
                .map(item -> "FAILED")
                .orElse("NOT_SENT");
    }

    private Map<String, Object> review(Application application, JobOpening job) {
        Candidate candidate = application.getCandidate();
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("applicationId", application.getId());
        row.put("candidateId", candidate.getId());
        row.put("candidateName", candidate.getFullName());
        row.put("email", candidate.getEmail());
        row.put("jobId", job.getId());
        row.put("jobTitle", job.getTitle());
        row.put("applicationStatus", application.getStatus());
        if (!"SCREENING".equals(application.getStatus())) {
            return skip(row, "NOT_IN_INITIAL_SCREEN", "Candidate is not in the initial screening round");
        }
        if (!candidate.isActive()) {
            return skip(row, "INACTIVE", "Candidate profile is inactive");
        }
        if (!candidate.isConsentToContact()) {
            return skip(row, "NO_CONSENT", "Candidate has not given consent to be contacted");
        }
        if (candidate.getEmail() == null || !EMAIL.matcher(candidate.getEmail().trim()).matches()) {
            return skip(row, "INVALID_EMAIL", "Candidate email is missing or invalid");
        }
        if (emailMessageRepository.existsByApplicationIdAndEmailTypeAndStatus(application.getId(), SCREENING_INVITE, "SENT")) {
            row.put("decision", "ALREADY_SENT");
            row.put("reason", "Screening invite already sent");
            return row;
        }
        row.put("decision", "READY");
        row.put("reason", "Validated for the initial screen and ready for a screening invite");
        row.put("subject", subject(job));
        row.put("body", draft(candidate, job));
        return row;
    }

    private Map<String, Object> skip(Map<String, Object> row, String code, String reason) {
        row.put("decision", "SKIPPED");
        row.put("code", code);
        row.put("reason", reason);
        return row;
    }

    private Map<String, Object> deliver(Application application, JobOpening job) {
        Candidate candidate = application.getCandidate();
        EmailMessage message = new EmailMessage();
        message.setApplication(application);
        message.setCandidate(candidate);
        message.setJob(job);
        message.setRecipient(candidate.getEmail().trim());
        message.setSubject(subject(job));
        message.setBody(draft(candidate, job));
        message.setEmailType(SCREENING_INVITE);
        message.setSentBy(currentUserService.requireCurrentUser());
        try {
            String channel = dispatch(message);
            message.setStatus("SENT");
            message.setDeliveryChannel(channel);
            message.setSentAt(Instant.now());
            emailMessageRepository.save(message);
            activityService.record(message.getSentBy(), candidate, application, "SCREENING_EMAIL_SENT",
                    "Screening invite sent to " + candidate.getFullName() + " for " + job.getTitle());
            return toResponse(message);
        } catch (Exception ex) {
            message.setStatus("FAILED");
            message.setDeliveryChannel(mailProperties.smtpReady() ? "SMTP" : "LOCAL_OUTBOX");
            message.setSkipReason(ex.getMessage());
            emailMessageRepository.save(message);
            return toResponse(message);
        }
    }

    private void persistSkip(Map<String, Object> row, JobOpening job) {
        Long applicationId = ((Number) row.get("applicationId")).longValue();
        if (emailMessageRepository.findFirstByApplicationIdAndEmailTypeAndStatusOrderByCreatedAtDesc(
                applicationId, SCREENING_INVITE, "SKIPPED").isPresent()) {
            return;
        }
        Application application = applicationRepository.findById(applicationId).orElse(null);
        if (application == null) {
            return;
        }
        EmailMessage message = new EmailMessage();
        message.setApplication(application);
        message.setCandidate(application.getCandidate());
        message.setJob(job);
        message.setRecipient(application.getCandidate().getEmail() == null ? "" : application.getCandidate().getEmail());
        message.setSubject(subject(job));
        message.setBody(String.valueOf(row.get("reason")));
        message.setEmailType(SCREENING_INVITE);
        message.setStatus("SKIPPED");
        message.setSkipReason(String.valueOf(row.get("reason")));
        message.setDeliveryChannel("NONE");
        message.setSentBy(currentUserService.requireCurrentUser());
        emailMessageRepository.save(message);
    }

    private String dispatch(EmailMessage message) throws Exception {
        if (!mailProperties.smtpReady()) {
            return "LOCAL_OUTBOX";
        }
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(mailProperties.getSmtpHost());
        sender.setPort(mailProperties.getSmtpPort());
        if (mailProperties.getUsername() != null && !mailProperties.getUsername().isBlank()) {
            sender.setUsername(mailProperties.getUsername());
            sender.setPassword(mailProperties.getPassword());
        }
        sender.getJavaMailProperties().put("mail.smtp.auth", String.valueOf(
                mailProperties.getUsername() != null && !mailProperties.getUsername().isBlank()));
        sender.getJavaMailProperties().put("mail.smtp.starttls.enable", String.valueOf(mailProperties.isStartTls()));
        MimeMessage mime = sender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(mime, false, "UTF-8");
        helper.setFrom(mailProperties.getFrom());
        helper.setTo(message.getRecipient());
        helper.setSubject(message.getSubject());
        helper.setText(message.getBody(), false);
        sender.send(mime);
        return "SMTP";
    }

    private String subject(JobOpening job) {
        return "Initial screening invitation: " + job.getTitle();
    }

    private String draft(Candidate candidate, JobOpening job) {
        String firstName = candidate.getFullName() == null || candidate.getFullName().isBlank()
                ? "there"
                : candidate.getFullName().trim().split("\\s+")[0];
        return """
                Hello %s,

                Your profile was validated for the %s role in %s. We are inviting you to the initial screening round.

                Please reply to this email with:
                - your current notice period
                - your preferred interview times
                - confirmation that the skills on your profile are current

                A recruiter will review your reply and decide the next step. This message does not make a hiring decision.

                Regards,
                SmartRecruitAssistant
                %s
                """.formatted(
                firstName,
                job.getTitle(),
                job.getLocation() == null || job.getLocation().isBlank() ? "the listed location" : job.getLocation(),
                STAMP.format(Instant.now())
        ).trim();
    }

    private Map<String, Object> toResponse(EmailMessage message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", message.getId());
        body.put("applicationId", message.getApplication() == null ? null : message.getApplication().getId());
        body.put("candidateId", message.getCandidate().getId());
        body.put("candidateName", message.getCandidate().getFullName());
        body.put("jobId", message.getJob().getId());
        body.put("jobTitle", message.getJob().getTitle());
        body.put("recipient", message.getRecipient());
        body.put("subject", message.getSubject());
        body.put("body", message.getBody());
        body.put("emailType", message.getEmailType());
        body.put("status", message.getStatus());
        body.put("skipReason", message.getSkipReason());
        body.put("deliveryChannel", message.getDeliveryChannel());
        body.put("sentAt", message.getSentAt());
        body.put("createdAt", message.getCreatedAt());
        body.put("sentAtLabel", message.getSentAt() == null ? "" : STAMP.format(message.getSentAt()));
        return body;
    }
}
