package com.hugocorrales.apachas.settlement;

import java.time.Instant;
import java.time.LocalDate;

import com.hugocorrales.apachas.group.ExpenseGroup;
import com.hugocorrales.apachas.group.Member;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/** Dinero que una persona ha devuelto a otra para saldar cuentas. */
@Entity
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    private ExpenseGroup group;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "from_member_id")
    private Member from;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "to_member_id")
    private Member to;
    private long amountCents;
    private LocalDate paidOn;
    private Instant createdAt = Instant.now();

    protected Payment() {
    }

    public Payment(ExpenseGroup group, Member from, Member to, long amountCents, LocalDate paidOn) {
        this.group = group;
        this.from = from;
        this.to = to;
        this.amountCents = amountCents;
        this.paidOn = paidOn;
    }

    public Long getId() {
        return id;
    }

    public Member getFrom() {
        return from;
    }

    public Member getTo() {
        return to;
    }

    public long getAmountCents() {
        return amountCents;
    }

    public LocalDate getPaidOn() {
        return paidOn;
    }
}
