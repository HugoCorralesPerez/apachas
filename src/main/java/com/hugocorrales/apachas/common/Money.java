package com.hugocorrales.apachas.common;

import java.math.BigDecimal;

public final class Money {

    private Money() {
    }

    /** 123456 → "1234,56". */
    public static String format(long cents) {
        return BigDecimal.valueOf(cents, 2).toPlainString().replace('.', ',');
    }
}
