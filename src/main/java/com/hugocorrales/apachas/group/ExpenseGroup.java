package com.hugocorrales.apachas.group;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class ExpenseGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    @Enumerated(EnumType.STRING)
    private Currency currency;
    private String inviteCode;
    private Long ownerId;
    private Instant createdAt = Instant.now();

    protected ExpenseGroup() {
    }

    public ExpenseGroup(String name, Currency currency, String inviteCode, Long ownerId) {
        this.name = name;
        this.currency = currency;
        this.inviteCode = inviteCode;
        this.ownerId = ownerId;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Currency getCurrency() {
        return currency;
    }

    public String getInviteCode() {
        return inviteCode;
    }

    public void setInviteCode(String inviteCode) {
        this.inviteCode = inviteCode;
    }

    public Long getOwnerId() {
        return ownerId;
    }
}
