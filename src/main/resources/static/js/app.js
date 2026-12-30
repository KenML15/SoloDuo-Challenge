const API = '/api';
let chartSnapshots = [];
let cachedMatches = [];
let challengeRules = { minimumWeeklyGames: 10, missionWeeklyWins: 8, maximumDailyGames: 5 };
let lastBoardSignature = null;
const drawSignatures = new Map();
let noticeTimer;
let countdownTimer;

function showLiveNotice(message) {
    const notice = document.getElementById('liveNotice');
    notice.textContent = message;
    notice.hidden = false;
    clearTimeout(noticeTimer);
    noticeTimer = setTimeout(() => { notice.hidden = true; }, 8000);
}

function escapeHtml(value) {
    return String(value ?? '')
        .replaceAll('&', '&amp;')
        .replaceAll('<', '&lt;')
        .replaceAll('>', '&gt;')
        .replaceAll('"', '&quot;')
        .replaceAll("'", '&#039;');
}

async function getJson(url) {
    const response = await fetch(url);
    if (!response.ok) throw new Error(`Request failed: ${response.status}`);
    return response.json();
}

const tabTitles = {
    soloq: 'Clasificación Solo/Duo',
    equipos: 'Equipos / Parejas DuoQ',
    historial: 'Historial de partidas',
    perfiles: 'Perfiles de participantes',
    grafica: 'Evolución de LP',
    reglas: 'Reglas del reto'
};

document.querySelectorAll('.nav-tab').forEach(button => {
    button.addEventListener('click', () => {
        const target = button.dataset.tab;
        document.querySelectorAll('.nav-tab').forEach(tab => tab.classList.toggle('active', tab === button));
        document.querySelectorAll('.tab-content').forEach(section => {
            section.classList.toggle('active', section.id === `tab-${target}`);
        });
        document.getElementById('pageTitle').textContent = tabTitles[target];
        if (target === 'grafica') loadLpChart();
        if (target === 'historial') loadMatchHistory();
        if (target === 'perfiles') loadProfile();
    });
});

async function loadStatus() {
    const notice = document.getElementById('statusNotice');
    try {
        const status = await getJson(`${API}/challenge/status`);
        challengeRules = status;
        updateCountdown(status);
        document.getElementById('statusWeek').textContent = status.currentWeek
            ? `SEMANA ${status.currentWeek}`
            : 'SEMANA ACTUAL';
        document.getElementById('headerGames').textContent = `${status.minimumWeeklyGames} partidas mín.`;
        document.getElementById('headerSync').textContent = status.lastSyncDate
            ? `Actualizado ${status.lastSyncDate}`
            : 'Aún sin sincronizar';
        document.getElementById('weekInput').value = status.currentWeek || 1;
        document.getElementById('ruleStart').textContent = status.startDate || 'Por anunciar';
        document.getElementById('ruleDuration').textContent = `${status.durationWeeks} semanas`;
        document.getElementById('rulePrize').textContent = status.prize || 'Por definir';
        document.getElementById('bountyRule').textContent = `${status.bountyBonusPoints} puntos`;
        document.getElementById('weeklyRule').textContent =
            `Gana ${status.missionWeeklyWins} partidas SoloQ válidas en la semana para obtener 15 puntos acumulables.`;
        document.getElementById('dailyRule').textContent =
            `Solo las primeras ${status.maximumDailyGames} partidas SoloQ de cada día cuentan para el mínimo de ${status.minimumWeeklyGames} partidas semanales. Las posteriores quedan registradas como excedidas. Zona horaria: ${status.timeZone}.`;
        document.getElementById('dateRule').textContent = status.startDateConfigured
            ? `Semana ${status.currentWeek || 1}: ${status.weekStart} – ${status.weekEnd}. Periodo: ${status.startDate} – ${status.endDate}.`
            : 'La fecha de inicio aún no está configurada por el organizador; no se importan partidas ni se calculan puntos.';

        notice.classList.toggle('warning', !status.startDateConfigured || status.finished);
        notice.textContent = status.finished
            ? 'El periodo del reto ha terminado.'
            : status.startDateConfigured
                ? `Del ${status.weekStart} al ${status.weekEnd} · Premio: ${status.prize || 'Por definir'}`
                : 'Fechas oficiales pendientes de configuración del organizador.';
    } catch {
        notice.textContent = 'No se pudo consultar el estado del reto.';
        notice.classList.add('warning');
    }
}

