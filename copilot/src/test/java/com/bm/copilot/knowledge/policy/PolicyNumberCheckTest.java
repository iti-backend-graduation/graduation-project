package com.bm.copilot.knowledge.policy;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Every number in an answer must appear in its evidence; citation markers and list numbers are not claims. */
class PolicyNumberCheckTest {

    private final PolicyValidationAgent agent = new PolicyValidationAgent();

    @Test
    void anInventedAmountIsRejected() {
        ValidationResult result = agent.validate(List.of("The card replacement fee is EGP 100."),
                "The replacement fee is EGP 250 [1].");

        assertThat(result.supported()).isFalse();
        assertThat(result.unsupportedClaims()).containsExactly(PolicyValidationAgent.UNSUPPORTED_NUMBERS);
    }

    @Test
    void numberedStepsCitationsAndThousandsSeparatorsAreAccepted() {
        ValidationResult result = agent.validate(
                List.of("The minimum opening deposit is EGP 5,000 and proof of address must not be older than 3 months."),
                "To open the account: 1. Bring a proof of address not older than 3 months [1]. 2. Deposit EGP 5000 [1].");

        assertThat(result.supported()).isTrue();
    }

    @Test
    void aNumberWrittenAsAWordInTheEvidenceIsAccepted() {
        assertThat(agent.validate(List.of("Cards expire after five years"), "Cards expire after 5 years [1].").supported())
                .isTrue();
    }

    @Test
    void timesAreCheckedLikeOtherNumbers() {
        List<String> hours = List.of("Branches operate Sunday through Thursday from 8:30 to 15:00.");

        assertThat(agent.validate(hours, "Branches open from 8:30 to 15:00 [1].").supported()).isTrue();
        assertThat(agent.validate(hours, "Branches open from 8:30 to 17:00 [1].").supported()).isFalse();
    }
}
