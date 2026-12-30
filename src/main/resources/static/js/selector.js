(() => {
    // Cambie la segunda dirección por la real de su servicio de prueba
    const OFICIAL = 'https://soloduo-challenge.onrender.com';
    const PRUEBA = 'https://soloduo-challenge-1.onrender.com';

    const params = new URLSearchParams(location.search);
    const enPrueba = location.origin === PRUEBA;
    if (params.has('ver')) sessionStorage.setItem('torneo', '1');

    const tarjeta = (url, clase, etiqueta, nombre, texto) => `
        <a class="sel-card ${clase}" href="${url}/?ver=1">
            <span class="sel-tag">${etiqueta}</span>
            <strong>${nombre}</strong>
            <span class="sel-text">${texto}</span>
            <span class="sel-btn">Entrar →</span>
        </a>`;

    const selector = document.createElement('div');
    selector.className = 'sel';
    selector.hidden = Boolean(sessionStorage.getItem('torneo'));
    selector.innerHTML = `
        <div class="sel-box">
            <img class="sel-logo" src="img/logo.jpg" alt="Cachi Challenge">
            <h2>Elija su torneo</h2>
            <div class="sel-grid">
                ${tarjeta(OFICIAL, 'sel-oficial', 'Febrero 2027', 'Torneo Solo Q-Challenge Oficial', 'La competencia de verdad.')}
                ${tarjeta(PRUEBA, 'sel-prueba', 'En curso', 'Copa de Prueba', 'El ensayo antes del torneo.')}
            </div>
        </div>`;
    document.body.appendChild(selector);

    const cambiar = document.createElement('button');
    cambiar.type = 'button';
    cambiar.className = 'sel-switch';
    cambiar.textContent = (enPrueba ? 'Copa de Prueba' : 'Torneo Oficial') + ' · Cambiar';
    cambiar.addEventListener('click', () => { selector.hidden = false; });
    document.body.appendChild(cambiar);
})();