const API = '/api/challenge';
const PLAYERS_API = '/api/players';
let lpChartInstance = null;

function escapeHtml(value) {
    return String(value ?? '')
        .replaceAll('&', '&amp;')
        .replaceAll('<', '&lt;')
        .replaceAll('>', '&gt;')
        .replaceAll('"', '&quot;')
        .replaceAll("'", '&#039;');
}

// Navegación por pestañas
const tabTitles = {
    soloq: 'Clasificación SoloQ',
    equipos: 'Equipos / Parejas DuoQ',
    grafica: 'Gráfica de LP',
    admin: 'Gestión del reto'
};

document.querySelectorAll('.nav-tab').forEach(btn => {
    btn.addEventListener('click', () => {
        const target = btn.dataset.tab;
        document.querySelectorAll('.nav-tab').forEach(b => b.classList.remove('active'));
        document.querySelectorAll('.tab-content').forEach(s => s.classList.remove('active'));
        btn.classList.add('active');
        document.getElementById(`tab-${target}`).classList.add('active');
        document.getElementById('pageTitle').textContent = tabTitles[target];
        if (target === 'grafica') loadLpChart();
    });
});

async function loadLeaderboard() {
    const tbody = document.getElementById('leaderboardBody');
    tbody.innerHTML = '<tr><td colspan="7" class="table-loading">Cargando clasificación...</td></tr>';

    try {
        const res = await fetch(`${API}/leaderboard`);
        if (!res.ok) throw new Error('No se pudo cargar la clasificación');
        const rows = await res.json();

        document.getElementById('statPlayers').textContent = rows.length;
        document.getElementById('statLeader').textContent = rows[0]?.riotId ?? '—';
        document.getElementById('statScore').textContent = rows.length ? `${rows[0].totalScore} pts` : '0 pts';

        if (!rows.length) {
            tbody.innerHTML = '<tr><td colspan="7" class="empty">Aún no hay jugadores registrados.</td></tr>';
            return;
        }

        tbody.innerHTML = rows.map((p, idx) => {
            const pos = idx + 1;
            const posClass = pos <= 3 ? `pos-${pos}` : '';
            const lpClass = p.netLpGain >= 0 ? 'lp-pos' : 'lp-neg';
            const lpText = p.netLpGain >= 0 ? `+${p.netLpGain}` : p.netLpGain;
            const tierText = p.tier ? `${escapeHtml(p.tier)} ${escapeHtml(p.rank || '')}<br><span class="muted">${p.currentLp} LP</span>` : 'Sin sincronizar';
            const bountyBadge = p.bountyTarget ? '<span class="badge-bounty">OBJETIVO</span>' : '';
            const bonusText = p.bountyBonus > 0 ? `<span class="lp-pos">+${p.bountyBonus}</span>` : '<span class="muted">—</span>';
            const initials = escapeHtml((p.riotId || '?').charAt(0).toUpper());

            return `
                <tr>
                    <td class="col-pos"><span class="pos-badge ${posClass}">${pos}</span></td>
                    <td><div class="player-cell"><span class="player-avatar">${initials}</span><div><strong>${escapeHtml(p.riotId)}</strong>${bountyBadge}</div></div></td>
                    <td><span class="role-chip">${escapeHtml(p.mainRole || '-').toUpperCase()}</span></td>
                    <td>${tierText}</td>
                    <td class="${lpClass}">${lpText} LP</td>
                    <td>${bonusText}</td>
                    <td class="text-right score-cell">${p.totalScore} pts</td>
                </tr>
            `;
        }).join('');
    } catch (error) {
        tbody.innerHTML = '<tr><td colspan="7" class="empty">No se pudo cargar la clasificación.</td></tr>';
    }
}

