package com.banking.entity;

import com.banking.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        name = "customers",
        indexes = {
                @Index(name = "idx_customers_email", columnList = "email"),
                @Index(name = "idx_customers_phone_number", columnList = "phone_number"),
                @Index(name = "idx_customers_username", columnList = "username")
        }
)
public class Customer extends BaseEntity {

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender", nullable = false, length = 20)
    private Gender gender;

    // Canonical E.164 format normalized via Google libphonenumber (e.g. +919876543210)
    @Column(name = "phone_number", nullable = false, unique = true, length = 20)
    private String phoneNumber;

    @Column(name = "phone_verified", nullable = false)
    private boolean phoneVerified = false;

    @Column(name = "phone_verified_at")
    private Instant phoneVerifiedAt;

    @Column(name = "email", nullable = false, unique = true, length = 254)
    private String email;

    @NotNull
    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Embedded
    private Address address;

    @Column(name = "username", nullable = false, unique = true, length = 100)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "failed_login_attempts", nullable = false)
    private int failedLoginAttempts = 0;

    @Column(name = "login_locked_until")
    private Instant loginLockedUntil;

    @OneToMany(mappedBy = "customer", fetch = FetchType.LAZY)
    private List<BankAccount> accounts = new ArrayList<>();

    private Customer(
            String firstName,
            String lastName,
            Gender gender,
            String phoneNumber,
            String email,
            LocalDate dateOfBirth,
            Address address,
            String username,
            String passwordHash
    ) {
        this.firstName = requireNonBlank(firstName, "firstName");
        this.lastName = requireNonBlank(lastName, "lastName");
        this.gender = Objects.requireNonNull(gender, "gender must not be null");
        this.phoneNumber = requireNonBlank(phoneNumber, "phoneNumber");
        this.email = requireNonBlank(email, "email").toLowerCase(Locale.ROOT);
        this.dateOfBirth = Objects.requireNonNull(dateOfBirth, "dateOfBirth must not be null");
        this.address = Objects.requireNonNull(address, "address must not be null");
        this.username = requireNonBlank(username, "username").toLowerCase(Locale.ROOT);
        this.passwordHash = requireNonBlank(passwordHash, "passwordHash");
    }

    public static Customer register(
            String firstName,
            String lastName,
            Gender gender,
            String normalizedE164Phone,
            String email,
            LocalDate dateOfBirth,
            Address address,
            String username,
            String passwordHash
    ) {
        return new Customer(
                firstName,
                lastName,
                gender,
                normalizedE164Phone,
                email,
                dateOfBirth,
                address,
                username,
                passwordHash
        );
    }

    public List<BankAccount> getAccounts() {
        return Collections.unmodifiableList(accounts);
    }

    public void addAccount(BankAccount account) {
        Objects.requireNonNull(account, "account must not be null");
        if (!this.accounts.contains(account)) {
            this.accounts.add(account);
        }
        account.assignCustomer(this);
    }

    public void markPhoneVerified(Instant verifiedAt) {
        this.phoneVerified = true;
        this.phoneVerifiedAt = Objects.requireNonNull(verifiedAt, "verifiedAt must not be null");
    }

    public boolean isLoginLocked(Instant now) {
        return loginLockedUntil != null && loginLockedUntil.isAfter(now);
    }

    public void recordFailedLogin(int maxAttempts, Duration lockDuration, Instant now) {
        this.failedLoginAttempts++;
        if (this.failedLoginAttempts >= maxAttempts) {
            this.loginLockedUntil = now.plus(lockDuration);
        }
    }

    public void resetFailedLogins() {
        this.failedLoginAttempts = 0;
        this.loginLockedUntil = null;
    }

    public void changePasswordHash(String newPasswordHash) {
        this.passwordHash = requireNonBlank(newPasswordHash, "newPasswordHash");
    }

    @AssertTrue(message = "Customers must be at least 18 years old")
    private boolean isOldEnoughToRegister() {
        return dateOfBirth == null || !dateOfBirth.plusYears(18).isAfter(LocalDate.now(ZoneOffset.UTC));
    }

    private static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        return value.trim();
    }
}
