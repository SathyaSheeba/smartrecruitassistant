package com.smartrecruitassistant.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "match_feedback")
public class MatchFeedback {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "application_id", nullable = false)
    private Application application;

    @Column(name = "skill_overlap", nullable = false)
    private double skillOverlap;

    @Column(name = "required_coverage", nullable = false)
    private double requiredCoverage;

    @Column(name = "experience_fit", nullable = false)
    private double experienceFit;

    @Column(name = "location_match", nullable = false)
    private double locationMatch;

    @Column(name = "recency_score", nullable = false)
    private double recencyScore;

    @Column(name = "rejection_pressure", nullable = false)
    private double rejectionPressure;

    @Column(name = "interview_history", nullable = false)
    private double interviewHistory;

    @Column(name = "prior_selected", nullable = false)
    private double priorSelected;

    @Column(nullable = false)
    private int shortlisted;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Application getApplication() { return application; }
    public void setApplication(Application application) { this.application = application; }
    public double getSkillOverlap() { return skillOverlap; }
    public void setSkillOverlap(double skillOverlap) { this.skillOverlap = skillOverlap; }
    public double getRequiredCoverage() { return requiredCoverage; }
    public void setRequiredCoverage(double requiredCoverage) { this.requiredCoverage = requiredCoverage; }
    public double getExperienceFit() { return experienceFit; }
    public void setExperienceFit(double experienceFit) { this.experienceFit = experienceFit; }
    public double getLocationMatch() { return locationMatch; }
    public void setLocationMatch(double locationMatch) { this.locationMatch = locationMatch; }
    public double getRecencyScore() { return recencyScore; }
    public void setRecencyScore(double recencyScore) { this.recencyScore = recencyScore; }
    public double getRejectionPressure() { return rejectionPressure; }
    public void setRejectionPressure(double rejectionPressure) { this.rejectionPressure = rejectionPressure; }
    public double getInterviewHistory() { return interviewHistory; }
    public void setInterviewHistory(double interviewHistory) { this.interviewHistory = interviewHistory; }
    public double getPriorSelected() { return priorSelected; }
    public void setPriorSelected(double priorSelected) { this.priorSelected = priorSelected; }
    public int getShortlisted() { return shortlisted; }
    public void setShortlisted(int shortlisted) { this.shortlisted = shortlisted; }
    public Instant getCreatedAt() { return createdAt; }
}
