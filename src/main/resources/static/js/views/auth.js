import { api } from '../api.js';
import { field, form, h } from '../dom.js';

export function authView({ onlogin }) {
    const panel = h('div', { class: 'panel' });

    async function login(email, password) {
        try {
            await api.post('/api/auth/login', new URLSearchParams({ email, password }));
        } catch (error) {
            throw error.status === 401 ? new Error('El correo o la contraseña no son correctos.') : error;
        }
        await onlogin();
    }

    function show(registering) {
        const name = h('input', { autocomplete: 'name', maxlength: 50 });
        const email = h('input', { type: 'email', autocomplete: 'email', maxlength: 254 });
        const password = h('input', {
            type: 'password', autocomplete: registering ? 'new-password' : 'current-password',
        });
        panel.replaceChildren(
            h('h2', {}, registering ? 'Crear cuenta' : 'Entrar'),
            form({
                submitLabel: registering ? 'Crear cuenta' : 'Entrar',
                extra: h('button', { type: 'button', class: 'link', onclick: () => show(!registering) },
                    registering ? 'Ya tengo cuenta' : 'Crear una cuenta'),
                onsubmit: async () => {
                    if (registering) {
                        await api.post('/api/auth/register', {
                            displayName: name.value, email: email.value.trim(), password: password.value,
                        });
                    }
                    await login(email.value.trim(), password.value);
                },
            },
            registering && field('Nombre', name),
            field('Correo', email),
            field('Contraseña', password, registering && 'Al menos 8 caracteres.')));
    }

    show(false);
    return h('main', { class: 'auth' },
        h('div', { class: 'intro' },
            h('h1', {}, 'apachas'),
            h('p', {}, 'Apunta quién paga cada cosa. Salda cuentas con el mínimo de pagos.')),
        panel);
}