async function loadDuoPairs() {
    const week = document.getElementById('weekInput').value || 1;
    const grid = document.getElementById('duoGrid');
    grid.innerHTML = '<p class="empty">Cargando parejas...</p>';

    try {
        const res = await fetch(`${API}/duo/${week}`);
        if (!res.ok) throw new Error('No se pudieron cargar las parejas');
        const pairs = await res.json();

        if (!pairs.length) {
            grid.innerHTML = '<p class="empty">Aún no hay parejas sorteadas para esta semana.</p>';
            return;
        }

        grid.innerHTML = pairs.map((pair, idx) => {
            const p1 = pair.player1;
            const p2 = pair.player2;
            const combinedClass = pair.combinedLpGain >= 0 ? 'lp-pos' : 'lp-neg';
            const combinedText = pair.combinedLpGain >= 0 ? `+${pair.combinedLpGain}` : pair.combinedLpGain;

            return `
                <div class="team-card">
                    <div class="team-banner">
                        <strong>EQUIPO ${String(idx + 1).padStart(2, '0')}</strong>
                        <span>SEMANA ${pair.weekNumber}</span>
                    </div>
                    <div class="team-body">
                        <div class="member-row">
                            <span class="member-name">${escapeHtml(p1?.riotId || 'N/A')}</span>
                            <span class="member-role">${escapeHtml(p1?.mainRole || '-').toUpperCase()}</span>
                        </div>
                        <div class="member-row">
                            <span class="member-name">${p2 ? escapeHtml(p2.riotId) : 'Jugada solo (rotación)'}</span>
                            <span class="member-role">${p2?.mainRole ? escapeHtml(p2.mainRole).toUpperCase() : 'SOLO'}</span>
                        </div>
                    </div>
                    <div class="team-footer">
                        <span>LP combinados</span>
                        <strong class="${combinedClass}">${combinedText} LP</strong>
                    </div>
                </div>
            `;
        }).join('');
    } catch (error) {
        grid.innerHTML = '<p class="empty">No se pudieron cargar las parejas.</p>';
    }
}

async function loadLpChart() {
    const res = await fetch(`${API}/lp-history`);
    const snapshots = await res.json();
    const ctx = document.getElementById('lpChart').getContext('2d');

    if (lpChartInstance) lpChartInstance.destroy();

    const dates = [...new Set(snapshots.map(s => s.snapshotDate))];
    const byPlayer = {};
    snapshots.forEach(s => {
        const name = s.player ? s.player.riotId : 'Jugador';
        if (!byPlayer[name]) byPlayer[name] = {};
        byPlayer[name][s.snapshotDate] = s.netLpGain;
    });

    const palette = ['#FFD54F', '#5CE1E6', '#FF4FA3', '#34D399', '#A78BFA', '#FB923C'];
    const datasets = Object.keys(byPlayer).map((name, i) => ({
        label: name,
        data: dates.map(d => byPlayer[name][d] ?? null),
        borderColor: palette[i % palette.length],
        backgroundColor: palette[i % palette.length],
        tension: 0.3,
        spanGaps: true
    }));

    lpChartInstance = new Chart(ctx, {
        type: 'line',
        data: { labels: dates, datasets },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: { legend: { labels: { color: '#FFFFFF' } } },
            scales: {
                x: { ticks: { color: '#9E95C2' }, grid: { color: 'rgba(255,255,255,0.06)' } },
                y: { ticks: { color: '#9E95C2' }, grid: { color: 'rgba(255,255,255,0.06)' } }
            }
        }
    });
}

document.getElementById('generateDuoBtn').addEventListener('click', async () => {
    const week = document.getElementById('weekInput').value || 1;
    await fetch(`${API}/duo/generate/${week}`, { method: 'POST' });
    loadDuoPairs();
});

document.getElementById('loadDuoBtn').addEventListener('click', loadDuoPairs);

document.getElementById('syncBtn').addEventListener('click', async () => {
    const btn = document.getElementById('syncBtn');
    btn.disabled = true;
    btn.textContent = 'Sincronizando...';
    try {
        const res = await fetch(`${API}/sync`, { method: 'POST' });
        if (!res.ok) throw new Error('Sync failed');
        await Promise.all([loadLeaderboard(), loadDuoPairs()]);
    } finally {
        btn.disabled = false;
        btn.innerHTML = '<span aria-hidden="true">↻</span> Sincronizar';
    }
});

document.getElementById('playerForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    const payload = {
        riotId: document.getElementById('riotId').value.trim(),
        mainRole: document.getElementById('mainRole').value,
        bountyTarget: document.getElementById('bountyTarget').checked
    };
    const res = await fetch(PLAYERS_API, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
    });
    if (res.ok) {
        e.target.reset();
        document.getElementById('formMessage').textContent = 'Jugador agregado correctamente.';
        await loadLeaderboard();
    } else {
        document.getElementById('formMessage').textContent = 'No se pudo agregar. Verifica el Riot ID y que no esté repetido.';
    }
});

loadLeaderboard();
loadDuoPairs();