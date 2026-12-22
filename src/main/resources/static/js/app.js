const API = '/api/challenge';
const PLAYERS_API = '/api/players';
let lpChartInstance = null;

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
    const res = await fetch(`${API}/leaderboard`);
    const rows = await res.json();
    const tbody = document.getElementById('leaderboardBody');

    if (!rows.length) {
        tbody.innerHTML = '<tr><td colspan="7" class="empty">Aún no hay jugadores registrados.</td></tr>';
        return;
    }

    tbody.innerHTML = rows.map((p, idx) => {
        const pos = idx + 1;
        const posClass = pos <= 3 ? `pos-${pos}` : '';
        const lpClass = p.netLpGain >= 0 ? 'lp-pos' : 'lp-neg';
        const lpText = p.netLpGain >= 0 ? `+${p.netLpGain}` : p.netLpGain;
        const tierText = p.tier ? `${p.tier} ${p.rank || ''} (${p.currentLp} LP)` : 'Sin sincronizar';
        const bountyBadge = p.bountyTarget ? '<span class="badge-bounty">RECOMPENSA</span>' : '';
        const bonusText = p.bountyBonus > 0 ? `<span class="lp-pos">+${p.bountyBonus}</span>` : '-';

        return `
            <tr>
                <td class="col-pos"><span class="pos-badge ${posClass}">${pos}</span></td>
                <td><strong>${p.riotId}</strong>${bountyBadge}</td>
                <td>${p.mainRole || '-'}</td>
                <td>${tierText}</td>
                <td class="${lpClass}">${lpText} LP</td>
                <td>${bonusText}</td>
                <td class="text-right"><strong>${p.totalScore} pts</strong></td>
            </tr>
        `;
    }).join('');
}

async function loadDuoPairs() {
    const week = document.getElementById('weekInput').value || 1;
    const res = await fetch(`${API}/duo/${week}`);
    const pairs = await res.json();
    const grid = document.getElementById('duoGrid');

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
                    <span>EQUIPO ${idx + 1}</span>
                    <span>SEMANA ${pair.weekNumber}</span>
                </div>
                <div class="team-body">
                    <div class="member-row">
                        <span class="member-name">${p1 ? p1.riotId : 'N/A'}</span>
                        <span class="member-role">${p1 && p1.mainRole ? p1.mainRole.toUpperCase() : '-'}</span>
                    </div>
                    <div class="member-row">
                        <span class="member-name">${p2 ? p2.riotId : 'Juega solo (rotación)'}</span>
                        <span class="member-role">${p2 && p2.mainRole ? p2.mainRole.toUpperCase() : 'SOLO'}</span>
                    </div>
                </div>
                <div class="team-footer">
                    <span>LP combinados</span>
                    <strong class="${combinedClass}">${combinedText} LP</strong>
                </div>
            </div>
        `;
    }).join('');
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
    btn.textContent = 'Sincronizando...';
    await fetch(`${API}/sync`, { method: 'POST' });
    btn.textContent = '⟳ Sincronizar';
    loadLeaderboard();
    loadDuoPairs();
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
        loadLeaderboard();
    } else {
        alert('Error al agregar el jugador (verifica que el Riot ID no esté repetido).');
    }
});

loadLeaderboard();
loadDuoPairs();