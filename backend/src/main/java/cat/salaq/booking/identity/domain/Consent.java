package cat.salaq.booking.identity.domain;

import java.time.Instant;
import java.util.Objects;

/** Proof that the person accepted a version of the privacy policy (GDPR). */
public record Consent(String policyVersion, Instant acceptedAt) {

    public Consent {
        Objects.requireNonNull(policyVersion, "policyVersion");
        Objects.requireNonNull(acceptedAt, "acceptedAt");
        if (policyVersion.isBlank()) {
            throw new RuleViolationException("The policy version is required");
        }
    }
}
