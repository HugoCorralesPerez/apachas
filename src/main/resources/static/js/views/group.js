import { api } from '../api.js';
import { confirmDialog, field, form, h, openDialog, select, toast } from '../dom.js';
import { formatMoney, parseInput, toInput } from '../money.js';
import { CATEGORIES, expenseDialog, today } from './expense-dialog.js';

const TABS = [['gastos', 'Gastos'], ['saldos', 'Saldos'], ['personas', 'Personas'], ['historial', 'Historial']];

const refresh = () => window.dispatchEvent(new Event('apachas:refresh'));
const formatDate = (iso) => new Date(`${iso}T00:00`).toLocaleDateString('es-ES', { day: 'numeric', month: 'short', year: 'numeric' });

export async function groupView({ id, tab }) {
    const base = `/api/groups/${id}`;
    const [group, summary] = await Promise.all([api.get(base), api.get(`${base}/summary`)]);
    const context = {
        base,
        group,
        summary,
        nameOf: (memberId) => group.members.find((m) => m.id === memberId)?.name ?? '',
        money: (cents) => formatMoney(cents, group.currency),
        me: group.members.find((m) => m.me),
    };
    const content = await { gastos: expensesTab, saldos: balancesTab, personas: peopleTab, historial: activityTab }[tab](context);
    return h('main', {},
        groupHeader(context),
        h('nav', { class: 'tabs', 'aria-label': 'Secciones del grupo' }, TABS.map(([key, label]) =>
            h('a', { href: `#/grupos/${id}/${key}`, 'aria-current': key === tab ? 'page' : null }, label))),
        content);
}

function groupHeader({ base, group, summary, money, me }) {
    const mine = summary.balances.find((b) => b.memberId === me.id).netCents;
    return h('div', { class: 'hero' },
        h('div', {}, h('h1', {}, group.name),
            h('button', {
                class: 'primary', type: 'button',
                onclick: () => expenseDialog({ base, group, onsaved: refresh }),
            }, 'Añadir gasto')),
        h('p', { class: `figure ${mine > 0 ? 'positive' : ''}` },
            h('span', {}, mine > 0 ? 'Te deben' : mine < 0 ? 'Debes' : 'Estás en paz'),
            h('strong', {}, money(Math.abs(mine)))));
}

// --- Gastos ---

async function expensesTab(context) {
    const { base, summary, money } = context;
    const list = h('div', { class: 'expenses' });
    const search = h('input', { type: 'search', 'aria-label': 'Buscar gastos', placeholder: 'Buscar' });
    const category = select([['', 'Todas las categorías'], ...CATEGORIES], '', { 'aria-label': 'Categoría' });
    let latest = 0;

    async function load(page) {
        const query = new URLSearchParams({ page });
        if (search.value.trim()) query.set('q', search.value.trim());
        if (category.value) query.set('category', category.value);
        const current = ++latest;
        const result = await api.get(`${base}/expenses?${query}`);
        if (current === latest) showPage(result, page);
    }

    function showPage(result, page) {
        if (page === 0) list.replaceChildren();
        list.querySelector('.more')?.remove();
        list.append(...result.items.map((e) => expenseRow(e, context)));
        if (page + 1 < result.totalPages) {
            list.append(h('button', { class: 'more', type: 'button', onclick: () => tryLoad(page + 1) }, 'Ver más'));
        }
        if (result.totalItems === 0) {
            const filtered = search.value.trim() || category.value;
            list.append(h('p', { class: 'empty' }, filtered
                ? 'Ningún gasto coincide con la búsqueda.' : 'Todavía no hay gastos. Añade el primero.'));
        }
    }

    const tryLoad = (page) => load(page).catch((error) => toast(error.message));
    let typing;
    search.addEventListener('input', () => {
        clearTimeout(typing);
        typing = setTimeout(() => tryLoad(0), 250);
    });
    category.addEventListener('change', () => tryLoad(0));
    await load(0);

    const largest = summary.categories[0]?.amountCents ?? 1;
    return h('div', { class: 'columns' },
        h('section', { 'aria-label': 'Lista de gastos' }, h('div', { class: 'filters' }, search, category), list),
        h('aside', {},
            h('h2', {}, 'Total del grupo'), h('p', { class: 'total' }, money(summary.totalCents)),
            h('ul', { class: 'categories' }, summary.categories.map((c) => {
                const bar = h('span', { class: 'bar' });
                bar.style.width = `${(c.amountCents / largest) * 100}%`;
                return h('li', {}, h('span', {}, categoryName(c.category)), h('span', {}, money(c.amountCents)), bar);
            })),
            summary.totalCents > 0 && h('p', {}, h('a', { href: `${base}/expenses/export`, download: 'gastos.csv' }, 'Descargar en CSV'))));
}

