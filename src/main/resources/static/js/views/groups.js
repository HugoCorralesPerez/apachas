import { api } from '../api.js';
import { field, form, h, openDialog, select } from '../dom.js';
import { formatMoney } from '../money.js';

const CURRENCIES = [['EUR', 'Euro (EUR)'], ['USD', 'Dólar (USD)'], ['GBP', 'Libra (GBP)'],
    ['CHF', 'Franco suizo (CHF)'], ['MXN', 'Peso mexicano (MXN)']];

export async function groupsView() {
    const groups = await api.get('/api/groups');
    return h('main', {},
        h('div', { class: 'title' }, h('h1', {}, 'Mis grupos'),
            h('button', { class: 'primary', type: 'button', onclick: newGroup }, 'Nuevo grupo')),
        groups.length
            ? h('ul', { class: 'groups' }, groups.map(groupRow))
            : h('p', { class: 'empty' }, 'Todavía no estás en ningún grupo. Crea uno o abre el enlace de invitación que te hayan pasado.'));
}

function groupRow(group) {
    const cents = group.myBalanceCents;
    return h('li', {}, h('a', { href: `#/grupos/${group.id}` },
        h('span', { class: 'name' }, group.name),
        h('span', { class: 'state' }, cents > 0 ? 'Te deben' : cents < 0 ? 'Debes' : 'En paz'),
        h('span', { class: `amount ${cents > 0 ? 'positive' : ''}` }, formatMoney(Math.abs(cents), group.currency))));
}

function newGroup() {
    openDialog('Nuevo grupo', (close) => {
        const name = h('input', { maxlength: 80 });
        const currency = select(CURRENCIES, 'EUR');
        const people = h('textarea', { rows: 4 });
        return form({
            submitLabel: 'Crear grupo',
            onsubmit: async () => {
                const group = await api.post('/api/groups', {
                    name: name.value,
                    currency: currency.value,
                    memberNames: people.value.split('\n').map((n) => n.trim()).filter(Boolean),
                });
                close();
                location.hash = `#/grupos/${group.id}`;
            },
        },
        field('Nombre', name), field('Moneda', currency),
        field('Otras personas', people, 'Un nombre por línea. No necesitan cuenta; podrán unirse después con un enlace.'));
    });
}
