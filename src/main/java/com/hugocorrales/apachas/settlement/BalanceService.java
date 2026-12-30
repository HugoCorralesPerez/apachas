package com.hugocorrales.apachas.settlement;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.hugocorrales.apachas.expense.ExpenseRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Calcula saldos a partir de los movimientos. No se guardan en ninguna tabla:
 * así nunca pueden quedarse desfasados respecto a los gastos.
 */
@Service
public class BalanceService {

    private final ExpenseRepository expenses;
    private final PaymentRepository payments;

    public BalanceService(ExpenseRepository expenses, PaymentRepository payments) {
        this.expenses = expenses;
        this.payments = payments;
    }

    /** Positivo: le deben dinero. Negativo: debe dinero. */
    @Transactional(readOnly = true)
    public Map<Long, Long> netByMember(Collection<Long> memberIds) {
        Map<Long, Long> net = new LinkedHashMap<>();
        memberIds.forEach(id -> net.put(id, 0L));
        if (memberIds.isEmpty()) {
            return net;
        }
        add(net, expenses.paidBy(memberIds), 1);
        add(net, expenses.owedBy(memberIds), -1);
        add(net, payments.sentBy(memberIds), 1);
        add(net, payments.receivedBy(memberIds), -1);
        return net;
    }

    private static void add(Map<Long, Long> net, List<MemberTotal> totals, int sign) {
        totals.forEach(t -> net.merge(t.memberId(), sign * t.cents(), Long::sum));
    }
}
