import { api } from '../api.js';
import { confirmDialog, field, form, h, openDialog, select } from '../dom.js';
import { allocate, formatMoney, parseInput, toInput } from '../money.js';

export const CATEGORIES = [['FOOD', 'Comida'], ['TRANSPORT', 'Transporte'], ['LODGING', 'Alojamiento'],
    ['LEISURE', 'Ocio'], ['HOME', 'Casa'], ['SHOPPING', 'Compras'], ['OTHER', 'Otros']];

const SPLITS = [['EQUAL', 'A partes iguales'], ['SHARES', 'Por partes'], ['PERCENTAGE', 'Por porcentaje'],
    ['EXACT', 'Cantidades exactas']];

/** Fecha local en formato AAAA-MM-DD (toISOString daría la de Londres). */
export function today() {
    const now = new Date();
    return [now.getFullYear(), now.getMonth() + 1, now.getDate()].map((n) => String(n).padStart(2, '0')).join('-');
}

/** Sirve tanto para añadir como para editar, si se le pasa `expense`. */
export function expenseDialog({ base, group, expense, onsaved }) {
    openDialog(expense ? 'Editar gasto' : 'Añadir gasto', (close) => {
        const me = group.members.find((m) => m.me);
        const description = h('input', { maxlength: 120, value: expense?.description ?? '' });
        const amount = h('input', { inputmode: 'decimal', placeholder: '0,00', value: expense ? toInput(expense.amountCents) : '' });
        const date = h('input', { type: 'date', value: expense?.spentOn ?? today() });
        const payer = select(group.members.map((m) => [m.id, m.name]), expense?.payerId ?? me.id);
        const category = select(CATEGORIES, expense?.category ?? 'FOOD');
        const split = select(SPLITS, expense?.splitType ?? 'EQUAL');
        const status = h('p', { class: 'hint', 'aria-live': 'polite' });

        const rows = group.members.map((member) => {
            const share = expense?.shares.find((s) => s.memberId === member.id);
            const included = h('input', { type: 'checkbox', checked: !expense || Boolean(share) });
            const weight = h('input', { inputmode: 'decimal', 'aria-label': `Parte de ${member.name}` });
            const result = h('span', { class: 'amount' });
            return {
                member, share, included, weight, result,
                element: h('li', {}, h('label', {}, included, member.name), weight, result),
            };
        });
        const active = () => rows.filter((r) => r.included.checked);
        const money = (cents) => formatMoney(cents, group.currency);
        // Mientras nadie toque el reparto a mano, se recalcula solo al cambiar el importe o las personas.
        let edited = Boolean(expense);

        /** Valores de partida al cambiar el tipo de reparto. */
        function fillWeights() {
            const people = active();
            const type = split.value;
            const equalParts = people.map(() => 1);
            const values = { EQUAL: equalParts, SHARES: equalParts, PERCENTAGE: allocate(10000, equalParts),
                EXACT: allocate(parseInput(amount.value) ?? 0, equalParts) }[type];
            rows.forEach((row) => { row.weight.value = type === 'SHARES' ? '1' : '0,00'; });
            people.forEach((row, i) => { row.weight.value = type === 'SHARES' ? '1' : toInput(values[i]); });
        }

        function readWeights() {
            return active().map(({ weight }) => {
                if (split.value === 'EQUAL') return 1;
                if (split.value === 'SHARES') return /^\d+$/.test(weight.value.trim()) ? Number(weight.value) : null;
                return parseInput(weight.value);
            });
        }

        function update() {
            const type = split.value;
            const cents = parseInput(amount.value) ?? 0;
            const weights = readWeights();
            const valid = weights.every((w) => w !== null);
            const sum = valid ? weights.reduce((a, b) => a + b, 0) : 0;
            const amounts = valid ? (type === 'EXACT' ? weights : allocate(cents, weights)) : [];

            rows.forEach((row) => {
                row.weight.hidden = type === 'EQUAL';
                row.weight.disabled = !row.included.checked;
                row.result.textContent = '';
            });
            if (type !== 'PERCENTAGE' || sum === 10000) {
                active().forEach((row, i) => { row.result.textContent = valid ? money(amounts[i]) : ''; });
            }

            status.textContent = '';
            if (!valid) status.textContent = 'Hay un valor que no es un número válido.';
            else if (type === 'PERCENTAGE' && sum !== 10000) {
                status.textContent = `Suman ${toInput(sum)} %. Tienen que sumar 100 %.`;
            } else if (type === 'EXACT' && sum !== cents) {
                status.textContent = sum < cents ? `Faltan ${money(cents - sum)} por repartir.` : `Sobran ${money(sum - cents)}.`;
            }
        }

        if (expense) {
            rows.forEach((row) => {
                const value = row.share?.weight ?? 0;
                row.weight.value = split.value === 'SHARES' ? String(value || 1) : toInput(value);
            });
        } else {
            fillWeights();
        }
        update();
        const recalculate = () => {
            if (!edited) fillWeights();
            update();
        };
        split.addEventListener('change', () => { edited = false; recalculate(); });
        amount.addEventListener('input', recalculate);
        rows.forEach((row) => {
            row.included.addEventListener('change', recalculate);
            row.weight.addEventListener('input', () => { edited = true; update(); });
        });

        return form({
            submitLabel: expense ? 'Guardar cambios' : 'Añadir gasto',
            extra: expense && h('button', {
                type: 'button',
                onclick: () => confirmDialog({
                    title: 'Borrar gasto', action: 'Borrar gasto',
                    text: `Se borrará «${expense.description}» y se recalcularán los saldos.`,
                    onconfirm: async () => {
                        await api.delete(`${base}/expenses/${expense.id}`);
                        close();
                        onsaved();
                    },
                }),
            }, 'Borrar gasto'),
            onsubmit: async () => {
                const amountCents = parseInput(amount.value);
                if (!amountCents) throw new Error('Escribe un importe, por ejemplo 12,50.');
                const weights = readWeights();
                if (weights.includes(null)) throw new Error('Hay un valor del reparto que no es un número válido.');
                const body = {
                    description: description.value,
                    amountCents,
                    payerId: Number(payer.value),
                    spentOn: date.value || null,
                    category: category.value,
                    splitType: split.value,
                    participants: active().map((row, i) => ({ memberId: row.member.id, weight: weights[i] })),
                    version: expense?.version ?? null,
                };
                if (expense) await api.put(`${base}/expenses/${expense.id}`, body);
                else await api.post(`${base}/expenses`, body);
                close();
                onsaved();
            },
        },
        field('En qué', description),
        h('div', { class: 'pair' }, field(`Importe (${group.currency})`, amount), field('Fecha', date)),
        h('div', { class: 'pair' }, field('Quién ha pagado', payer), field('Categoría', category)),
        field('Cómo se reparte', split),
        h('fieldset', {}, h('legend', {}, 'Entre quiénes'), h('ul', { class: 'split' }, rows.map((r) => r.element)), status));
    });
}
