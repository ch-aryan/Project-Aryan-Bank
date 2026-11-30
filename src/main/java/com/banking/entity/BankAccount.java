package com.banking.entity;

import com.banking.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        name = "bank_accounts",
        uniqueConstraints = {
                // MVP enforces 1 CURRENT account per customer; drop this constraint in a future migration for SAVINGS/FD
                @UniqueConstraint(name = "uq_bank_accounts_customer", columnNames = "customer_id")
        },
        indexes = {
                @Index(name = "idx_bank_accounts_account_number", columnList = "account_number"),
                @Index(name = "idx_bank_accounts_branch_id", columnList = "branch_id")
        }
)
public class BankAccount extends BaseEntity {

    private static final String DEFAULT_CURRENCY = "INR";

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false, updatable = false)
    private Customer customer;

    // Format: <branchCode><8-digit PostgreSQL sequence>, e.g. 100110000001
    @Column(name = "account_number", nullable = false, unique = true, updatable = false, length = 20)
    private String accountNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 20)
    private AccountType accountType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private AccountStatus status;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "balance", nullable = false, precision = 19, scale = 4)
    private BigDecimal balance;

    @Column(name = "pin_hash", nullable = false, length = 100)
    private String pinHash;

    @Column(name = "failed_pin_attempts", nullable = false)
    private int failedPinAttempts = 0;

    @Column(name = "pin_locked_until")
    private Instant pinLockedUntil;

    private BankAccount(
            Customer customer,
            String accountNumber,
            Branch branch,
            AccountType accountType,
            String currency,
            String pinHash
    ) {
        this.customer = Objects.requireNonNull(customer, "customer must not be null");
        if (accountNumber == null || accountNumber.isBlank()) {
            throw new IllegalArgumentException("accountNumber must not be blank");
        }
        if (pinHash == null || pinHash.isBlank()) {
            throw new IllegalArgumentException("pinHash must not be blank");
        }
        this.accountNumber = accountNumber.trim();
        this.branch = Objects.requireNonNull(branch, "branch must not be null");
        this.accountType = Objects.requireNonNull(accountType, "accountType must not be null");
        this.status = AccountStatus.ACTIVE;
        this.currency = (currency == null || currency.isBlank()) ? DEFAULT_CURRENCY : currency.trim().toUpperCase();
        this.balance = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        this.pinHash = pinHash;
    }

    public static BankAccount openCurrentAccount(
            Customer customer,
            Branch branch,
            String accountNumber,
            String pinHash
    ) {
        BankAccount account = new BankAccount(
                customer,
                accountNumber,
                branch,
                AccountType.CURRENT,
                DEFAULT_CURRENCY,
                pinHash
        );
        customer.addAccount(account);
        return account;
    }

    void assignCustomer(Customer customer) {
        this.customer = Objects.requireNonNull(customer, "customer must not be null");
    }

    public boolean isPinLocked(Instant now) {
        return pinLockedUntil != null && pinLockedUntil.isAfter(now);
    }

    public void recordFailedPinAttempt(int maxAttempts, Duration lockDuration, Instant now) {
        this.failedPinAttempts++;
        if (this.failedPinAttempts >= maxAttempts) {
            this.pinLockedUntil = now.plus(lockDuration);
        }
    }

    public void resetFailedPinAttempts() {
        this.failedPinAttempts = 0;
        this.pinLockedUntil = null;
    }

    public void freeze() {
        if (this.status == AccountStatus.CLOSED) {
            throw new IllegalStateException("Closed account cannot be frozen");
        }
        this.status = AccountStatus.FROZEN;
    }

    public void unfreeze() {
        if (this.status == AccountStatus.CLOSED) {
            throw new IllegalStateException("Closed account cannot be reactivated");
        }
        this.status = AccountStatus.ACTIVE;
    }

    public void close() {
        this.status = AccountStatus.CLOSED;
        deactivate();
    }
}
