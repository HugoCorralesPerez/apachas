package com.hugocorrales.apachas.expense;

import java.util.Arrays;
import java.util.Random;

import com.hugocorrales.apachas.common.ApiException;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SplitCalculatorTest {

    @Test
    void diezEurosEntreTresNoPierdenUnCentimo() {
        long[] result = SplitCalculator.split(SplitType.EQUAL, 1000, new long[3]);

        assertThat(result).containsExactlyInAnyOrder(334, 333, 333);
    }

    @Test
    void elCentimoDeMasNoLoPagaSiempreLaMismaPersona() {
        long[] first = SplitCalculator.split(SplitType.EQUAL, 1000, new long[3]);
        long[] second = SplitCalculator.split(SplitType.EQUAL, 100, new long[3]);
        long[] third = SplitCalculator.split(SplitType.EQUAL, 400, new long[3]);
        long[] twoLeft = SplitCalculator.split(SplitType.EQUAL, 200, new long[3]);

        assertThat(first).isEqualTo(SplitCalculator.split(SplitType.EQUAL, 1000, new long[3]));
        assertThat(second[1]).isEqualTo(34);
        assertThat(third[1]).isEqualTo(134);
        assertThat(twoLeft).containsExactly(67, 66, 67);
    }

    @Test
    void repartePorPartes() {
        assertThat(SplitCalculator.split(SplitType.SHARES, 9000, new long[] {2, 1})).containsExactly(6000, 3000);
    }

    @Test
    void repartePorPorcentaje() {
        assertThat(SplitCalculator.split(SplitType.PERCENTAGE, 5000, new long[] {2550, 7450}))
                .containsExactly(1275, 3725);
    }

    @Test
    void rechazaPorcentajesQueNoSumanCien() {
        assertThatThrownBy(() -> SplitCalculator.split(SplitType.PERCENTAGE, 5000, new long[] {5000, 4999}))
                .isInstanceOf(ApiException.class).hasMessageContaining("sumar 100");
    }

    @Test
    void rechazaCantidadesExactasQueNoCuadran() {
        assertThatThrownBy(() -> SplitCalculator.split(SplitType.EXACT, 5000, new long[] {2500, 2499}))
                .isInstanceOf(ApiException.class).hasMessageContaining("sumar el total");
    }

    @Test
    void rechazaPesosNegativosAunqueLaSumaCuadre() {
        assertThatThrownBy(() -> SplitCalculator.split(SplitType.EXACT, 1000, new long[] {2000, -1000}))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void rechazaImportesFueraDeRango() {
        assertThatThrownBy(() -> SplitCalculator.split(SplitType.EQUAL, 0, new long[1]))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> SplitCalculator.split(SplitType.EQUAL, Long.MAX_VALUE, new long[1]))
                .isInstanceOf(ApiException.class);
    }

    /** Propiedad: con cualquier reparto, la suma es exacta y nadie se desvía más de un céntimo. */
    @Test
    void laSumaSiempreEsExacta() {
        Random random = new Random(42);
        for (int run = 0; run < 5_000; run++) {
            long amount = 1 + random.nextLong(SplitCalculator.MAX_AMOUNT_CENTS);
            long[] weights = random.longs(1 + random.nextInt(50), 1, 1001).toArray();
            long total = Arrays.stream(weights).sum();

            long[] result = SplitCalculator.split(SplitType.SHARES, amount, weights);

            assertThat(Arrays.stream(result).sum()).isEqualTo(amount);
            for (int i = 0; i < weights.length; i++) {
                assertThat(Math.abs((double) amount * weights[i] / total - result[i])).isLessThan(1.0);
            }
        }
    }
}
