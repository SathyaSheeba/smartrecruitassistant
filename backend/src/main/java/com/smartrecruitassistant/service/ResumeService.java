package com.smartrecruitassistant.service;

import com.smartrecruitassistant.dto.ResumePreviewResponse;
import com.smartrecruitassistant.entity.Candidate;
import com.smartrecruitassistant.exception.ApiException;
import com.smartrecruitassistant.matching.SkillNormalizer;
import com.smartrecruitassistant.repository.CandidateRepository;
import com.smartrecruitassistant.security.CurrentUserService;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ResumeService {

    private static final Pattern EMAIL = Pattern.compile("[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}", Pattern.CASE_INSENSITIVE);
    private static final Pattern EXPERIENCE = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*\\+?\\s*(?:years|yrs)", Pattern.CASE_INSENSITIVE);
    private static final List<String> SKILL_DICTIONARY = List.of(
            "java", "spring boot", "sql", "mysql", "react", "javascript", "python", "html", "css",
            "docker", "aws", "hibernate", "rest", "git", "node.js", "typescript"
    );

    private final CandidateService candidateService;
    private final CandidateRepository candidateRepository;
    private final SkillNormalizer skillNormalizer;
    private final ActivityService activityService;
    private final CurrentUserService currentUserService;
    private final ModelRefreshPublisher modelRefreshPublisher;
    private final Path uploadDir;

    public ResumeService(
            CandidateService candidateService,
            CandidateRepository candidateRepository,
            SkillNormalizer skillNormalizer,
            ActivityService activityService,
            CurrentUserService currentUserService,
            ModelRefreshPublisher modelRefreshPublisher,
            @Value("${app.upload-dir}") String uploadDir
    ) {
        this.candidateService = candidateService;
        this.candidateRepository = candidateRepository;
        this.skillNormalizer = skillNormalizer;
        this.activityService = activityService;
        this.currentUserService = currentUserService;
        this.modelRefreshPublisher = modelRefreshPublisher;
        this.uploadDir = Path.of(uploadDir);
    }

    public String extractDocument(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Job description file is required");
        }
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "Job description file exceeds the 5 MB size limit");
        }
        String original = file.getOriginalFilename() == null ? "jd" : file.getOriginalFilename();
        String lower = original.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".pdf") && !lower.endsWith(".docx") && !lower.endsWith(".txt")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only PDF, DOCX and TXT job descriptions are supported");
        }
        try {
            Files.createDirectories(uploadDir);
            Path target = uploadDir.resolve("jd-" + System.currentTimeMillis() + "-" + original.replaceAll("[^A-Za-z0-9._-]", "_"));
            file.transferTo(target);
            return extractText(target, lower);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unable to read the uploaded job description");
        }
    }

    @Transactional
    public ResumePreviewResponse upload(Long candidateId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Resume file is required");
        }
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "Resume file exceeds the 5 MB size limit");
        }
        String original = file.getOriginalFilename() == null ? "resume" : file.getOriginalFilename();
        String lower = original.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".pdf") && !lower.endsWith(".docx") && !lower.endsWith(".txt")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only PDF, DOCX and TXT resumes are supported");
        }
        Candidate candidate = candidateService.requireActive(candidateId);
        try {
            Files.createDirectories(uploadDir);
            Path target = uploadDir.resolve(candidateId + "-" + original.replaceAll("[^A-Za-z0-9._-]", "_"));
            file.transferTo(target);
            String text = extractText(target, lower);
            candidate.setResumeFileName(original);
            candidate.setResumeText(text);
            candidateRepository.save(candidate);
            activityService.record(currentUserService.requireCurrentUser(), candidate, null, "RESUME_UPLOADED",
                    "Resume uploaded for " + candidate.getFullName());
            modelRefreshPublisher.dataChanged("resume-uploaded");
            return preview(candidate, text, original);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unable to read the uploaded resume");
        }
    }

    private ResumePreviewResponse preview(Candidate candidate, String text, String fileName) {
        String email = find(EMAIL, text);
        BigDecimal experience = null;
        Matcher experienceMatcher = EXPERIENCE.matcher(text);
        if (experienceMatcher.find()) {
            experience = new BigDecimal(experienceMatcher.group(1));
        }
        String normalizedText = skillNormalizer.normalize(text);
        List<String> skills = new ArrayList<>();
        for (String skill : SKILL_DICTIONARY) {
            if (normalizedText.contains(skillNormalizer.normalize(skill))) {
                skills.add(skillNormalizer.displayName(skill));
            }
        }
        String name = text.lines().map(String::trim).filter(line -> !line.isBlank()).findFirst().orElse(candidate.getFullName());
        String preview = text.length() > 400 ? text.substring(0, 400) : text;
        return new ResumePreviewResponse(
                fileName,
                name,
                email,
                experience,
                skills,
                preview,
                "Review and correct extracted details before saving the candidate profile. Extraction is rule-based, not an LLM."
        );
    }

    private String extractText(Path path, String lower) throws IOException {
        if (lower.endsWith(".pdf")) {
            try (PDDocument document = Loader.loadPDF(path.toFile())) {
                return new PDFTextStripper().getText(document);
            }
        }
        if (lower.endsWith(".docx")) {
            try (XWPFDocument document = new XWPFDocument(Files.newInputStream(path))) {
                StringBuilder builder = new StringBuilder();
                document.getParagraphs().forEach(paragraph -> builder.append(paragraph.getText()).append('\n'));
                return builder.toString();
            }
        }
        return Files.readString(path);
    }

    private String find(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? matcher.group() : null;
    }
}