function updateCountdown(status) {
    clearInterval(countdownTimer);
    const output = document.getElementById('countdown');
    const startsAt = status.startsAt ? Date.parse(status.startsAt) : NaN;
    const endsAt = status.endsAt ? Date.parse(status.endsAt) : NaN;
    if (!Number.isFinite(startsAt)) {
        output.textContent = 'Cuenta regresiva disponible cuando se anuncie el inicio.';
        return;
    }

    const render = () => {
        const now = Date.now();
        if (status.finished || now >= endsAt) {
            output.textContent = 'El reto ha terminado.';
            clearInterval(countdownTimer);
            return;
        }
        const target = now < startsAt ? startsAt : endsAt;
        const seconds = Math.max(0, Math.floor((target - now) / 1000));
        const days = Math.floor(seconds / 86400);
        const hours = Math.floor((seconds % 86400) / 3600);
        const minutes = Math.floor((seconds % 3600) / 60);
        const remainder = seconds % 60;
        const prefix = now < startsAt ? 'Empieza en' : 'Termina en';
        output.textContent = `${prefix} ${days}d ${hours}h ${minutes}m ${remainder}s`;
    };
    render();
    countdownTimer = setInterval(render, 1000);
}

async function loadLeaderboard() {
    const tbody = document.getElementById('leaderboardBody');
    tbody.innerHTML = '<tr><td colspan="10" class="table-loading">Cargando clasificación...</td></tr>';
    try {
        const rows = await getJson(`${API}/challenge/leaderboard`);
        const boardSignature = JSON.stringify(rows.map(row =>
            [row.id, row.totalScore, row.netLpGain, row.weeklyGames, row.weeklyWins,
                row.streakBonus, row.missionBonus, row.bountyBonus]));
        if (lastBoardSignature !== null && boardSignature !== lastBoardSignature) {
            showLiveNotice('La clasificación o la actividad semanal se ha actualizado.');
        }
        lastBoardSignature = boardSignature;
        document.getElementById('statPlayers').textContent = rows.length;
        document.getElementById('statLeader').textContent = rows[0]?.riotId ?? '—';
        document.getElementById('statScore').textContent = rows.length ? `${rows[0].netLpGain} LP` : '0 LP';
        const profileFilter = document.getElementById('profileFilter');
        const selectedProfileId = profileFilter.value;
        profileFilter.innerHTML = '<option value="">Selecciona un participante</option>' +
            rows.map(player => `<option value="${player.id}">${escapeHtml(player.riotId)}</option>`).join('');
        if (rows.some(player => String(player.id) === selectedProfileId)) profileFilter.value = selectedProfileId;

        if (!rows.length) {
            tbody.innerHTML = '<tr><td colspan="10" class="empty">Aún no hay participantes registrados.</td></tr>';
            return;
        }

        tbody.innerHTML = rows.map((player, index) => {
            const position = index + 1;
            const positionClass = position <= 3 ? `pos-${position}` : '';
            const lpClass = player.netLpGain >= 0 ? 'lp-pos' : 'lp-neg';
            const lpValue = player.netLpGain >= 0 ? `+${player.netLpGain}` : player.netLpGain;
            const tier = player.tier
                ? `${escapeHtml(player.tier)} ${escapeHtml(player.rank || '')}<br><span class="muted">${player.currentLp} LP actual</span>`
                : 'Sin sincronizar';
            const bounty = player.bountyTarget ? '<span class="badge-bounty">OBJETIVO</span>' : '';
            const bonus = player.bountyBonus > 0 ? `<span class="lp-pos">+${player.bountyBonus}</span>` : '<span class="muted">—</span>';
            const progress = Math.min(100, Math.round((player.weeklyWins / challengeRules.missionWeeklyWins) * 100));
            const progressClass = player.weeklyMissionComplete ? 'complete' : 'pending';
            const progressLabel = player.weeklyMissionComplete ? 'Misión completa' : 'En progreso';
            const initials = escapeHtml((player.riotId || '?').charAt(0).toUpperCase());

            return `
                <tr>
                    <td class="col-pos"><span class="pos-badge ${positionClass}">${position}</span></td>
                    <td><div class="player-cell"><span class="player-avatar">${initials}<img src="${API}/players/${player.id}/avatar" alt="" onerror="this.remove()"></span><div><button class="player-history-link" type="button" data-profile-player="${player.id}">${escapeHtml(player.riotId)}</button>${bounty}</div></div></td>
                    <td><span class="role-chip">${escapeHtml(player.mainRole || '-').toUpperCase()}</span></td>
                    <td>${tier}</td>
                    <td class="${lpClass}">${lpValue} LP</td>
                    <td>${bonus}</td>
                    <td>${player.missionBonus ? `<span class="lp-pos">+${player.missionBonus} pts</span>` : '<span class="muted">—</span>'}</td>
                    <td>${player.streakBonus ? `<span class="lp-pos">+${player.streakBonus} pts</span>` : '<span class="muted">—</span>'}</td>
                    <td><div class="weekly-progress ${progressClass}"><span>${player.weeklyWins}/${challengeRules.missionWeeklyWins} victorias</span><div class="progress-track"><i style="width:${progress}%"></i></div><span class="weekly-status">${progressLabel} · ${player.weeklyGames}/${challengeRules.minimumWeeklyGames} partidas mín.</span></div></td>
                    <td class="text-right score-cell">${player.totalScore} pts</td>
                </tr>`;
        }).join('');

        tbody.querySelectorAll('[data-profile-player]').forEach(button => {
            button.addEventListener('click', () => {
                document.getElementById('profileFilter').value = button.dataset.profilePlayer;
                document.querySelector('[data-tab="perfiles"]').click();
            });
        });
    } catch {
        tbody.innerHTML = '<tr><td colspan="10" class="empty">No se pudo cargar la clasificación.</td></tr>';
    }
}

