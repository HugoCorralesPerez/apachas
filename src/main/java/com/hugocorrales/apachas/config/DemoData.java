package com.hugocorrales.apachas.config;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.hugocorrales.apachas.expense.Category;
import com.hugocorrales.apachas.expense.ExpenseDtos.ExpenseRequest;
import com.hugocorrales.apachas.expense.ExpenseDtos.ParticipantRequest;
import com.hugocorrales.apachas.expense.ExpenseService;
import com.hugocorrales.apachas.expense.SplitType;
import com.hugocorrales.apachas.group.Currency;
import com.hugocorrales.apachas.group.GroupDtos.CreateGroupRequest;
import com.hugocorrales.apachas.group.GroupDtos.GroupResponse;
import com.hugocorrales.apachas.group.GroupDtos.MemberResponse;
import com.hugocorrales.apachas.group.GroupService;
import com.hugocorrales.apachas.user.AppUserRepository;
import com.hugocorrales.apachas.user.CurrentUser;
import com.hugocorrales.apachas.user.UserService;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Crea una cuenta y un grupo de ejemplo. Solo se activa con {@code apachas.demo-data=true}. */
@Component
@ConditionalOnProperty("apachas.demo-data")
public class DemoData implements ApplicationRunner {

    private static final String EMAIL = "demo@apachas.test";
    private static final String PASSWORD = "demo1234";

    private final AppUserRepository users;
    private final UserService userService;
    private final GroupService groups;
    private final ExpenseService expenses;

    public DemoData(AppUserRepository users, UserService userService, GroupService groups, ExpenseService expenses) {
        this.users = users;
        this.userService = userService;
        this.groups = groups;
        this.expenses = expenses;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.existsByEmail(EMAIL)) {
            return;
        }
        userService.register(EMAIL, PASSWORD, "Lucía");
        CurrentUser lucia = (CurrentUser) userService.loadUserByUsername(EMAIL);

        GroupResponse trip = groups.create(new CreateGroupRequest("Fin de semana en Asturias", Currency.EUR,
                List.of("Marcos", "Inés", "Dani", "Carla")), lucia);
        List<Long> ids = trip.members().stream().map(MemberResponse::id).toList();
        Long luciaId = ids.get(0);
        Long marcos = ids.get(1);
        Long ines = ids.get(2);
        Long dani = ids.get(3);
        Long carla = ids.get(4);
        LocalDate friday = LocalDate.now().minusDays(9);

        add(trip, lucia, "Casa rural, dos noches", 32000, luciaId, friday, Category.LODGING, SplitType.EQUAL,
                Map.of(luciaId, 1L, marcos, 1L, ines, 1L, dani, 1L, carla, 1L));
        add(trip, lucia, "Gasolina y peajes", 7450, marcos, friday, Category.TRANSPORT, SplitType.EQUAL,
                Map.of(luciaId, 1L, marcos, 1L, ines, 1L, dani, 1L));
        add(trip, lucia, "Compra del supermercado", 8635, ines, friday.plusDays(1), Category.FOOD, SplitType.EQUAL,
                Map.of(luciaId, 1L, marcos, 1L, ines, 1L, dani, 1L, carla, 1L));
        add(trip, lucia, "Descenso del Sella", 10500, carla, friday.plusDays(1), Category.LEISURE, SplitType.EQUAL,
                Map.of(luciaId, 1L, dani, 1L, carla, 1L));
        add(trip, lucia, "Cena en la sidrería", 13280, carla, friday.plusDays(1), Category.FOOD, SplitType.SHARES,
                Map.of(luciaId, 2L, marcos, 2L, ines, 2L, dani, 3L, carla, 1L));

        GroupResponse flat = groups.create(new CreateGroupRequest("Piso", Currency.EUR, List.of("Sara", "Iván")),
                lucia);
        List<Long> flatIds = flat.members().stream().map(MemberResponse::id).toList();
        add(flat, lucia, "Internet", 3995, flatIds.get(1), friday, Category.HOME, SplitType.EQUAL,
                Map.of(flatIds.get(0), 1L, flatIds.get(1), 1L, flatIds.get(2), 1L));
    }

    private void add(GroupResponse group, CurrentUser user, String description, long cents, Long payer,
            LocalDate date, Category category, SplitType type, Map<Long, Long> weights) {
        List<ParticipantRequest> participants = weights.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(e -> new ParticipantRequest(e.getKey(), e.getValue()))
                .toList();
        expenses.create(group.id(), new ExpenseRequest(description, cents, payer, date, category, type,
                participants, null), user);
    }
}
