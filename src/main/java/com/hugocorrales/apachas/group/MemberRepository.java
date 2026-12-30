package com.hugocorrales.apachas.group;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface MemberRepository extends JpaRepository<Member, Long> {

    List<Member> findByGroupIdOrderById(Long groupId);

    Optional<Member> findByIdAndGroupId(Long id, Long groupId);

    @Query("select m from Member m join fetch m.group where m.group.id = :groupId and m.userId = :userId")
    Optional<Member> findInGroup(Long groupId, Long userId);

    @Query("select m from Member m join fetch m.group where m.userId = :userId order by m.group.id desc")
    List<Member> findByUser(Long userId);

    boolean existsByGroupIdAndDisplayNameIgnoreCase(Long groupId, String displayName);

    long countByGroupId(Long groupId);

    /** Reclama un hueco sin cuenta. Devuelve 0 si otra persona se ha adelantado. */
    @Modifying
    @Query("update Member m set m.userId = :userId where m.id = :id and m.group.id = :groupId and m.userId is null")
    int claim(Long id, Long groupId, Long userId);

    @Query("""
            select (exists (select 1 from Expense e where e.payer.id = :id)
                or exists (select 1 from ExpenseShare s where s.member.id = :id)
                or exists (select 1 from Payment p where p.from.id = :id or p.to.id = :id))
            from Member m where m.id = :id
            """)
    boolean hasMovements(Long id);

    /** Vacía la sesión de JPA: si no, quedarían en memoria miembros ya borrados que apuntan al grupo. */
    @Modifying(clearAutomatically = true)
    @Query("delete from Member m where m.group.id = :groupId")
    void deleteByGroup(Long groupId);
}
