package com.hugocorrales.apachas.settlement;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.hugocorrales.apachas.activity.ActivityService;
import com.hugocorrales.apachas.common.ApiException;
import com.hugocorrales.apachas.common.Money;
import com.hugocorrales.apachas.expense.ExpenseRepository;
import com.hugocorrales.apachas.expense.ExpenseRepository.CategoryTotal;
import com.hugocorrales.apachas.expense.SplitCalculator;
import com.hugocorrales.apachas.group.GroupAccess;
import com.hugocorrales.apachas.group.Member;
import com.hugocorrales.apachas.group.MemberRepository;
import com.hugocorrales.apachas.user.CurrentUser;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class SettlementService {

    private final MemberRepository members;
    private final ExpenseRepository expenses;
    private final PaymentRepository payments;
    private final BalanceService balances;
    private final GroupAccess access;
    private final ActivityService activity;

    public SettlementService(MemberRepository members, ExpenseRepository expenses, PaymentRepository payments,
            BalanceService balances, GroupAccess access, ActivityService activity) {
        this.members = members;
        this.expenses = expenses;
        this.payments = payments;
        this.balances = balances;
        this.access = access;
        this.activity = activity;
    }

    public record MemberBalance(Long memberId, long netCents) {
    }

    public record Summary(long totalCents, List<MemberBalance> balances, List<DebtSimplifier.Transfer> transfers,
            boolean optimal, List<CategoryTotal> categories) {
    }

    @Transactional(readOnly = true)
    public Summary summary(Long groupId, CurrentUser user) {
        access.requireMember(groupId, user.id());
        List<Long> ids = members.findByGroupIdOrderById(groupId).stream().map(Member::getId).toList();
        Map<Long, Long> net = balances.netByMember(ids);
        DebtSimplifier.Plan plan = DebtSimplifier.simplify(net);
        List<CategoryTotal> categories = expenses.totalsByCategory(groupId);
        return new Summary(
                categories.stream().mapToLong(CategoryTotal::amountCents).sum(),
                net.entrySet().stream().map(e -> new MemberBalance(e.getKey(), e.getValue())).toList(),
                plan.transfers(), plan.optimal(), categories);
    }

    @Transactional(readOnly = true)
    public List<Payment> payments(Long groupId, CurrentUser user) {
        access.requireMember(groupId, user.id());
        return payments.findByGroupIdOrderByPaidOnDescIdDesc(groupId);
    }

    public Payment pay(Long groupId, Long fromId, Long toId, long amountCents, LocalDate paidOn, CurrentUser user) {
        Member me = access.requireMember(groupId, user.id());
        if (fromId.equals(toId)) {
            throw ApiException.badRequest("Quien paga y quien cobra no pueden ser la misma persona.");
        }
        if (amountCents <= 0 || amountCents > SplitCalculator.MAX_AMOUNT_CENTS) {
            throw ApiException.badRequest("El importe debe estar entre 0,01 y 1.000.000,00.");
        }
        Member from = access.memberOf(groupId, fromId);
        Member to = access.memberOf(groupId, toId);
        Payment payment = payments.save(new Payment(me.getGroup(), from, to, amountCents, paidOn));
        activity.record(me, "apuntó un pago: " + describe(payment, me));
        return payment;
    }

    public void deletePayment(Long groupId, Long paymentId, CurrentUser user) {
        Member me = access.requireMember(groupId, user.id());
        Payment payment = payments.findByIdAndGroupId(paymentId, groupId)
                .orElseThrow(() -> ApiException.notFound("Ese pago ya no existe."));
        activity.record(me, "borró un pago: " + describe(payment, me));
        payments.delete(payment);
    }

    private static String describe(Payment payment, Member me) {
        return payment.getFrom().getDisplayName() + " a " + payment.getTo().getDisplayName() + ", "
                + Money.format(payment.getAmountCents()) + " " + me.getGroup().getCurrency();
    }
}
