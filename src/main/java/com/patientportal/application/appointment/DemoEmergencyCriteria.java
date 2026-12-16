package com.patientportal.application.appointment;

import com.patientportal.domain.appointment.model.AppointmentIntake;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

@Component
public class DemoEmergencyCriteria {
    static final String VERSION = "demo-v1";
    private static final List<Criterion> CRITERIA = List.of(
            criterion("CHEST_PAIN", "chest pain|pain in (?:my|the|his|her|their) chest"),
            criterion("BREATHING_DIFFICULTY",
                    "difficulty breathing|breathing difficulty|trouble breathing|shortness of breath|short of breath|can't breathe|cannot breathe"),
            criterion("STROKE_SIGNS", "facial droop(?:ing)?|drooping face|slurred speech|one-sided weakness"),
            criterion("SEVERE_BLEEDING", "severe bleeding|heavy bleeding|uncontrolled bleeding|bleeding (?:heavily|won't stop|will not stop)"));
    private static final Pattern CLAUSE = Pattern.compile(
            "[.!?;\\n]+|\\b(?:but|however|yet|although|except)\\b"
                    + "|,?\\s+\\b(?:and|or)\\s+(?=(?:i|he|she|we|they|it|there|now|has|have)\\b)");
    private static final String NEGATED_ITEMS = CRITERIA.stream()
            .map(criterion -> criterion.phrase().pattern())
            .reduce("fever|cough|headache|nausea|vomiting", (items, phrase) -> items + "|" + phrase);
    private static final Pattern DENIAL = Pattern.compile(
            "\\b(?:no|denies|deny|denied|without|negative for|(?:don't|do not|doesn't|does not) (?:have|report)"
                    + "|not(?: having| experiencing| reporting)?)\\s+"
                    + "(?:(?:" + NEGATED_ITEMS + ")(?:\\s*,\\s*(?:(?:or|and)\\s+)?|\\s+(?:or|and)\\s+)){0,5}"
                    + "(?:any\\s+)?$");
    private static final Pattern UNCERTAIN_DENIAL = Pattern.compile(
            "\\b(?:may|might|possibly|maybe|unsure|unclear|not sure|don't know|do not know)\\b");
    private static final Pattern TRAILING_DENIAL = Pattern.compile(
            "^\\s*(?:(?::\\s*)?(?:is\\s+)?(?:denied|absent)|:\\s*(?:no|none))\\s*(?:,|$)");

    private final boolean enabled;

    public DemoEmergencyCriteria(@Value("${portal.appointments.demo-emergency-override:false}") boolean enabled) {
        this.enabled = enabled;
    }

    public Optional<String> match(AppointmentIntake intake) {
        if (!enabled || intake == null) {
            return Optional.empty();
        }
        return matchText(intake.reasonForVisit()).or(() -> matchText(intake.symptoms()));
    }

    private Optional<String> matchText(String text) {
        if (text == null) {
            return Optional.empty();
        }
        for (String clause : CLAUSE.split(text.toLowerCase(Locale.ROOT).replace('’', '\''))) {
            for (Criterion criterion : CRITERIA) {
                var match = criterion.phrase().matcher(clause);
                while (match.find()) {
                    String preceding = clause.substring(0, match.start());
                    boolean clearlyDenied = DENIAL.matcher(preceding).find()
                            || TRAILING_DENIAL.matcher(clause.substring(match.end())).find();
                    if (!clearlyDenied || UNCERTAIN_DENIAL.matcher(preceding).find()) {
                        return Optional.of(criterion.id());
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static Criterion criterion(String id, String alternatives) {
        return new Criterion(id, Pattern.compile("\\b(?:" + alternatives + ")\\b"));
    }

    private record Criterion(String id, Pattern phrase) {
    }
}
