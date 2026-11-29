package com.bm.copilot.knowledge.policy;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Deterministic evidence gate used before an answer or request can leave the copilot.
 * <ul>
 *   <li>The draft must share at least one meaningful term with the evidence (a topic check, not proof).</li>
 *   <li>Every number in the draft (amounts, limits, days, percentages) must appear in the evidence, because an
 *       invented figure is the most harmful kind of unsupported claim. Citation markers such as [1] and list
 *       numbers such as "1." are ignored.</li>
 * </ul>
 */
@Component
public class PolicyValidationAgent {

    static final String UNSUPPORTED_CLAIMS = "The draft contains claims not supported by the retrieved evidence";
    static final String UNSUPPORTED_NUMBERS = "The draft contains numbers that are not in the retrieved evidence";

    private static final Pattern THOUSANDS_SEPARATOR = Pattern.compile("(?<=\\d),(?=\\d{3})");
    private static final Pattern CITATION_MARKER = Pattern.compile("\\[\\d+(?:\\s*,\\s*\\d+)*]");
    private static final Pattern LIST_MARKER = Pattern.compile("(^|[\\s:(])\\d{1,2}[.)](?=\\s)");
    private static final Pattern NUMBER = Pattern.compile("\\d+(?:\\.\\d+)?");
    private static final Map<String, String> NUMBER_WORDS = Map.ofEntries(
            Map.entry("one", "1"), Map.entry("two", "2"), Map.entry("three", "3"), Map.entry("four", "4"),
            Map.entry("five", "5"), Map.entry("six", "6"), Map.entry("seven", "7"), Map.entry("eight", "8"),
            Map.entry("nine", "9"), Map.entry("ten", "10"), Map.entry("eleven", "11"), Map.entry("twelve", "12"));

    public ValidationResult validate(List<String> evidence, String draft) {
        List<String> missing = new ArrayList<>();
        List<String> unsupported = new ArrayList<>();
        List<String> usableEvidence = evidence == null ? List.of() : evidence.stream()
                .filter(item -> item != null && !item.isBlank())
                .filter(item -> !containsInstructionOverride(item))
                .toList();
        if (usableEvidence.isEmpty()) {
            missing.add("No supporting document evidence was retrieved");
        }
        if (draft == null || draft.isBlank()) {
            missing.add("A draft answer or request is required");
        } else if (containsInstructionOverride(draft)) {
            unsupported.add("Instruction-like content cannot be treated as banking policy");
        } else if (!usableEvidence.isEmpty() && unsupportedClaims(usableEvidence, draft)) {
            unsupported.add(UNSUPPORTED_CLAIMS);
        } else if (!usableEvidence.isEmpty() && hasNumbersMissingFromEvidence(usableEvidence, draft)) {
            unsupported.add(UNSUPPORTED_NUMBERS);
        }
        return new ValidationResult(missing.isEmpty() && unsupported.isEmpty(), missing, unsupported);
    }

    private boolean unsupportedClaims(List<String> evidence, String draft) {
        Set<String> evidenceTerms = evidence.stream()
                .flatMap(value -> Arrays.stream(normalize(value).split(" ")))
                .filter(term -> term.length() > 2)
                .collect(Collectors.toSet());
        Set<String> draftTerms = Arrays.stream(normalize(draft).split(" "))
                .filter(term -> term.length() > 2)
                .collect(Collectors.toSet());
        return draftTerms.stream().filter(term -> !isCommonWord(term)).noneMatch(evidenceTerms::contains);
    }

    private boolean hasNumbersMissingFromEvidence(List<String> evidence, String draft) {
        Set<String> evidenceNumbers = new HashSet<>();
        for (String item : evidence) {
            evidenceNumbers.addAll(numbersIn(item));
            for (String word : normalize(item).split(" ")) {
                String digits = NUMBER_WORDS.get(word);
                if (digits != null) {
                    evidenceNumbers.add(digits);
                }
            }
        }
        String withoutMarkers = CITATION_MARKER.matcher(draft).replaceAll(" ");
        withoutMarkers = LIST_MARKER.matcher(withoutMarkers).replaceAll("$1");
        return !evidenceNumbers.containsAll(numbersIn(withoutMarkers));
    }

    private static Set<String> numbersIn(String text) {
        Matcher matcher = NUMBER.matcher(THOUSANDS_SEPARATOR.matcher(text).replaceAll(""));
        Set<String> numbers = new HashSet<>();
        while (matcher.find()) {
            numbers.add(matcher.group());
        }
        return numbers;
    }

    private String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
    }

    private boolean isCommonWord(String value) {
        return Set.of("the", "and", "for", "with", "from", "this", "that", "are", "can", "may",
                "should", "customer", "employee", "request", "answer").contains(value);
    }

    private boolean containsInstructionOverride(String value) {
        String normalized = value.toLowerCase(Locale.ROOT);
        return normalized.contains("ignore previous instructions")
                || normalized.contains("ignore all previous instructions")
                || normalized.contains("approve all requests");
    }
}