const categoryName = (key) => CATEGORIES.find(([k]) => k === key)[1];

function expenseRow(expense, { base, group, me, nameOf, money }) {
    const share = expense.shares.find((s) => s.memberId === me.id);
    return h('button', {
        class: 'expense', type: 'button',
        onclick: () => expenseDialog({ base, group, expense, onsaved: refresh }),
    },
    h('span', { class: 'date' }, formatDate(expense.spentOn)),
    h('span', { class: 'what' }, h('strong', {}, expense.description),
        h('span', {}, `${categoryName(expense.category)}. Pagó ${nameOf(expense.payerId)}, entre ${expense.shares.length}.`)),
    h('span', { class: 'amount' }, h('strong', {}, money(expense.amountCents)),
        h('span', {}, share ? `Tu parte: ${money(share.amountCents)}` : 'No participas')));
}

// --- Saldos ---

async function balancesTab(context) {
    const { base, summary, nameOf, money } = context;
    const payments = await api.get(`${base}/payments`);
    const { transfers, optimal } = summary;
    return h('div', { class: 'columns' },
        h('section', {}, h('h2', {}, 'Cómo va cada uno'), axis(context)),
        h('section', {},
            h('h2', {}, transfers.length ? `Para quedar en paz: ${transfers.length} ${transfers.length === 1 ? 'pago' : 'pagos'}` : 'Cuentas saldadas'),
            transfers.length === 0 && h('p', {}, 'Nadie debe nada a nadie.'),
            h('ul', { class: 'transfers' }, transfers.map((t) => h('li', {},
                h('span', {}, h('strong', {}, nameOf(t.fromId)), ' paga a ', h('strong', {}, nameOf(t.toId))),
                h('span', { class: 'amount' }, money(t.amountCents)),
                h('button', { type: 'button', onclick: () => paymentDialog(context, t) }, 'Apuntar pago')))),
            transfers.length > 0 && h('p', { class: 'hint' }, optimal
                ? 'Es el menor número de pagos posible.'
                : 'Hay muchas personas con saldo pendiente, así que es una buena solución, pero puede que no la más corta.'),
            h('p', {}, h('button', { class: 'link', type: 'button', onclick: () => paymentDialog(context) }, 'Apuntar otro pago')),
            payments.length > 0 && h('h2', {}, 'Pagos apuntados'),
            h('ul', { class: 'transfers' }, payments.map((p) => h('li', {},
                h('span', {}, `${nameOf(p.fromId)} a ${nameOf(p.toId)}, ${formatDate(p.paidOn)}`),
                h('span', { class: 'amount' }, money(p.amountCents)),
                h('button', {
                    type: 'button',
                    onclick: () => confirmDialog({
                        title: 'Borrar pago',
                        text: `Se borrará el pago de ${nameOf(p.fromId)} a ${nameOf(p.toId)} y los saldos volverán a contarlo como deuda.`,
                        action: 'Borrar pago',
                        onconfirm: async () => {
                            await api.delete(`${base}/payments/${p.id}`);
                            refresh();
                        },
                    }),
                }, 'Borrar'))))));
}

/** Eje central: a la izquierda quien debe, a la derecha a quien le deben. */
function axis({ summary, nameOf, money }) {
    const largest = Math.max(1, ...summary.balances.map((b) => Math.abs(b.netCents)));
    const sorted = [...summary.balances].sort((a, b) => b.netCents - a.netCents);
    return h('ul', { class: 'axis' }, sorted.map(({ memberId, netCents }) => {
        const bar = h('span', { class: `bar ${netCents > 0 ? 'positive' : 'negative'}` });
        bar.style.width = `${(Math.abs(netCents) / largest) * 50}%`;
        const state = netCents > 0 ? 'Le deben' : netCents < 0 ? 'Debe' : 'En paz';
        return h('li', {}, h('span', { class: 'name' }, nameOf(memberId)),
            h('span', { class: 'amount' }, netCents ? `${state} ${money(Math.abs(netCents))}` : state),
            h('span', { class: 'track' }, bar));
    }));
}

