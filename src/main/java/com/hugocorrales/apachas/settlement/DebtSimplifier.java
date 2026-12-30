package com.hugocorrales.apachas.settlement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Convierte los saldos de un grupo en la lista más corta posible de pagos.
 *
 * <p><b>La idea.</b> Un conjunto de k personas cuyos saldos suman cero se salda con k-1 pagos.
 * Si se puede partir en grupitos que ya suman cero por separado, cada grupito ahorra un pago más.
 * Por tanto, minimizar pagos equivale a partir a la gente en el <i>máximo</i> número de
 * subconjuntos de suma cero: pagos = personas - subconjuntos.
 *
 * <p><b>El problema.</b> Encontrar esa partición es NP-difícil. Se resuelve con programación
 * dinámica sobre máscaras de bits, en O(n·2ⁿ) tiempo y O(2ⁿ) memoria. Con más de
 * {@value #MAX_EXACT} saldos pendientes se usa un algoritmo voraz, que garantiza n-1 pagos o
 * menos, aunque no siempre el mínimo.
 */
public final class DebtSimplifier {

    static final int MAX_EXACT = 18;

    private DebtSimplifier() {
    }

    public record Transfer(Long fromId, Long toId, long amountCents) {
    }

    /** {@code optimal} indica si está demostrado que no existe una solución con menos pagos. */
    public record Plan(List<Transfer> transfers, boolean optimal) {
    }

    private record Balance(Long memberId, long cents) {
    }

    public static Plan simplify(Map<Long, Long> netByMember) {
        List<Balance> pending = netByMember.entrySet().stream()
                .filter(e -> e.getValue() != 0)
                .map(e -> new Balance(e.getKey(), e.getValue()))
                .toList();
        if (pending.stream().mapToLong(Balance::cents).sum() != 0) {
            throw new IllegalArgumentException("Los saldos de un grupo tienen que sumar cero");
        }
        if (pending.size() > MAX_EXACT) {
            return new Plan(settleGreedily(pending), false);
        }
        List<Transfer> transfers = new ArrayList<>();
        zeroSumSubsets(pending).forEach(subset -> transfers.addAll(settleGreedily(subset)));
        return new Plan(transfers, true);
    }

    /**
     * Parte los saldos en el máximo número de subconjuntos que suman cero.
     *
     * <p>Se imagina que las personas se van colocando en fila. {@code best[mask]} es el máximo número
     * de veces que la suma acumulada puede pasar por cero al colocar a las personas de {@code mask}.
     * Cada paso por cero cierra un subconjunto.
     */
    private static List<List<Balance>> zeroSumSubsets(List<Balance> people) {
        int n = people.size();
        int full = (1 << n) - 1;
        long[] sum = new long[1 << n];
        byte[] best = new byte[1 << n];
        byte[] last = new byte[1 << n]; // última persona colocada en la mejor fila para esa máscara

        for (int mask = 1; mask <= full; mask++) {
            int lowest = Integer.numberOfTrailingZeros(mask);
            sum[mask] = sum[mask & (mask - 1)] + people.get(lowest).cents();
            int bestCount = -1;
            for (int rest = mask; rest != 0; rest &= rest - 1) {
                int person = Integer.numberOfTrailingZeros(rest);
                int count = best[mask ^ (1 << person)];
                if (count > bestCount) {
                    bestCount = count;
                    last[mask] = (byte) person;
                }
            }
            best[mask] = (byte) (bestCount + (sum[mask] == 0 ? 1 : 0));
        }

        // Se deshace la fila desde el final, cortando cada vez que la suma vuelve a ser cero.
        List<List<Balance>> subsets = new ArrayList<>();
        List<Balance> current = new ArrayList<>();
        for (int mask = full; mask != 0; ) {
            int person = last[mask];
            current.add(people.get(person));
            mask ^= 1 << person;
            if (sum[mask] == 0) {
                subsets.add(current);
                current = new ArrayList<>();
            }
        }
        return subsets;
    }

    /** Quien más debe paga a quien más ha puesto. Cada pago deja a cero al menos a una persona. */
    private static List<Transfer> settleGreedily(List<Balance> balances) {
        Comparator<Balance> largestFirst = Comparator
                .comparingLong((Balance b) -> -Math.abs(b.cents()))
                .thenComparing(Balance::memberId);
        PriorityQueue<Balance> debtors = new PriorityQueue<>(largestFirst);
        PriorityQueue<Balance> creditors = new PriorityQueue<>(largestFirst);
        balances.forEach(b -> (b.cents() < 0 ? debtors : creditors).add(b));

        List<Transfer> transfers = new ArrayList<>();
        while (!debtors.isEmpty()) {
            Balance debtor = debtors.poll();
            Balance creditor = creditors.poll();
            long amount = Math.min(-debtor.cents(), creditor.cents());
            transfers.add(new Transfer(debtor.memberId(), creditor.memberId(), amount));
            if (debtor.cents() + amount != 0) {
                debtors.add(new Balance(debtor.memberId(), debtor.cents() + amount));
            }
            if (creditor.cents() - amount != 0) {
                creditors.add(new Balance(creditor.memberId(), creditor.cents() - amount));
            }
        }
        return transfers;
    }
}
