/**
 * Crea un elemento. El texto se inserta siempre como texto, nunca como HTML,
 * así que un nombre como "<script>" no puede ejecutarse.
 */
export function h(tag, props = {}, ...children) {
    const element = document.createElement(tag);
    for (const [name, value] of Object.entries(props)) {
        if (value === undefined || value === null || value === false) continue;
        if (name.startsWith('on')) element.addEventListener(name.slice(2), value);
        else if (name === 'class') element.className = value;
        else if (name === 'value') element.value = value;
        else element.setAttribute(name, value === true ? '' : value);
    }
    element.append(...children.flat().filter((c) => c !== null && c !== undefined && c !== false));
    return element;
}

let fieldCount = 0;

export function field(label, control, hint) {
    control.id = `campo-${++fieldCount}`;
    return h('div', { class: 'field' }, h('label', { for: control.id }, label), control,
        hint && h('p', { class: 'hint' }, hint));
}

export function select(options, value, props = {}) {
    const element = h('select', props, options.map(([key, text]) => h('option', { value: key }, text)));
    element.value = value;
    return element;
}

let toastTimer;

export function toast(message) {
    const box = document.getElementById('toast');
    box.textContent = message;
    box.classList.add('visible');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => box.classList.remove('visible'), 4500);
}

/** Formulario que bloquea el botón mientras envía y enseña el error encima del botón. */
export function form({ submitLabel, onsubmit, extra }, ...children) {
    const error = h('p', { class: 'error', role: 'alert' });
    const button = h('button', { class: 'primary', type: 'submit' }, submitLabel);
    return h('form', {
        novalidate: true,
        onsubmit: async (event) => {
            event.preventDefault();
            error.textContent = '';
            button.disabled = true;
            try {
                await onsubmit();
            } catch (e) {
                error.textContent = e.message;
            } finally {
                button.disabled = false;
            }
        },
    }, ...children, error, h('div', { class: 'actions' }, button, extra));
}

/** Abre un diálogo modal. `build` recibe la función que lo cierra y devuelve el contenido. */
export function openDialog(title, build) {
    const titleId = `dialogo-${++fieldCount}`;
    const dialog = h('dialog', { 'aria-labelledby': titleId, onclose: () => dialog.remove() });
    const close = () => dialog.close();
    dialog.append(
        h('header', {}, h('h2', { id: titleId }, title),
            h('button', { class: 'link', type: 'button', onclick: close }, 'Cerrar')),
        build(close));
    document.body.append(dialog);
    dialog.showModal();
    return dialog;
}

export function confirmDialog({ title, text, action, onconfirm }) {
    openDialog(title, (close) => form({
        submitLabel: action,
        extra: h('button', { type: 'button', onclick: close }, 'Cancelar'),
        onsubmit: async () => {
            await onconfirm();
            close();
        },
    }, h('p', {}, text)));
}
