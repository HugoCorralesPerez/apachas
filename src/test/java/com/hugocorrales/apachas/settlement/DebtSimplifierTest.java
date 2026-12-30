package com.hugocorrales.apachas.settlement;

import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

import com.hugocorrales.apachas.settlement.DebtSimplifier.Plan;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeout;

class DebtSimplifierTest {

    @Test
    void sinDeudasNoHayPagos() {
        assertThat(DebtSimplifier.simplify(balances(0, 0, 0)).transfers()).isEmpty();
    }

    @Test
    void unaCadenaDeDeudasSeQuedaEnUnPago() {
        // A debe 10 a B y B debe 10 a C: B queda a cero y A paga directamente a C.
        Plan plan = DebtSimplifier.simplify(balances(-10, 0, 10));

        assertThat(plan.transfers()).containsExactly(new DebtSimplifier.Transfer(0L, 2L, 10));
    }

    /** El caso que justifica el algoritmo: el voraz empieza por 6 → 5 y necesita 4 pagos. */
    @Test
    void encuentraSubgruposQueElAlgoritmoVorazNoVe() {
        // {-6, 3, 3} y {-5, 5} suman cero por separado.
        Plan plan = DebtSimplifier.simplify(balances(-6, -5, 5, 3, 3));

        assertThat(plan.optimal()).isTrue();
        assertThat(plan.transfers()).hasSize(3);
        assertSettles(balances(-6, -5, 5, 3, 3), plan);
    }

    @Test
    void rechazaSaldosQueNoSumanCero() {
        assertThatThrownBy(() -> DebtSimplifier.simplify(balances(5, -4)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /** Compara con una búsqueda exhaustiva independiente en cientos de grupos aleatorios. */
    @Test
    void coincideConLaBusquedaExhaustiva() {
        Random random = new Random(7);
        for (int run = 0; run < 400; run++) {
            long[] cents = randomBalances(random, 2 + random.nextInt(6), 6);
            Plan plan = DebtSimplifier.simplify(balances(cents));

            assertSettles(balances(cents), plan);
            assertThat(plan.transfers()).hasSize(bruteForce(cents, 0));
        }
    }

    @Test
    void elPeorCasoExactoEsRapido() {
        long[] cents = new long[DebtSimplifier.MAX_EXACT];
        for (int i = 0; i < cents.length - 1; i++) {
            cents[i] = (i % 2 == 0 ? 1 : -1) * (1000L + 37L * i);
            cents[cents.length - 1] -= cents[i];
        }
        Plan plan = assertTimeout(Duration.ofSeconds(2), () -> DebtSimplifier.simplify(balances(cents)));

        assertThat(plan.optimal()).isTrue();
        assertSettles(balances(cents), plan);
    }

    @Test
    void losGruposGrandesUsanElVorazYTambienQuedanSaldados() {
        long[] cents = randomBalances(new Random(3), 50, 100_000);
        Plan plan = DebtSimplifier.simplify(balances(cents));

        assertThat(plan.optimal()).isFalse();
        assertThat(plan.transfers()).hasSizeLessThanOrEqualTo(49);
        assertSettles(balances(cents), plan);
    }

    private static Map<Long, Long> balances(long... cents) {
        Map<Long, Long> result = new LinkedHashMap<>();
        for (int i = 0; i < cents.length; i++) {
            result.put((long) i, cents[i]);
        }
        return result;
    }

    private static long[] randomBalances(Random random, int size, int range) {
        long[] cents = new long[size];
        for (int i = 0; i < size - 1; i++) {
            cents[i] = random.nextInt(2 * range + 1) - range;
            cents[size - 1] -= cents[i];
        }
        return cents;
    }

    private static void assertSettles(Map<Long, Long> net, Plan plan) {
        Map<Long, Long> after = new HashMap<>(net);
        plan.transfers().forEach(t -> {
            assertThat(t.amountCents()).isPositive();
            after.merge(t.fromId(), t.amountCents(), Long::sum);
            after.merge(t.toId(), -t.amountCents(), Long::sum);
        });
        assertThat(after.values()).allMatch(cents -> cents == 0);
    }

    /** Vuelta atrás clásica: salda a la primera persona con cada una de signo contrario. */
    private static int bruteForce(long[] cents, int start) {
        while (start < cents.length && cents[start] == 0) {
            start++;
        }
        if (start == cents.length) {
            return 0;
        }
        int best = Integer.MAX_VALUE;
        for (int i = start + 1; i < cents.length; i++) {
            if (cents[i] * cents[start] < 0) {
                cents[i] += cents[start];
                best = Math.min(best, 1 + bruteForce(cents, start + 1));
                cents[i] -= cents[start];
            }
        }
        return best;
    }
}
