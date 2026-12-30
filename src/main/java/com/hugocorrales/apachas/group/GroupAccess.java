package com.hugocorrales.apachas.group;

import com.hugocorrales.apachas.common.ApiException;

import org.springframework.stereotype.Component;

/** Punto único de autorización: toda operación sobre un grupo pasa antes por aquí. */
@Component
public class GroupAccess {

    private final MemberRepository members;

    public GroupAccess(MemberRepository members) {
        this.members = members;
    }

    /** Responde 404 (y no 403) a los de fuera, para no revelar qué grupos existen. */
    public Member requireMember(Long groupId, Long userId) {
        return members.findInGroup(groupId, userId)
                .orElseThrow(() -> ApiException.notFound("Ese grupo no existe o no formas parte de él."));
    }

    public Member requireOwner(Long groupId, Long userId) {
        Member member = requireMember(groupId, userId);
        if (!member.getGroup().getOwnerId().equals(userId)) {
            throw ApiException.forbidden("Solo quien creó el grupo puede hacer esto.");
        }
        return member;
    }

    /** Busca a otra persona del mismo grupo. */
    public Member memberOf(Long groupId, Long memberId) {
        return members.findByIdAndGroupId(memberId, groupId)
                .orElseThrow(() -> ApiException.badRequest("Esa persona no está en el grupo."));
    }
}
