package com.hugocorrales.apachas.settlement;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByGroupIdOrderByPaidOnDescIdDesc(Long groupId);

    Optional<Payment> findByIdAndGroupId(Long id, Long groupId);

    @Query("""
            select new com.hugocorrales.apachas.settlement.MemberTotal(p.from.id, sum(p.amountCents))
            from Payment p where p.from.id in :memberIds group by p.from.id
            """)
    List<MemberTotal> sentBy(Collection<Long> memberIds);

    @Query("""
            select new com.hugocorrales.apachas.settlement.MemberTotal(p.to.id, sum(p.amountCents))
            from Payment p where p.to.id in :memberIds group by p.to.id
            """)
    List<MemberTotal> receivedBy(Collection<Long> memberIds);

    @Modifying
    @Query("delete from Payment p where p.group.id = :groupId")
    void deleteByGroup(Long groupId);
}
