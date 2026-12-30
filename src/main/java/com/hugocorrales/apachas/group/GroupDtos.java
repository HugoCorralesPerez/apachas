package com.hugocorrales.apachas.group;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Datos que entran y salen de la API de grupos. */
public final class GroupDtos {

    private GroupDtos() {
    }

    public record CreateGroupRequest(
            @NotBlank(message = "Ponle un nombre al grupo.")
            @Size(max = 80, message = "El nombre admite 80 caracteres como máximo.") String name,
            @NotNull(message = "Elige una moneda.") Currency currency,
            @Size(max = 49, message = "Un grupo admite 50 personas como máximo.")
            List<@Valid @NotBlank(message = "Hay un nombre vacío.")
                @Size(max = 50, message = "Los nombres admiten 50 caracteres como máximo.") String> memberNames) {

        public CreateGroupRequest {
            memberNames = memberNames == null ? List.of() : memberNames;
        }
    }

    public record RenameGroupRequest(
            @NotBlank(message = "Ponle un nombre al grupo.")
            @Size(max = 80, message = "El nombre admite 80 caracteres como máximo.") String name) {
    }

    public record AddMemberRequest(
            @NotBlank(message = "Escribe un nombre.")
            @Size(max = 50, message = "El nombre admite 50 caracteres como máximo.") String name) {
    }

    /** {@code memberId} es opcional: sirve para reclamar un nombre que ya estaba en el grupo. */
    public record JoinRequest(Long memberId) {
    }

    public record GroupListItem(Long id, String name, Currency currency, long myBalanceCents) {
    }

    public record MemberResponse(Long id, String name, boolean hasAccount, boolean me) {
    }

    public record GroupResponse(Long id, String name, Currency currency, String inviteCode, boolean owner,
            List<MemberResponse> members) {
    }

    public record InvitePreview(Long groupId, String groupName, boolean alreadyMember,
            List<MemberResponse> unclaimed) {
    }
}
