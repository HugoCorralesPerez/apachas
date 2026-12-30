export class ApiError extends Error {
    constructor(status, message) {
        super(message);
        this.status = status;
    }
}

function csrfToken() {
    const cookie = document.cookie.split('; ').find((c) => c.startsWith('XSRF-TOKEN='));
    return cookie ? decodeURIComponent(cookie.slice('XSRF-TOKEN='.length)) : null;
}

async function request(method, path, body) {
    const headers = { Accept: 'application/json' };
    if (method !== 'GET') {
        if (!csrfToken()) await fetch('/api/auth/csrf');
        headers['X-XSRF-TOKEN'] = csrfToken();
    }
    if (body !== undefined && !(body instanceof URLSearchParams)) {
        headers['Content-Type'] = 'application/json';
        body = JSON.stringify(body);
    }
    let response;
    try {
        response = await fetch(path, { method, headers, body });
    } catch {
        throw new ApiError(0, 'No hay conexión con el servidor. Inténtalo de nuevo.');
    }
    if (response.status === 204) return null;
    const data = await response.json().catch(() => null);
    if (!response.ok) {
        throw new ApiError(response.status, data?.detail ?? 'Algo ha fallado. Inténtalo de nuevo.');
    }
    return data;
}

export const api = {
    get: (path) => request('GET', path),
    post: (path, body) => request('POST', path, body),
    put: (path, body) => request('PUT', path, body),
    delete: (path) => request('DELETE', path),
};
