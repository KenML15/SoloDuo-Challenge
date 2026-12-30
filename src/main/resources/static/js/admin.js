const API = '/api';
const TOKEN_KEY = 'cachi-admin-token';

function escapeHtml(value) {
    return String(value ?? '')
        .replaceAll('&', '&amp;')
        .replaceAll('<', '&lt;')
        .replaceAll('>', '&gt;')
        .replaceAll('"', '&quot;')
        .replaceAll("'", '&#039;');
}

function adminHeaders(json = false) {
    const headers = { Authorization: `Bearer ${sessionStorage.getItem(TOKEN_KEY) || ''}` };
    if (json) headers['Content-Type'] = 'application/json';
    return headers;
}

function showLogin(message = '') {
    document.getElementById('loginPanel').hidden = false;
    document.getElementById('adminPanel').hidden = true;
    document.getElementById('loginMessage').textContent = message;
}

function showAdmin() {
    document.getElementById('loginPanel').hidden = true;
    document.getElementById('adminPanel').hidden = false;
}

async function verifyToken(token) {
    const response = await fetch(`${API}/challenge/admin/verify`, {
        headers: { Authorization: `Bearer ${token}` }
    });
    if (!response.ok) throw new Error(response.status === 503
        ? 'El organizador aún no ha configurado ADMIN_TOKEN en el servidor.'
        : 'Token incorrecto o acceso no disponible.');
}

async function checkDraw() {
    const week = document.getElementById('weekInput').value;
    const response = await fetch(`${API}/challenge/duo/${week}`);
    const message = document.getElementById('drawMessage');
    if (!response.ok) {
        message.textContent = 'No se pudo consultar la semana.';
        return;
    }
    const pairs = await response.json();
    const button = document.getElementById('generateDuoBtn');
    button.disabled = pairs.length > 0;
    message.textContent = pairs.length
        ? `Sorteo cerrado: ${pairs[0].drawId || 'resultado histórico'} · ${pairs[0].drawnAt || 'fecha anterior no disponible'}`
        : 'Todavía no hay sorteo para esta semana.';
}

async function loadRoster() {
    const body = document.getElementById('rosterBody');
    body.innerHTML = '<tr><td colspan="4" class="table-loading">Cargando participantes…</td></tr>';
    try {
        const response = await fetch(`${API}/players?includeInactive=true`, { headers: adminHeaders() });
        if (!response.ok) throw new Error('No se pudo cargar la lista de participantes.');
        const players = await response.json();
        if (!players.length) {
            body.innerHTML = '<tr><td colspan="4" class="empty">No hay participantes.</td></tr>';
            return;
        }
        body.innerHTML = players.map(player => `
            <tr>
                <td>${escapeHtml(player.riotId)}${player.bountyTarget ? ' 🎯' : ''}</td>
                <td>${escapeHtml(player.mainRole || '—')}</td>
                <td>${player.active ? '<span class="lp-pos">Activo</span>' : '<span class="match-excluded">Inactivo</span>'}</td>
                <td><button class="btn-ghost roster-toggle" type="button" data-id="${player.id}" data-active="${!player.active}">${player.active ? 'Desactivar' : 'Reactivar'}</button>
                    <label class="btn-ghost">Foto<input type="file" accept="image/*" class="avatar-input" data-id="${player.id}" hidden></label>
                    ${player.active && !player.bountyTarget ? `<button class="btn-ghost bounty-set" type="button" data-id="${player.id}">Poner recompensa</button>` : ''}</td>
            </tr>`).join('');
    } catch (error) {
        body.innerHTML = `<tr><td colspan="4" class="empty">${escapeHtml(error.message)}</td></tr>`;
    }
}

document.getElementById('loginForm').addEventListener('submit', async (event) => {
    event.preventDefault();
    const token = document.getElementById('adminToken').value.trim();
    try {
        await verifyToken(token);
        sessionStorage.setItem(TOKEN_KEY, token);
        document.getElementById('adminToken').value = '';
        showAdmin();
        await Promise.all([checkDraw(), loadRoster()]);
    } catch (error) {
        sessionStorage.removeItem(TOKEN_KEY);
        showLogin(error.message);
    }
});

document.getElementById('logoutBtn').addEventListener('click', () => {
    sessionStorage.removeItem(TOKEN_KEY);
    showLogin('Sesión cerrada.');
});

document.getElementById('playerForm').addEventListener('submit', async (event) => {
    event.preventDefault();
    const message = document.getElementById('playerMessage');
    const player = {
        riotId: document.getElementById('riotId').value.trim(),
        mainRole: document.getElementById('mainRole').value,
        bountyTarget: document.getElementById('bountyTarget').checked
    };
    try {
        const response = await fetch(`${API}/players`, {
            method: 'POST',
            headers: adminHeaders(true),
            body: JSON.stringify(player)
        });
        if (!response.ok) {
            if (response.status === 401) throw new Error('El token expiró. Vuelve a iniciar sesión.');
            if (response.status === 409) throw new Error('Ese Riot ID ya está registrado.');
            throw new Error('No se pudo registrar el participante.');
        }
        event.target.reset();
        message.textContent = `${player.riotId} agregado correctamente.`;
        await loadRoster();
    } catch (error) {
        message.textContent = error.message;
    }
});

