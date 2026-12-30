import { api } from './api.js';
import { h, toast } from './dom.js';
import { authView } from './views/auth.js';
import { groupsView } from './views/groups.js';
import { groupView } from './views/group.js';
import { inviteView } from './views/invite.js';

const root = document.getElementById('app');
let user = null;
let navigation = 0;

const routes = [
    [/^#\/grupos$/, () => groupsView({ user })],
    [/^#\/grupos\/(\d+)(?:\/(gastos|saldos|personas|historial))?$/, (id, tab) => groupView({ id, tab: tab ?? 'gastos' })],
    [/^#\/unirse\/([A-Za-z0-9]+)$/, (code) => inviteView({ code })],
];

function header() {
    return h('header', { class: 'top' },
        h('a', { class: 'brand', href: '#/grupos' }, 'apachas'),
        h('span', { class: 'who' }, user.displayName),
        h('button', { class: 'link', type: 'button', onclick: logout }, 'Salir'));
}

async function logout() {
    try {
        await api.post('/api/auth/logout');
        user = null;
        location.hash = '#/grupos';
        render();
    } catch (error) {
        toast(error.message);
    }
}

async function render() {
    // Si se cambia de página mientras otra carga, la que llega tarde se descarta.
    const current = ++navigation;
    if (!user) {
        root.replaceChildren(authView({ onlogin: start }));
        return;
    }
    const match = routes.map(([pattern, view]) => [location.hash.match(pattern), view]).find(([m]) => m);
    if (!match) {
        location.replace('#/grupos');
        return;
    }
    const [[, ...params], view] = match;
    let content;
    try {
        content = await view(...params);
    } catch (error) {
        if (error.status === 401) {
            user = null;
            render();
            return;
        }
        content = h('main', {}, h('h1', {}, 'No se ha podido cargar'), h('p', {}, error.message),
            h('p', {}, h('a', { href: '#/grupos' }, 'Volver a mis grupos')));
    }
    if (current === navigation) {
        root.replaceChildren(header(), content);
    }
}

async function start() {
    try {
        user = await api.get('/api/auth/me');
    } catch (error) {
        if (error.status !== 401) toast(error.message);
        user = null;
    }
    await render();
}

window.addEventListener('hashchange', render);
window.addEventListener('apachas:refresh', render);
start();
