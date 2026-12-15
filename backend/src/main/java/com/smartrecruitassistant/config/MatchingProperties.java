package com.smartrecruitassistant.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.matching")
public class MatchingProperties {

    private double skillWeight = 0.60;
    private double experienceWeight = 0.25;
    private double locationWeight = 0.15;
    private double mlBlend = 0.30;

    public double getSkillWeight() { return skillWeight; }
    public void setSkillWeight(double skillWeight) { this.skillWeight = skillWeight; }
    public double getExperienceWeight() { return experienceWeight; }
    public void setExperienceWeight(double experienceWeight) { this.experienceWeight = experienceWeight; }
    public double getLocationWeight() { return locationWeight; }
    public void setLocationWeight(double locationWeight) { this.locationWeight = locationWeight; }
    public double getMlBlend() { return mlBlend; }
    public void setMlBlend(double mlBlend) { this.mlBlend = mlBlend; }
}