document.getElementById('syncBtn').addEventListener('click', async (event) => {
    const button = event.currentTarget;
    const message = document.getElementById('syncMessage');
    button.disabled = true;
    message.textContent = 'Sincronizando datos con Riot; puede tardar un momento…';
    try {
        const response = await fetch(`${API}/challenge/sync`, {
            method: 'POST',
            headers: adminHeaders()
        });
        if (!response.ok) throw new Error(response.status === 401
            ? 'El token expiró. Vuelve a iniciar sesión.'
            : 'No se pudo completar la sincronización.');
        const result = await response.json();
        message.textContent = result.failedPlayers
            ? `Sincronización parcial: ${result.syncedPlayers} correctos. Fallaron: ${result.failedPlayers}.`
            : `Sincronización completada: ${result.syncedPlayers} participantes procesados.`;
    } catch (error) {
        message.textContent = error.message;
    } finally {
        button.disabled = false;
    }
});

document.getElementById('generateDuoBtn').addEventListener('click', async (event) => {
    const button = event.currentTarget;
    const week = document.getElementById('weekInput').value;
    const message = document.getElementById('drawMessage');
    button.disabled = true;
    try {
        const response = await fetch(`${API}/challenge/duo/generate/${week}`, {
            method: 'POST',
            headers: adminHeaders()
        });
        if (!response.ok) {
            const detail = await response.json().catch(() => ({}));
            throw new Error(response.status === 409
                ? 'Ya existe un sorteo para esta semana; el resultado es inmutable.'
                : detail.detail || 'No se pudo realizar el sorteo.');
        }
        const pairs = await response.json();
        message.textContent = `Sorteo publicado: ${pairs.length} equipos. ID ${pairs[0]?.drawId || 'no disponible'}.`;
    } catch (error) {
        message.textContent = error.message;
        await checkDraw();
    }
});

document.getElementById('checkDrawBtn').addEventListener('click', checkDraw);
document.getElementById('weekInput').addEventListener('change', checkDraw);
document.getElementById('refreshRosterBtn').addEventListener('click', loadRoster);
async function toAvatar(file) {
    const bitmap = await createImageBitmap(file);
    const side = Math.min(bitmap.width, bitmap.height);
    const canvas = document.createElement('canvas');
    canvas.width = canvas.height = 160;
    canvas.getContext('2d').drawImage(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2,
        side, side, 0, 0, 160, 160);
    return canvas.toDataURL('image/jpeg', 0.85);
}

document.getElementById('rosterBody').addEventListener('change', async (event) => {
    const input = event.target.closest('.avatar-input');
    if (!input || !input.files[0]) return;
    const message = document.getElementById('playerMessage');
    try {
        const response = await fetch(`${API}/players/${input.dataset.id}/avatar`, {
            method: 'PUT',
            headers: adminHeaders(true),
            body: JSON.stringify({ image: await toAvatar(input.files[0]) })
        });
        if (!response.ok) throw new Error('No se pudo guardar la foto.');
        message.textContent = 'Foto guardada.';
    } catch (error) {
        message.textContent = error.message;
    }
});

document.getElementById('rosterBody').addEventListener('click', async (event) => {
    const bounty = event.target.closest('.bounty-set');
    if (!bounty) return;
    const response = await fetch(`${API}/players/${bounty.dataset.id}/bounty`, {
        method: 'PUT',
        headers: adminHeaders()
    });
    if (response.ok) await loadRoster();
    else document.getElementById('playerMessage').textContent = 'No se pudo cambiar la recompensa.';
});

document.getElementById('rosterBody').addEventListener('click', async (event) => {
    const button = event.target.closest('.roster-toggle');
    if (!button) return;
    button.disabled = true;
    try {
        const active = button.dataset.active === 'true';
        const response = active
            ? await fetch(`${API}/players/${button.dataset.id}/active`, {
                method: 'PATCH',
                headers: adminHeaders(true),
                body: JSON.stringify({ active: true })
            })
            : await fetch(`${API}/players/${button.dataset.id}`, {
                method: 'DELETE',
                headers: adminHeaders()
            });
        if (!response.ok) throw new Error('No se pudo actualizar el participante.');
        await loadRoster();
    } catch (error) {
        document.getElementById('playerMessage').textContent = error.message;
        button.disabled = false;
    }
});

(async () => {
    const token = sessionStorage.getItem(TOKEN_KEY);
    if (!token) return;
    try {
        await verifyToken(token);
        showAdmin();
        await Promise.all([checkDraw(), loadRoster()]);
    } catch {
        sessionStorage.removeItem(TOKEN_KEY);
    }
})();
