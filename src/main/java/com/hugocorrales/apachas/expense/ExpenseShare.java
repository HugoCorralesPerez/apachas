package com.hugocorrales.apachas.expense;

import com.hugocorrales.apachas.group.Member;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

/** Lo que le toca a una persona de un gasto. */
@Entity
public class ExpenseShare {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    private Expense expense;
    @ManyToOne(fetch = FetchType.LAZY)
    private Member member;
    private long amountCents;
    private long weight;

    protected ExpenseShare() {
    }

    ExpenseShare(Expense expense, Member member, long amountCents, long weight) {
        this.expense = expense;
        this.member = member;
        this.amountCents = amountCents;
        this.weight = weight;
    }

    void update(long amountCents, long weight) {
        this.amountCents = amountCents;
        this.weight = weight;
    }

    public Member getMember() {
        return member;
    }

    public long getAmountCents() {
        return amountCents;
    }

    public long getWeight() {
        return weight;
    }
}
