package com.hugocorrales.apachas.group;

import java.security.SecureRandom;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.hugocorrales.apachas.activity.ActivityRepository;
import com.hugocorrales.apachas.activity.ActivityService;
import com.hugocorrales.apachas.common.ApiException;
import com.hugocorrales.apachas.expense.ExpenseRepository;
import com.hugocorrales.apachas.group.GroupDtos.CreateGroupRequest;
import com.hugocorrales.apachas.group.GroupDtos.GroupListItem;
import com.hugocorrales.apachas.group.GroupDtos.GroupResponse;
import com.hugocorrales.apachas.group.GroupDtos.InvitePreview;
import com.hugocorrales.apachas.group.GroupDtos.MemberResponse;
import com.hugocorrales.apachas.settlement.BalanceService;
import com.hugocorrales.apachas.settlement.PaymentRepository;
import com.hugocorrales.apachas.user.CurrentUser;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class GroupService {

    private static final int MAX_MEMBERS = 50;
    private static final int CODE_LENGTH = 10;
    /** Sin 0/O ni 1/I/L, que se confunden al dictarlos. */
    private static final String CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ExpenseGroupRepository groups;
    private final MemberRepository members;
    private final ExpenseRepository expenses;
    private final PaymentRepository payments;
    private final ActivityRepository activities;
    private final ActivityService activity;
    private final BalanceService balances;
    private final GroupAccess access;

    public GroupService(ExpenseGroupRepository groups, MemberRepository members, ExpenseRepository expenses,
            PaymentRepository payments, ActivityRepository activities, ActivityService activity,
            BalanceService balances, GroupAccess access) {
        this.groups = groups;
        this.members = members;
        this.expenses = expenses;
        this.payments = payments;
        this.activities = activities;
        this.activity = activity;
        this.balances = balances;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public List<GroupListItem> list(CurrentUser user) {
        List<Member> mine = members.findByUser(user.id());
        Map<Long, Long> net = balances.netByMember(mine.stream().map(Member::getId).toList());
        return mine.stream()
                .map(m -> new GroupListItem(m.getGroup().getId(), m.getGroup().getName(),
                        m.getGroup().getCurrency(), net.get(m.getId())))
                .toList();
    }

    public GroupResponse create(CreateGroupRequest request, CurrentUser user) {
        Set<String> used = new HashSet<>();
        used.add(key(user.displayName()));
        for (String name : request.memberNames()) {
            if (!used.add(key(name))) {
                throw ApiException.badRequest("El nombre «" + name.strip() + "» está repetido.");
            }
        }
        ExpenseGroup group = groups.save(
                new ExpenseGroup(request.name().strip(), request.currency(), newCode(), user.id()));
        Member owner = members.save(new Member(group, user.id(), user.displayName()));
        request.memberNames().forEach(name -> members.save(new Member(group, null, name.strip())));
        activity.record(owner, "creó el grupo");
        return toResponse(owner);
    }

    @Transactional(readOnly = true)
    public GroupResponse get(Long groupId, CurrentUser user) {
        return toResponse(access.requireMember(groupId, user.id()));
    }

    public GroupResponse rename(Long groupId, String name, CurrentUser user) {
        Member owner = access.requireOwner(groupId, user.id());
        owner.getGroup().setName(name.strip());
        activity.record(owner, "cambió el nombre del grupo a «" + name.strip() + "»");
        return toResponse(owner);
    }

    public void delete(Long groupId, CurrentUser user) {
        access.requireOwner(groupId, user.id());
        activities.deleteByGroup(groupId);
        payments.deleteByGroup(groupId);
        expenses.deleteByGroup(groupId);
        members.deleteByGroup(groupId);
        groups.deleteById(groupId);
    }

    /** Cambia el código, con lo que las invitaciones ya enviadas dejan de funcionar. */
    public GroupResponse rotateInvite(Long groupId, CurrentUser user) {
        Member owner = access.requireOwner(groupId, user.id());
        owner.getGroup().setInviteCode(newCode());
        activity.record(owner, "renovó el enlace de invitación");
        return toResponse(owner);
    }

    public GroupResponse addMember(Long groupId, String name, CurrentUser user) {
        Member me = access.requireMember(groupId, user.id());
        checkRoom(groupId);
        if (members.existsByGroupIdAndDisplayNameIgnoreCase(groupId, name.strip())) {
            throw ApiException.conflict("Ya hay alguien con ese nombre en el grupo.");
        }
        members.save(new Member(me.getGroup(), null, name.strip()));
        activity.record(me, "añadió a " + name.strip());
        return toResponse(me);
    }

    public void removeMember(Long groupId, Long memberId, CurrentUser user) {
        Member me = access.requireMember(groupId, user.id());
        Member target = access.memberOf(groupId, memberId);
        Long ownerId = me.getGroup().getOwnerId();
        if (ownerId.equals(target.getUserId())) {
            throw ApiException.conflict("Quien creó el grupo no puede salir. Puede borrar el grupo entero.");
        }
        boolean allowed = ownerId.equals(user.id()) || target.getUserId() == null || me == target;
        if (!allowed) {
            throw ApiException.forbidden("Solo quien creó el grupo puede quitar a alguien con cuenta.");
        }
        if (members.hasMovements(memberId)) {
            throw ApiException.conflict(target.getDisplayName()
                    + " aparece en gastos o pagos del grupo, así que no se puede quitar.");
        }
        activity.record(me, me == target ? "salió del grupo" : "quitó a " + target.getDisplayName());
        members.delete(target);
    }

    @Transactional(readOnly = true)
    public InvitePreview previewInvite(String code, CurrentUser user) {
        ExpenseGroup group = byCode(code);
        boolean already = members.findInGroup(group.getId(), user.id()).isPresent();
        List<MemberResponse> unclaimed = members.findByGroupIdOrderById(group.getId()).stream()
                .filter(m -> m.getUserId() == null)
                .map(m -> new MemberResponse(m.getId(), m.getDisplayName(), false, false))
                .toList();
        return new InvitePreview(group.getId(), group.getName(), already, unclaimed);
    }

    /** Entra con un nombre nuevo o reclamando el de alguien que ya estaba apuntado sin cuenta. */
    public GroupResponse join(String code, Long memberId, CurrentUser user) {
        ExpenseGroup group = byCode(code);
        Long groupId = group.getId();
        if (members.findInGroup(groupId, user.id()).isPresent()) {
            return get(groupId, user);
        }
        Member me;
        if (memberId != null) {
            if (members.claim(memberId, groupId, user.id()) == 0) {
                throw ApiException.conflict("Ese nombre ya lo ha elegido otra persona.");
            }
            me = access.requireMember(groupId, user.id());
        } else {
            checkRoom(groupId);
            me = members.save(new Member(group, user.id(), freeName(groupId, user.displayName())));
        }
        activity.record(me, "se unió al grupo");
        return toResponse(me);
    }

    private ExpenseGroup byCode(String code) {
        return groups.findByInviteCode(code.strip().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> ApiException.notFound("Esta invitación no existe o ya no es válida."));
    }

    private void checkRoom(Long groupId) {
        if (members.countByGroupId(groupId) >= MAX_MEMBERS) {
            throw ApiException.conflict("El grupo ya tiene " + MAX_MEMBERS + " personas, que es el máximo.");
        }
    }

    /** "Ana", y si ya existe "Ana 2", "Ana 3"... */
    private String freeName(Long groupId, String base) {
        String name = base;
        for (int i = 2; members.existsByGroupIdAndDisplayNameIgnoreCase(groupId, name); i++) {
            String suffix = " " + i;
            name = base.substring(0, Math.min(base.length(), 50 - suffix.length())) + suffix;
        }
        return name;
    }

    private GroupResponse toResponse(Member me) {
        ExpenseGroup group = me.getGroup();
        List<MemberResponse> people = members.findByGroupIdOrderById(group.getId()).stream()
                .map(m -> new MemberResponse(m.getId(), m.getDisplayName(), m.getUserId() != null,
                        m.getId().equals(me.getId())))
                .toList();
        return new GroupResponse(group.getId(), group.getName(), group.getCurrency(), group.getInviteCode(),
                group.getOwnerId().equals(me.getUserId()), people);
    }

    private static String key(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }

    private static String newCode() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
        }
        return code.toString();
    }
}
