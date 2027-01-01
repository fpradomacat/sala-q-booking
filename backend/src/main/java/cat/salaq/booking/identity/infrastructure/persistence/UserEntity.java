package cat.salaq.booking.identity.infrastructure.persistence;

import cat.salaq.booking.identity.domain.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "app_user")
class UserEntity {

    @Id private UUID id;

    @Column(nullable = false)
    private String email;

    @Column(name = "display_name", nullable = false)
    private String displayName;

    private String phone;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(name = "consent_policy_version")
    private String consentPolicyVersion;

    @Column(name = "consent_accepted_at")
    private Instant consentAcceptedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    protected UserEntity() {}

    UserEntity(
            UUID id,
            String email,
            String displayName,
            String phone,
            String passwordHash,
            Role role,
            String consentPolicyVersion,
            Instant consentAcceptedAt,
            Instant createdAt,
            boolean emailVerified) {
        this.id = id;
        this.email = email;
        this.displayName = displayName;
        this.phone = phone;
        this.passwordHash = passwordHash;
        this.role = role;
        this.consentPolicyVersion = consentPolicyVersion;
        this.consentAcceptedAt = consentAcceptedAt;
        this.createdAt = createdAt;
        this.emailVerified = emailVerified;
    }

    UUID getId() {
        return id;
    }

    String getEmail() {
        return email;
    }

    String getDisplayName() {
        return displayName;
    }

    String getPhone() {
        return phone;
    }

    String getPasswordHash() {
        return passwordHash;
    }

    Role getRole() {
        return role;
    }

    String getConsentPolicyVersion() {
        return consentPolicyVersion;
    }

    Instant getConsentAcceptedAt() {
        return consentAcceptedAt;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    boolean isEmailVerified() {
        return emailVerified;
    }
}