async function loadDuoPairs() {
    const week = document.getElementById('weekInput').value || 1;
    const grid = document.getElementById('duoGrid');
    grid.innerHTML = '<p class="empty">Cargando parejas...</p>';
    try {
        const pairs = await getJson(`${API}/challenge/duo/${week}`);
        if (!pairs.length) {
            if (drawSignatures.has(String(week)) && drawSignatures.get(String(week))) {
                showLiveNotice(`Se ha publicado un sorteo para la semana ${week}.`);
            }
            drawSignatures.set(String(week), '');
            grid.innerHTML = '<p class="empty">Todavía no se ha publicado el sorteo de esta semana.</p>';
            document.getElementById('drawStatus').textContent = 'El sorteo se publica cuando lo realiza el organizador.';
            return;
        }
        const audit = pairs[0];
        const drawSignature = audit.drawId || `legacy-${pairs.length}`;
        const previousSignature = drawSignatures.get(String(week));
        if (previousSignature !== undefined && previousSignature !== drawSignature) {
            showLiveNotice(`Se ha publicado el sorteo para la semana ${week}.`);
        }
        drawSignatures.set(String(week), drawSignature);
        document.getElementById('drawStatus').textContent = audit.drawnAt
            ? `Sorteado ${audit.drawnAt} · Resultado cerrado`
            : 'Sorteo histórico · fecha no disponible';
        grid.innerHTML = pairs.map((pair, index) => {
            const player1 = pair.player1;
            const player2 = pair.player2;
            const lpClass = pair.combinedLpGain >= 0 ? 'lp-pos' : 'lp-neg';
            const lpText = pair.combinedLpGain >= 0 ? `+${pair.combinedLpGain}` : pair.combinedLpGain;
            return `
                <article class="team-card">
                    <div class="team-banner"><strong>EQUIPO ${String(index + 1).padStart(2, '0')}</strong><span>SEMANA ${pair.weekNumber}</span></div>
                    <div class="team-body">
                        <div class="member-row"><span class="member-name">${escapeHtml(player1?.riotId || '—')}</span><span class="member-role">${escapeHtml(player1?.mainRole || '-').toUpperCase()}</span></div>
                        <div class="member-row"><span class="member-name">${player2 ? escapeHtml(player2.riotId) : 'Juega solo (rotación)'}</span><span class="member-role">${player2?.mainRole ? escapeHtml(player2.mainRole).toUpperCase() : 'SOLO'}</span></div>
                    </div>
                    <div class="team-footer"><span>LP combinados esta semana</span><strong class="${lpClass}">${lpText} LP</strong></div>
                    <div class="draw-audit">ID de sorteo: ${escapeHtml(pair.drawId || 'histórico')}<br>Semilla pública: ${escapeHtml(pair.drawSeed ?? 'no disponible')} · ${escapeHtml(pair.drawnBy || 'organizador')}</div>
                </article>`;
        }).join('');
    } catch {
        grid.innerHTML = '<p class="empty">No se pudieron cargar las parejas.</p>';
    }
}

