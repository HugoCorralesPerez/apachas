package com.hugocorrales.apachas.expense;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.hugocorrales.apachas.activity.ActivityService;
import com.hugocorrales.apachas.common.ApiException;
import com.hugocorrales.apachas.common.Money;
import com.hugocorrales.apachas.expense.Expense.Portion;
import com.hugocorrales.apachas.expense.ExpenseDtos.ExpensePage;
import com.hugocorrales.apachas.expense.ExpenseDtos.ExpenseRequest;
import com.hugocorrales.apachas.expense.ExpenseDtos.ExpenseResponse;
import com.hugocorrales.apachas.expense.ExpenseDtos.ParticipantRequest;
import com.hugocorrales.apachas.group.GroupAccess;
import com.hugocorrales.apachas.group.Member;
import com.hugocorrales.apachas.group.MemberRepository;
import com.hugocorrales.apachas.user.CurrentUser;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ExpenseService {

    private static final int PAGE_SIZE = 25;

    private final ExpenseRepository expenses;
    private final MemberRepository members;
    private final GroupAccess access;
    private final ActivityService activity;

    public ExpenseService(ExpenseRepository expenses, MemberRepository members, GroupAccess access,
            ActivityService activity) {
        this.expenses = expenses;
        this.members = members;
        this.access = access;
        this.activity = activity;
    }

    @Transactional(readOnly = true)
    public ExpensePage search(Long groupId, String text, Category category, int page, CurrentUser user) {
        access.requireMember(groupId, user.id());
        Page<Expense> result = expenses.search(groupId, category, likePattern(text),
                PageRequest.of(Math.max(page, 0), PAGE_SIZE));
        return new ExpensePage(result.map(ExpenseResponse::from).getContent(), result.getNumber(),
                result.getTotalPages(), result.getTotalElements());
    }

    public ExpenseResponse create(Long groupId, ExpenseRequest request, CurrentUser user) {
        Member me = access.requireMember(groupId, user.id());
        Expense expense = new Expense(me.getGroup());
        apply(expense, request, groupId);
        expenses.saveAndFlush(expense);
        activity.record(me, "añadió «" + expense.getDescription() + "» (" + money(expense, me) + ")");
        return ExpenseResponse.from(expense);
    }

    public ExpenseResponse update(Long groupId, Long expenseId, ExpenseRequest request, CurrentUser user) {
        Member me = access.requireMember(groupId, user.id());
        Expense expense = find(groupId, expenseId);
        if (request.version() == null) {
            throw ApiException.badRequest("Falta la versión del gasto.");
        }
        if (request.version() != expense.getVersion()) {
            throw ApiException.conflict("Otra persona ha cambiado este gasto. Recarga para ver la última versión.");
        }
        apply(expense, request, groupId);
        expenses.saveAndFlush(expense);
        activity.record(me, "cambió «" + expense.getDescription() + "» (" + money(expense, me) + ")");
        return ExpenseResponse.from(expense);
    }

    public void delete(Long groupId, Long expenseId, CurrentUser user) {
        Member me = access.requireMember(groupId, user.id());
        Expense expense = find(groupId, expenseId);
        activity.record(me, "borró «" + expense.getDescription() + "» (" + money(expense, me) + ")");
        expenses.delete(expense);
    }

    private void apply(Expense expense, ExpenseRequest request, Long groupId) {
        Map<Long, Member> people = members.findByGroupIdOrderById(groupId).stream()
                .collect(Collectors.toMap(Member::getId, Function.identity()));
        Member payer = requireIn(people, request.payerId());

        List<ParticipantRequest> participants = request.participants();
        if (participants.stream().map(ParticipantRequest::memberId).distinct().count() != participants.size()) {
            throw ApiException.badRequest("Hay una persona repetida en el reparto.");
        }
        long[] weights = participants.stream()
                .mapToLong(p -> request.splitType() == SplitType.EQUAL ? 1 : p.weight())
                .toArray();
        long[] amounts = SplitCalculator.split(request.splitType(), request.amountCents(), weights);

        List<Portion> portions = new ArrayList<>();
        for (int i = 0; i < participants.size(); i++) {
            Member member = requireIn(people, participants.get(i).memberId());
            portions.add(new Portion(member, amounts[i], weights[i]));
        }
        expense.update(request.description().strip(), request.amountCents(), payer, request.spentOn(),
                request.category(), request.splitType(), portions);
    }

    private Expense find(Long groupId, Long expenseId) {
        return expenses.findByIdAndGroupId(expenseId, groupId)
                .orElseThrow(() -> ApiException.notFound("Ese gasto ya no existe."));
    }

    private static Member requireIn(Map<Long, Member> people, Long id) {
        Member member = people.get(id);
        if (member == null) {
            throw ApiException.badRequest("Una de las personas elegidas no está en el grupo.");
        }
        return member;
    }

    private static String money(Expense expense, Member me) {
        return Money.format(expense.getAmountCents()) + " " + me.getGroup().getCurrency();
    }

    /** Escapa los comodines de LIKE para que buscar "50%" encuentre literalmente "50%". */
    private static String likePattern(String text) {
        if (text == null || text.isBlank()) {
            return "%";
        }
        String escaped = text.strip().toLowerCase(Locale.ROOT)
                .replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return "%" + escaped + "%";
    }
}