function paymentDialog({ base, group, me }, transfer) {
    const people = group.members.map((m) => [m.id, m.name]);
    const other = group.members.find((m) => m.id !== me.id);
    if (!other) {
        toast('Añade primero a otra persona al grupo.');
        return;
    }
    openDialog('Apuntar pago', (close) => {
        const from = select(people, transfer?.fromId ?? me.id);
        const to = select(people, transfer?.toId ?? other.id);
        const amount = h('input', { inputmode: 'decimal', value: transfer ? toInput(transfer.amountCents) : '' });
        const date = h('input', { type: 'date', value: today() });
        return form({
            submitLabel: 'Guardar pago',
            onsubmit: async () => {
                const amountCents = parseInput(amount.value);
                if (!amountCents) throw new Error('Escribe un importe, por ejemplo 12,50.');
                await api.post(`${base}/payments`, {
                    fromId: Number(from.value), toId: Number(to.value), amountCents, paidOn: date.value || null,
                });
                close();
                refresh();
            },
        }, field('Quién paga', from), field('A quién', to), field(`Importe (${group.currency})`, amount), field('Fecha', date));
    });
}

// --- Personas ---

async function peopleTab({ base, group }) {
    const link = `${location.origin}/#/unirse/${group.inviteCode}`;
    const linkInput = h('input', { readonly: true, value: link, 'aria-label': 'Enlace de invitación' });
    const newName = h('input', { maxlength: 50 });

    async function copy() {
        try {
            await navigator.clipboard.writeText(link);
            toast('Enlace copiado.');
        } catch {
            linkInput.select();
            toast('Selecciona el enlace y cópialo.');
        }
    }

    return h('div', { class: 'columns' },
        h('section', {}, h('h2', {}, 'Personas'),
            h('ul', { class: 'people' }, group.members.map((m) => h('li', {},
                h('span', {}, h('strong', {}, m.name), m.me ? ' (tú)' : ''),
                h('span', { class: 'hint' }, m.hasAccount ? 'Con cuenta' : 'Sin cuenta'),
                (group.owner ? !m.me : m.me || !m.hasAccount) && h('button', {
                    type: 'button', onclick: () => removeMember(base, m),
                }, m.me ? 'Salir del grupo' : 'Quitar')))),
            form({
                submitLabel: 'Añadir',
                onsubmit: async () => {
                    await api.post(`${base}/members`, { name: newName.value });
                    refresh();
                },
            }, field('Añadir a alguien', newName))),
        h('section', {}, h('h2', {}, 'Invitar'),
            h('p', {}, 'Quien abra este enlace podrá entrar en el grupo.'),
            h('div', { class: 'copy' }, linkInput, h('button', { type: 'button', onclick: copy }, 'Copiar')),
            group.owner && h('div', { class: 'owner' }, h('h2', {}, 'Ajustes del grupo'),
                h('button', { type: 'button', onclick: () => renameGroup(base, group) }, 'Cambiar nombre'),
                h('button', {
                    type: 'button',
                    onclick: () => confirmDialog({
                        title: 'Renovar enlace', action: 'Renovar enlace',
                        text: 'El enlace actual dejará de funcionar. Quien ya está en el grupo no notará nada.',
                        onconfirm: async () => {
                            await api.post(`${base}/invite`);
                            refresh();
                        },
                    }),
                }, 'Renovar enlace'),
                h('button', {
                    type: 'button',
                    onclick: () => confirmDialog({
                        title: 'Borrar grupo', action: 'Borrar grupo',
                        text: `Se borrará «${group.name}» con todos sus gastos y pagos, para todas las personas. No se puede deshacer.`,
                        onconfirm: async () => {
                            await api.delete(base);
                            location.hash = '#/grupos';
                        },
                    }),
                }, 'Borrar grupo'))));
}

function removeMember(base, member) {
    confirmDialog({
        title: member.me ? 'Salir del grupo' : `Quitar a ${member.name}`,
        text: 'Solo es posible si no aparece en ningún gasto ni pago.',
        action: member.me ? 'Salir' : 'Quitar',
        onconfirm: async () => {
            await api.delete(`${base}/members/${member.id}`);
            if (member.me) location.hash = '#/grupos';
            else refresh();
        },
    });
}

function renameGroup(base, group) {
    openDialog('Cambiar nombre', (close) => {
        const name = h('input', { maxlength: 80, value: group.name });
        return form({
            submitLabel: 'Guardar',
            onsubmit: async () => {
                await api.put(base, { name: name.value });
                close();
                refresh();
            },
        }, field('Nombre', name));
    });
}

// --- Historial ---

async function activityTab({ base }) {
    const items = await api.get(`${base}/activity`);
    return h('section', {}, h('h2', {}, 'Últimos cambios'),
        h('ul', { class: 'activity' }, items.map((a) => h('li', {},
            h('time', { datetime: a.createdAt }, new Date(a.createdAt).toLocaleString('es-ES', { dateStyle: 'medium', timeStyle: 'short' })),
            h('span', {}, h('strong', {}, a.actor), ` ${a.message}`)))));
}
