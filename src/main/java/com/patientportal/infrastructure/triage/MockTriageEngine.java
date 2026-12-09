package com.patientportal.infrastructure.triage;

import com.patientportal.application.triage.TriageEngine;
import org.springframework.stereotype.Component;

@Component
public class MockTriageEngine implements TriageEngine {
    @Override
    public Integer score(Input input) {
        return 50;
    }
}
