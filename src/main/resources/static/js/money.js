/** El dinero se maneja siempre en céntimos enteros; solo se convierte al mostrarlo o al leerlo. */

const formatters = new Map();

export function formatMoney(cents, currency) {
    if (!formatters.has(currency)) {
        formatters.set(currency, new Intl.NumberFormat('es-ES', { style: 'currency', currency, useGrouping: 'always' }));
    }
    return formatters.get(currency).format(cents / 100);
}

/** 1250 → "12,50", para rellenar los campos al editar. */
export function toInput(hundredths) {
    return `${Math.trunc(hundredths / 100)},${String(hundredths % 100).padStart(2, '0')}`;
}

/** Entiende "12", "12,5", "12.50", "1.234" y "1.234,56". Devuelve null si no es una cantidad. */
export function parseInput(text) {
    let clean = text.replace(/[\s€$£%]/g, '');
    if (clean.includes(',')) {
        if (!/^(\d+|\d{1,3}(\.\d{3})+),\d{0,2}$/.test(clean)) return null;
        clean = clean.replaceAll('.', '').replace(',', '.');
    } else if (/^\d{1,3}(\.\d{3})+$/.test(clean)) {
        clean = clean.replaceAll('.', '');
    } else if (!/^\d+(\.\d{1,2})?$/.test(clean)) {
        return null;
    }
    const [whole, decimals = ''] = clean.split('.');
    return Number(whole) * 100 + Number(decimals.padEnd(2, '0'));
}

/** Mismo reparto que SplitCalculator.java, para enseñar el resultado mientras se escribe. */
export function allocate(amount, weights) {
    const n = weights.length;
    const total = weights.reduce((a, b) => a + b, 0);
    if (!n || !total) return weights.map(() => 0);
    const result = weights.map((w) => Math.floor((amount * w) / total));
    const remainder = weights.map((w) => (amount * w) % total);
    const left = amount - result.reduce((a, b) => a + b, 0);
    const start = amount % n;
    weights.map((_, i) => i)
        .sort((a, b) => remainder[b] - remainder[a] || ((a - start + n) % n) - ((b - start + n) % n))
        .slice(0, left)
        .forEach((i) => { result[i] += 1; });
    return result;
}
