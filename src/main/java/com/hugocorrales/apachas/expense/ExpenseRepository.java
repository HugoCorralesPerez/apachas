package com.hugocorrales.apachas.expense;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.hugocorrales.apachas.settlement.MemberTotal;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    Optional<Expense> findByIdAndGroupId(Long id, Long groupId);

    @Query(value = """
            select e from Expense e join fetch e.payer
            where e.group.id = :groupId
              and (:category is null or e.category = :category)
              and lower(e.description) like :pattern escape '!'
            order by e.spentOn desc, e.id desc
            """, countQuery = """
            select count(e) from Expense e
            where e.group.id = :groupId
              and (:category is null or e.category = :category)
              and lower(e.description) like :pattern escape '!'
            """)
    Page<Expense> search(Long groupId, Category category, String pattern, Pageable pageable);

    @Query("select e from Expense e join fetch e.payer where e.group.id = :groupId order by e.spentOn, e.id")
    List<Expense> findForExport(Long groupId);

    @Query("""
            select new com.hugocorrales.apachas.settlement.MemberTotal(e.payer.id, sum(e.amountCents))
            from Expense e where e.payer.id in :memberIds group by e.payer.id
            """)
    List<MemberTotal> paidBy(Collection<Long> memberIds);

    @Query("""
            select new com.hugocorrales.apachas.settlement.MemberTotal(s.member.id, sum(s.amountCents))
            from ExpenseShare s where s.member.id in :memberIds group by s.member.id
            """)
    List<MemberTotal> owedBy(Collection<Long> memberIds);

    record CategoryTotal(Category category, long amountCents) {
    }

    @Query("""
            select new com.hugocorrales.apachas.expense.ExpenseRepository$CategoryTotal(
                e.category, sum(e.amountCents))
            from Expense e where e.group.id = :groupId
            group by e.category order by sum(e.amountCents) desc
            """)
    List<CategoryTotal> totalsByCategory(Long groupId);

    /** Los repartos se borran en cascada en la base de datos. */
    @Modifying
    @Query("delete from Expense e where e.group.id = :groupId")
    void deleteByGroup(Long groupId);
}