function renderMatchHistory() {
    const filter = document.getElementById('matchFilter').value;
    const matches = cachedMatches.filter(match => !filter || match.riotId === filter);
    const body = document.getElementById('matchHistoryBody');
    if (!matches.length) {
        body.innerHTML = '<tr><td colspan="6" class="empty">No hay partidas para mostrar.</td></tr>';
        return;
    }
    body.innerHTML = matches.map(match => `
        <tr>
            <td>${escapeHtml(String(match.playedAt || '').replace('T', ' '))}</td>
            <td>${escapeHtml(match.riotId)}</td>
            <td>${escapeHtml(match.champion || '—')}</td>
            <td class="${match.victory ? 'result-win' : 'result-loss'}">${match.victory ? 'Victoria' : 'Derrota'}</td>
            <td>${match.kills}/${match.deaths}/${match.assists}</td>
            <td>${match.countsForPoints ? '<span class="lp-pos">Cuenta</span>' : '<span class="match-excluded">Excede límite diario</span>'}</td>
        </tr>`).join('');
}

async function loadMatchHistory() {
    const body = document.getElementById('matchHistoryBody');
    body.innerHTML = '<tr><td colspan="6" class="table-loading">Cargando historial...</td></tr>';
    try {
        cachedMatches = await getJson(`${API}/matches`);
        const participants = [...new Set(cachedMatches.map(match => match.riotId))].sort();
        const select = document.getElementById('matchFilter');
        const selected = select.value;
        select.innerHTML = '<option value="">Todos los participantes</option>' +
            participants.map(name => `<option value="${escapeHtml(name)}">${escapeHtml(name)}</option>`).join('');
        if (participants.includes(selected)) select.value = selected;
        renderMatchHistory();
    } catch {
        body.innerHTML = '<tr><td colspan="6" class="empty">No se pudo cargar el historial de partidas.</td></tr>';
    }
}

