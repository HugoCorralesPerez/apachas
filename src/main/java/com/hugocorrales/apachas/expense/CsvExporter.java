package com.hugocorrales.apachas.expense;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.hugocorrales.apachas.common.Money;
import com.hugocorrales.apachas.group.GroupAccess;
import com.hugocorrales.apachas.group.Member;
import com.hugocorrales.apachas.group.MemberRepository;
import com.hugocorrales.apachas.user.CurrentUser;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Una fila por gasto y una columna por persona, listo para abrir con Excel en español. */
@Component
public class CsvExporter {

    private static final String BYTE_ORDER_MARK = "\uFEFF"; // sin él, Excel estropea las tildes
    private static final String SEPARATOR = ";";
    private static final Map<Category, String> CATEGORY_NAMES = Map.of(
            Category.FOOD, "Comida", Category.TRANSPORT, "Transporte", Category.LODGING, "Alojamiento",
            Category.LEISURE, "Ocio", Category.HOME, "Casa", Category.SHOPPING, "Compras",
            Category.OTHER, "Otros");

    private final ExpenseRepository expenses;
    private final MemberRepository members;
    private final GroupAccess access;

    public CsvExporter(ExpenseRepository expenses, MemberRepository members, GroupAccess access) {
        this.expenses = expenses;
        this.members = members;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public String export(Long groupId, CurrentUser user) {
        access.requireMember(groupId, user.id());
        List<Member> people = members.findByGroupIdOrderById(groupId);

        StringBuilder csv = new StringBuilder(BYTE_ORDER_MARK);
        csv.append(String.join(SEPARATOR, "Fecha", "Descripción", "Categoría", "Pagado por", "Importe"));
        people.forEach(p -> csv.append(SEPARATOR).append(cell(p.getDisplayName())));
        csv.append("\r\n");

        for (Expense expense : expenses.findForExport(groupId)) {
            Map<Long, Long> shares = new HashMap<>();
            expense.getShares().forEach(s -> shares.put(s.getMember().getId(), s.getAmountCents()));
            csv.append(String.join(SEPARATOR, expense.getSpentOn().toString(), cell(expense.getDescription()),
                    CATEGORY_NAMES.get(expense.getCategory()), cell(expense.getPayer().getDisplayName()),
                    Money.format(expense.getAmountCents())));
            people.forEach(p -> csv.append(SEPARATOR).append(Money.format(shares.getOrDefault(p.getId(), 0L))));
            csv.append("\r\n");
        }
        return csv.toString();
    }

    /** Entrecomilla el texto y evita que Excel ejecute como fórmula algo como "=1+1". */
    static String cell(String text) {
        String safe = !text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0 ? "'" + text : text;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }
}
