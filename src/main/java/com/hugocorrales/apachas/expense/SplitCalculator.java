package com.hugocorrales.apachas.expense;

import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.IntStream;

import com.hugocorrales.apachas.common.ApiException;

/**
 * Reparte un importe entre varias personas sin perder ni inventar céntimos.
 *
 * <p>Usa el método de los restos mayores: cada uno recibe la parte entera de lo que le toca
 * y los céntimos sobrantes van a quienes tenían el resto más grande. Así la suma de las partes
 * es siempre igual al total (10,00 € entre 3 = 3,34 + 3,33 + 3,33).
 */
public final class SplitCalculator {

    public static final long MAX_AMOUNT_CENTS = 100_000_000L; // 1.000.000,00
    private static final long FULL_PERCENTAGE = 10_000L;
    private static final long MAX_SHARES = 1_000L;

    private SplitCalculator() {
    }

    /** Devuelve los céntimos de cada participante, en el mismo orden que {@code weights}. */
    public static long[] split(SplitType type, long amountCents, long[] weights) {
        if (amountCents <= 0 || amountCents > MAX_AMOUNT_CENTS) {
            throw ApiException.badRequest("El importe debe estar entre 0,01 y 1.000.000,00.");
        }
        if (weights.length == 0) {
            throw ApiException.badRequest("Elige al menos a una persona para repartir el gasto.");
        }
        return switch (type) {
            case EQUAL -> {
                long[] ones = new long[weights.length];
                Arrays.fill(ones, 1);
                yield allocate(amountCents, ones);
            }
            case SHARES -> {
                requireRange(weights, 1, MAX_SHARES, "Las partes deben ser números enteros entre 1 y 1000.");
                yield allocate(amountCents, weights);
            }
            case PERCENTAGE -> {
                requireRange(weights, 0, FULL_PERCENTAGE, "Los porcentajes deben estar entre 0 y 100.");
                if (Arrays.stream(weights).sum() != FULL_PERCENTAGE) {
                    throw ApiException.badRequest("Los porcentajes deben sumar 100.");
                }
                yield allocate(amountCents, weights);
            }
            case EXACT -> {
                requireRange(weights, 0, MAX_AMOUNT_CENTS, "Las cantidades no pueden ser negativas.");
                if (Arrays.stream(weights).sum() != amountCents) {
                    throw ApiException.badRequest("Las cantidades deben sumar el total del gasto.");
                }
                yield weights.clone();
            }
        };
    }

    private static long[] allocate(long amount, long[] weights) {
        int n = weights.length;
        long total = Arrays.stream(weights).sum();
        long[] result = new long[n];
        long[] remainder = new long[n];
        long left = amount;
        for (int i = 0; i < n; i++) {
            long exact = amount * weights[i]; // cabe de sobra: 1e8 céntimos * 1e4 de peso
            result[i] = exact / total;
            remainder[i] = exact % total;
            left -= result[i];
        }
        // En caso de empate se empieza por una posición que depende del importe: el resultado es
        // repetible, pero no paga el céntimo de más siempre la primera persona de la lista.
        int start = (int) (amount % n);
        int[] order = IntStream.range(0, n).boxed()
                .sorted(Comparator.<Integer>comparingLong(i -> remainder[i]).reversed()
                        .thenComparingInt(i -> Math.floorMod(i - start, n)))
                .mapToInt(Integer::intValue)
                .toArray();
        for (int k = 0; k < left; k++) {
            result[order[k]]++;
        }
        return result;
    }

    private static void requireRange(long[] weights, long min, long max, String message) {
        for (long weight : weights) {
            if (weight < min || weight > max) {
                throw ApiException.badRequest(message);
            }
        }
    }
}