async function loadProfile() {
    const playerId = document.getElementById('profileFilter').value;
    const content = document.getElementById('profileContent');
    if (!playerId) {
        content.innerHTML = '<p class="empty">Selecciona un participante en la clasificación.</p>';
        return;
    }
    content.innerHTML = '<p class="empty">Cargando perfil...</p>';
    try {
        const profile = await getJson(`${API}/players/${encodeURIComponent(playerId)}/profile`);
        const achievements = profile.achievements.length
            ? profile.achievements.map(achievement => `
                <article class="achievement-card">
                    <strong>${escapeHtml(achievement.title)}</strong>
                    <span>${escapeHtml(achievement.description)}</span>
                </article>`).join('')
            : '<p class="empty">Todavía no hay logros desbloqueados.</p>';
        const champions = profile.champions.length
            ? profile.champions.map(champion => `
                <tr><td>${escapeHtml(champion.champion)}</td><td>${champion.games}</td>
                    <td>${champion.wins}</td><td>${champion.winRate}%</td></tr>`).join('')
            : '<tr><td colspan="4" class="empty">Sin partidas registradas.</td></tr>';
        const recentMatches = profile.recentMatches.length
            ? profile.recentMatches.map(match => `
                <tr>
                    <td>${escapeHtml(String(match.playedAt || '').replace('T', ' '))}</td>
                    <td>${escapeHtml(match.champion || '—')}</td>
                    <td class="${match.victory ? 'result-win' : 'result-loss'}">${match.victory ? 'Victoria' : 'Derrota'}</td>
                    <td>${match.kills}/${match.deaths}/${match.assists}</td>
                </tr>`).join('')
            : '<tr><td colspan="4" class="empty">Aún no hay partidas del reto.</td></tr>';
        content.innerHTML = `
            <div class="profile-heading">
                <div><span class="eyebrow">${escapeHtml(profile.mainRole || 'PARTICIPANTE')}</span>
                    <h2>${escapeHtml(profile.riotId)}</h2>
                    <p class="muted">${escapeHtml(profile.tier || 'Sin rango')} ${escapeHtml(profile.rank || '')} · ${profile.currentLp} LP</p></div>
                <div class="profile-metrics">
                    <span><strong>${profile.matches}</strong> partidas</span>
                    <span><strong>${profile.wins}–${profile.losses}</strong> victorias/derrotas</span>
                    <span><strong>${Number(profile.kda).toFixed(2)}</strong> KDA</span>
                    <span><strong>${profile.bestWinStreak}</strong> mejor racha</span>
                </div>
            </div>
            <h3>Logros</h3><div class="achievements-grid">${achievements}</div>
            <h3>Campeones más usados</h3>
            <div class="table-wrap"><table><thead><tr><th>Campeón</th><th>Partidas</th><th>Victorias</th><th>Win rate</th></tr></thead>
                <tbody>${champions}</tbody></table></div>
            <h3>Últimas partidas</h3>
            <div class="table-wrap"><table><thead><tr><th>Fecha</th><th>Campeón</th><th>Resultado</th><th>K / D / A</th></tr></thead>
                <tbody>${recentMatches}</tbody></table></div>`;
    } catch {
        content.innerHTML = '<p class="empty">No se pudo cargar el perfil.</p>';
    }
}

async function loadLpChart() {
    const canvas = document.getElementById('lpChart');
    try {
        chartSnapshots = await getJson(`${API}/challenge/lp-history`);
        drawLpChart(canvas);
    } catch {
        canvas.insertAdjacentHTML('afterend', '<p class="empty">No se pudo cargar el historial de LP.</p>');
    }
}

