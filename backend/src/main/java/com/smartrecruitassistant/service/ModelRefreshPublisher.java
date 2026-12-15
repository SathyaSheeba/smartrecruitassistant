package com.smartrecruitassistant.service;

import com.smartrecruitassistant.ml.RecruitmentDataChanged;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class ModelRefreshPublisher {

    private final ApplicationEventPublisher publisher;

    public ModelRefreshPublisher(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    public void dataChanged(String reason) {
        publisher.publishEvent(new RecruitmentDataChanged(reason));
    }
}
