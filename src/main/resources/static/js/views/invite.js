import { api } from '../api.js';
import { form, h } from '../dom.js';

export async function inviteView({ code }) {
    const invite = await api.get(`/api/invites/${code}`);
    if (invite.alreadyMember) {
        return h('main', {}, h('h1', {}, invite.groupName), h('p', {}, 'Ya formas parte de este grupo.'),
            h('p', {}, h('a', { href: `#/grupos/${invite.groupId}` }, 'Abrir el grupo')));
    }
    const option = (value, text, checked) => h('label', { class: 'choice' },
        h('input', { type: 'radio', name: 'persona', value, checked }), text);
    const choices = h('fieldset', {}, h('legend', {}, '¿Quién eres?'),
        invite.unclaimed.map((m) => option(m.id, m.name, false)),
        option('', 'No estoy en la lista', true));

    return h('main', { class: 'narrow' },
        h('h1', {}, invite.groupName),
        h('p', {}, 'Te han invitado a este grupo. Si tu nombre ya está apuntado, elígelo y te quedarás con sus gastos.'),
        form({
            submitLabel: 'Unirme',
            onsubmit: async () => {
                const memberId = choices.querySelector('input:checked').value;
                const group = await api.post(`/api/invites/${code}/join`, { memberId: memberId ? Number(memberId) : null });
                location.hash = `#/grupos/${group.id}`;
            },
        }, invite.unclaimed.length > 0 && choices));
}
