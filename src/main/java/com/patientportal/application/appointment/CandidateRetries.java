package com.patientportal.application.appointment;

import com.patientportal.application.triage.TriageEngine;
import com.patientportal.application.triage.TriageEngineUnavailableException;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.function.Supplier;

/**
 * A request-level retry around transactional use cases. Only candidate contention can retry.
 * The scoring outcome stays in memory across attempts and is committed with the winning attempt.
 */
public final class CandidateRetries {
    private static final int MAX_ATTEMPTS = 3;
    private static final ThreadLocal<Attempt> CURRENT = new ThreadLocal<>();

    private CandidateRetries() {
    }

    public static <T> T run(Supplier<T> operation) {
        if (CURRENT.get() != null || TransactionSynchronizationManager.isActualTransactionActive()) {
            return operation.get();
        }
        var attempt = new Attempt();
        CURRENT.set(attempt);
        try {
            for (int index = 1; ; index++) {
                attempt.retryAllowed = index < MAX_ATTEMPTS;
                attempt.retried = index > 1;
                try {
                    return operation.get();
                } catch (CandidateLost failure) {
                    if (!attempt.retryAllowed) {
                        throw failure;
                    }
                }
            }
        } finally {
            CURRENT.remove();
        }
    }

    static void retryIfPossible() {
        var attempt = CURRENT.get();
        if (attempt != null && attempt.retryAllowed) {
            throw new CandidateLost();
        }
    }

    static boolean wasRetried() {
        return CURRENT.get() != null && CURRENT.get().retried;
    }

    public static Integer score(TriageEngine engine, TriageEngine.Input input) throws TriageEngineUnavailableException {
        var attempt = CURRENT.get();
        if (attempt == null) {
            return engine.score(input);
        }
        if (!input.equals(attempt.input)) {
            attempt.input = null;
            attempt.score = null;
            attempt.failure = null;
            try {
                attempt.score = engine.score(input);
            } catch (TriageEngineUnavailableException failure) {
                attempt.failure = failure;
            }
            attempt.input = input;
        }
        if (attempt.failure != null) {
            throw attempt.failure;
        }
        return attempt.score;
    }

    private static final class Attempt {
        private boolean retryAllowed;
        private boolean retried;
        private TriageEngine.Input input;
        private Integer score;
        private TriageEngineUnavailableException failure;
    }

    private static final class CandidateLost extends RuntimeException {
    }
}
