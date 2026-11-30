package com.banking.entity;

import com.banking.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Locale;
import java.util.Objects;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        name = "branches",
        indexes = {
                @Index(name = "idx_branches_branch_code", columnList = "branch_code"),
                @Index(name = "idx_branches_ifsc_code", columnList = "ifsc_code")
        }
)
public class Branch extends BaseEntity {

    @Column(name = "branch_code", nullable = false, unique = true, updatable = false, length = 10)
    private String branchCode;

    @Column(name = "ifsc_code", nullable = false, unique = true, updatable = false, length = 11)
    private String ifscCode;

    @Column(name = "name", nullable = false, unique = true, length = 100)
    private String name;

    @Embedded
    private Address address;

    private Branch(String branchCode, String ifscCode, String name, Address address) {
        this.branchCode = requireNonBlank(branchCode, "branchCode").toUpperCase(Locale.ROOT);
        this.ifscCode = requireNonBlank(ifscCode, "ifscCode").toUpperCase(Locale.ROOT);
        this.name = requireNonBlank(name, "name");
        this.address = Objects.requireNonNull(address, "address must not be null");
    }

    public static Branch create(String branchCode, String ifscCode, String name, Address address) {
        return new Branch(branchCode, ifscCode, name, address);
    }

    public void rename(String newName) {
        this.name = requireNonBlank(newName, "name");
    }

    public void updateAddress(Address newAddress) {
        this.address = Objects.requireNonNull(newAddress, "address must not be null");
    }

    private static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        return value.trim();
    }
}
