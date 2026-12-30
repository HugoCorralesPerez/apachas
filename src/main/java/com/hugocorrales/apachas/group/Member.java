package com.hugocorrales.apachas.group;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

/** Una persona dentro de un grupo. Si {@code userId} es nulo, todavía no tiene cuenta. */
@Entity
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    private ExpenseGroup group;
    private Long userId;
    private String displayName;

    protected Member() {
    }

    public Member(ExpenseGroup group, Long userId, String displayName) {
        this.group = group;
        this.userId = userId;
        this.displayName = displayName;
    }

    public Long getId() {
        return id;
    }

    public ExpenseGroup getGroup() {
        return group;
    }

    public Long getUserId() {
        return userId;
    }

    public String getDisplayName() {
        return displayName;
    }
}