function drawLpChart(canvas) {
    const context = canvas.getContext('2d');
    const bounds = canvas.getBoundingClientRect();
    if (!context || bounds.width === 0) return;
    const scale = window.devicePixelRatio || 1;
    canvas.width = Math.floor(bounds.width * scale);
    canvas.height = Math.floor(bounds.height * scale);
    context.setTransform(scale, 0, 0, scale, 0, 0);

    const width = bounds.width;
    const height = bounds.height;
    const dates = [...new Set(chartSnapshots.map(snapshot => snapshot.snapshotDate))];
    if (!dates.length) {
        context.fillStyle = '#aaa4bb';
        context.textAlign = 'center';
        context.font = '13px sans-serif';
        context.fillText('Aún no hay historial de LP.', width / 2, height / 2);
        return;
    }

    const byPlayer = {};
    chartSnapshots.forEach(snapshot => {
        if (!byPlayer[snapshot.riotId]) byPlayer[snapshot.riotId] = {};
        byPlayer[snapshot.riotId][snapshot.snapshotDate] = snapshot.netLpGain;
    });
    const palette = ['#f4cf62', '#54bfc3', '#d84c83', '#62c68f', '#a78bfa', '#fb923c', '#60a5fa', '#f472b6'];
    const values = Object.values(byPlayer).flatMap(points => Object.values(points));
    let minValue = Math.min(0, ...values);
    let maxValue = Math.max(0, ...values);
    if (minValue === maxValue) { minValue -= 10; maxValue += 10; }
    const plot = { left: 52, right: width - 18, top: 44, bottom: height - 38 };
    const plotWidth = plot.right - plot.left;
    const plotHeight = plot.bottom - plot.top;
    const x = index => plot.left + (dates.length === 1 ? plotWidth / 2 : index * plotWidth / (dates.length - 1));
    const y = value => plot.bottom - (value - minValue) / (maxValue - minValue) * plotHeight;

    context.clearRect(0, 0, width, height);
    context.font = '10px sans-serif';
    context.textBaseline = 'middle';
    context.textAlign = 'right';
    for (let tick = 0; tick <= 4; tick += 1) {
        const value = minValue + (maxValue - minValue) * tick / 4;
        const tickY = y(value);
        context.strokeStyle = 'rgba(255,255,255,0.08)';
        context.beginPath();
        context.moveTo(plot.left, tickY);
        context.lineTo(plot.right, tickY);
        context.stroke();
        context.fillStyle = '#aaa4bb';
        context.fillText(Math.round(value).toString(), plot.left - 8, tickY);
    }

    const playerNames = Object.keys(byPlayer);
    context.textAlign = 'left';
    context.textBaseline = 'top';
    playerNames.forEach((name, index) => {
        const legendX = plot.left + index * Math.max(95, Math.min(150, (plotWidth - 10) / Math.max(1, playerNames.length)));
        context.fillStyle = palette[index % palette.length];
        context.fillRect(legendX, 10, 12, 3);
        context.fillStyle = '#d4cfdf';
        context.fillText(name, legendX + 17, 5, 125);
    });

    context.textAlign = 'center';
    context.textBaseline = 'top';
    const labelStep = Math.max(1, Math.ceil(dates.length / 6));
    dates.forEach((date, index) => {
        if (index % labelStep !== 0 && index !== dates.length - 1) return;
        context.fillStyle = '#aaa4bb';
        context.fillText(date.slice(5), x(index), plot.bottom + 10);
    });

    playerNames.forEach((name, playerIndex) => {
        const points = byPlayer[name];
        context.strokeStyle = palette[playerIndex % palette.length];
        context.lineWidth = 2;
        context.beginPath();
        let started = false;
        dates.forEach((date, index) => {
            if (points[date] === undefined) return;
            if (!started) {
                context.moveTo(x(index), y(points[date]));
                started = true;
            } else {
                context.lineTo(x(index), y(points[date]));
            }
        });
        context.stroke();
    });
}

window.addEventListener('resize', () => {
    if (chartSnapshots.length) drawLpChart(document.getElementById('lpChart'));
});

document.getElementById('loadDuoBtn').addEventListener('click', loadDuoPairs);
document.getElementById('weekInput').addEventListener('change', loadDuoPairs);
document.getElementById('matchFilter').addEventListener('change', renderMatchHistory);
document.getElementById('profileFilter').addEventListener('change', loadProfile);

async function refreshPublicData() {
    await loadStatus();
    await Promise.all([loadLeaderboard(), loadDuoPairs()]);
}

refreshPublicData();
setInterval(refreshPublicData, 120000);
