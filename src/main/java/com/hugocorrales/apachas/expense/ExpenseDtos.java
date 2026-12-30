package com.hugocorrales.apachas.expense;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Datos que entran y salen de la API de gastos. Los importes van siempre en céntimos. */
public final class ExpenseDtos {

    private ExpenseDtos() {
    }

    /** El significado de {@code weight} depende del tipo de reparto (ver {@link SplitType}). */
    public record ParticipantRequest(@NotNull(message = "Falta un participante.") Long memberId, long weight) {
    }

    /** {@code version} solo se usa al editar: es la que devolvió la API al leer el gasto. */
    public record ExpenseRequest(
            @NotBlank(message = "Escribe en qué se ha gastado.")
            @Size(max = 120, message = "La descripción admite 120 caracteres como máximo.") String description,
            long amountCents,
            @NotNull(message = "Elige quién ha pagado.") Long payerId,
            @NotNull(message = "Elige una fecha.") LocalDate spentOn,
            @NotNull(message = "Elige una categoría.") Category category,
            @NotNull(message = "Elige cómo se reparte.") SplitType splitType,
            @NotEmpty(message = "Elige al menos a una persona para repartir el gasto.")
            @Size(max = 50, message = "Hay demasiados participantes.")
            List<@Valid @NotNull ParticipantRequest> participants,
            Long version) {
    }

    public record ShareResponse(Long memberId, long amountCents, long weight) {
    }

    public record ExpenseResponse(Long id, String description, long amountCents, Long payerId, LocalDate spentOn,
            Category category, SplitType splitType, List<ShareResponse> shares, long version) {

        static ExpenseResponse from(Expense e) {
            return new ExpenseResponse(e.getId(), e.getDescription(), e.getAmountCents(), e.getPayer().getId(),
                    e.getSpentOn(), e.getCategory(), e.getSplitType(),
                    e.getShares().stream()
                            .map(s -> new ShareResponse(s.getMember().getId(), s.getAmountCents(), s.getWeight()))
                            .toList(),
                    e.getVersion());
        }
    }

    public record ExpensePage(List<ExpenseResponse> items, int page, int totalPages, long totalItems) {
    }
}
