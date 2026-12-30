package com.hugocorrales.apachas.expense;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.hugocorrales.apachas.group.ExpenseGroup;
import com.hugocorrales.apachas.group.Member;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Version;

@Entity
public class Expense {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    private ExpenseGroup group;
    private String description;
    private long amountCents;
    @ManyToOne(fetch = FetchType.LAZY)
    private Member payer;
    private LocalDate spentOn;
    @Enumerated(EnumType.STRING)
    private Category category;
    @Enumerated(EnumType.STRING)
    private SplitType splitType;
    @OneToMany(mappedBy = "expense", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<ExpenseShare> shares = new ArrayList<>();
    private Instant createdAt = Instant.now();
    private Instant updatedAt = createdAt;
    /** Bloqueo optimista: si dos personas editan a la vez, la segunda recibe un 409. */
    @Version
    private long version;

    protected Expense() {
    }

    public Expense(ExpenseGroup group) {
        this.group = group;
    }

    /** Participante con su peso y los céntimos ya calculados. */
    record Portion(Member member, long amountCents, long weight) {
    }

    void update(String description, long amountCents, Member payer, LocalDate spentOn, Category category,
            SplitType splitType, List<Portion> portions) {
        this.description = description;
        this.amountCents = amountCents;
        this.payer = payer;
        this.spentOn = spentOn;
        this.category = category;
        this.splitType = splitType;
        // Cambiar solo el reparto no toca esta tabla; actualizar la fecha hace que suba la versión.
        this.updatedAt = Instant.now();
        replaceShares(portions);
    }

    /** Reutiliza las filas existentes para no chocar con la restricción única (gasto, miembro). */
    private void replaceShares(List<Portion> portions) {
        Map<Long, Portion> wanted = portions.stream()
                .collect(Collectors.toMap(p -> p.member().getId(), p -> p));
        shares.removeIf(share -> !wanted.containsKey(share.getMember().getId()));
        Map<Long, ExpenseShare> current = shares.stream()
                .collect(Collectors.toMap(s -> s.getMember().getId(), s -> s));
        for (Portion portion : portions) {
            ExpenseShare share = current.get(portion.member().getId());
            if (share == null) {
                shares.add(new ExpenseShare(this, portion.member(), portion.amountCents(), portion.weight()));
            } else {
                share.update(portion.amountCents(), portion.weight());
            }
        }
    }

    public Long getId() {
        return id;
    }

    public String getDescription() {
        return description;
    }

    public long getAmountCents() {
        return amountCents;
    }

    public Member getPayer() {
        return payer;
    }

    public LocalDate getSpentOn() {
        return spentOn;
    }

    public Category getCategory() {
        return category;
    }

    public SplitType getSplitType() {
        return splitType;
    }

    public List<ExpenseShare> getShares() {
        return shares;
    }

    public long getVersion() {
        return version;
    }
}
