package com.hugocorrales.apachas.expense;

/** Cómo se reparte un gasto y, por tanto, qué significa el peso de cada participante. */
public enum SplitType {
    /** A partes iguales; el peso se ignora. */
    EQUAL,
    /** Por partes (una pareja cuenta por 2); el peso es el número de partes. */
    SHARES,
    /** Por porcentaje; el peso va en centésimas de punto: 33,33 % = 3333. */
    PERCENTAGE,
    /** Cantidades exactas; el peso son céntimos. */
    EXACT
}
