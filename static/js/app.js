document.addEventListener('DOMContentLoaded', () => {
    // DOM Elements
    const textInput = document.getElementById('text-input');
    const scanBtn = document.getElementById('scan-btn');
    const clearBtn = document.getElementById('clear-btn');
    const suggestionBtns = document.querySelectorAll('.tag-btn');
    
    // Tracks
    const dfaTrack = document.getElementById('dfa-track');
    const llmTrack = document.getElementById('llm-track');
    const dfaStatus = document.getElementById('dfa-status');
    const llmStatus = document.getElementById('llm-status');
    const dfaTime = document.getElementById('dfa-time');
    const llmTime = document.getElementById('llm-time');
    const llmThreadLabel = document.getElementById('llm-thread-label');
    
    // Results
    const tokenCount = document.getElementById('token-count');
    const tokensTable = document.getElementById('tokens-table').querySelector('tbody');
    
    // History
    const historyList = document.getElementById('history-list');
    
    let history = JSON.parse(localStorage.getItem('compiler_history') || '[]');
    updateHistoryUI();

    // Event Listeners
    scanBtn.addEventListener('click', executeCompile);
    clearBtn.addEventListener('click', clearAll);
    
    // Suggestions
    suggestionBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            textInput.value = btn.getAttribute('data-text');
            textInput.focus();
        });
    });

    // Main Compile Function
    async function executeCompile() {
        const text = textInput.value.trim();
        if (!text) {
            alert('Por favor ingrese código fuente para analizar.');
            return;
        }

        // Reset UI States
        setTracksScanning();
        clearTable();
        
        const startTime = performance.now();

        try {
            const response = await fetch('/api/scan', {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json'
                },
                body: JSON.stringify({ text })
            });

            const data = await response.json();
            const elapsedMs = performance.now() - startTime;

            if (data.error) {
                setTracksError(data.message);
                showErrorMessage(data.message);
                renderTokens(data.tokens || []);
                renderAnalysis(data);
                return;
            }

            // Success Execution
            setTracksSuccess(data, elapsedMs);
            renderTokens(data.tokens);
            renderAnalysis(data);
            
            // Add to History
            addToHistory(text, data.tiempo_segundos, data.tokens.length);

        } catch (error) {
            setTracksError(error.message);
            showErrorMessage(`Error de conexión con el servidor Flask: ${error.message}`);
        }
    }

    function setTracksScanning() {
        scanBtn.disabled = true;
        scanBtn.innerHTML = '<i class="fa-solid fa-spinner fa-spin"></i> Compilando...';
        
        // DFA starts and finishes immediately (simulate sub-millisecond thread execution)
        dfaTrack.className = 'flow-track active';
        dfaStatus.textContent = 'Analizando...';
        dfaTime.textContent = 'Procesando en Hilo Principal...';
        
        setTimeout(() => {
            dfaTrack.className = 'flow-track success';
            dfaStatus.innerHTML = '<i class="fa-solid fa-circle-check"></i> Completado';
            dfaTime.textContent = '< 1 ms (hilo principal)';
        }, 120);

        // LLM tracks stays active during execution
        llmTrack.className = 'flow-track active';
        llmStatus.textContent = 'Clasificando en Ollama...';
        llmTime.textContent = 'Ejecutando en hilos concurrentes...';
        llmThreadLabel.textContent = 'Hilos: ThreadPoolExecutor';
    }

    function setTracksSuccess(data, elapsedMs) {
        scanBtn.disabled = false;
        scanBtn.innerHTML = '<i class="fa-solid fa-play"></i> Ejecutar Compilación';
        
        // LLM Track finishes successfully
        llmTrack.className = 'flow-track success';
        llmStatus.innerHTML = '<i class="fa-solid fa-circle-check"></i> Completado';
        
        // Extract thread names used by LLM Strategy
        const llmThreads = [...new Set(data.tokens
            .filter(t => t.hilo_emisor.startsWith('hilo-llm'))
            .map(t => t.hilo_emisor))];
        
        if (llmThreads.length > 0) {
            llmThreadLabel.textContent = `Hilos: ${llmThreads.join(', ')}`;
        } else {
            llmThreadLabel.textContent = 'Hilos: Ninguno (sin lenguaje natural)';
        }
        
        llmTime.textContent = `${data.tiempo_segundos.toFixed(4)} segundos`;
    }

    function setTracksError(message) {
        scanBtn.disabled = false;
        scanBtn.innerHTML = '<i class="fa-solid fa-play"></i> Ejecutar Compilación';
        
        dfaTrack.className = 'flow-track';
        dfaStatus.textContent = 'Cancelado';
        dfaTime.textContent = '-';
        
        llmTrack.className = 'flow-track';
        llmStatus.textContent = 'Error';
        llmTime.textContent = '-';
    }

    function clearTable() {
        tokensTable.innerHTML = '';
        tokenCount.textContent = '0 Tokens';
    }

    function clearAll() {
        textInput.value = '';
        clearTable();
        
        dfaTrack.className = 'flow-track';
        dfaStatus.textContent = 'Esperando...';
        dfaTime.textContent = '-';
        
        llmTrack.className = 'flow-track';
        llmStatus.textContent = 'Esperando...';
        llmTime.textContent = '-';
        llmThreadLabel.textContent = 'Hilos: ThreadPoolExecutor';
        
        tokensTable.innerHTML = `
            <tr class="empty-state">
                <td colspan="3">
                    <div class="empty-message">
                        <i class="fa-solid fa-code"></i>
                        <p>Ingresa código fuente y presiona "Ejecutar Compilación" para ver los resultados.</p>
                    </div>
                </td>
            </tr>
        `;

        document.getElementById('ast-json').textContent = '{}';
        resetTimes();
    }

    function renderAnalysis(data) {
        const astJsonEl = document.getElementById('ast-json');
        if (data.ast && Object.keys(data.ast).length > 0) {
            astJsonEl.textContent = JSON.stringify(data.ast, null, 2);
        } else {
            astJsonEl.textContent = '{}';
        }

        if (data.tiempos) {
            document.getElementById('time-total').textContent = `${data.tiempos.total_ms.toLocaleString('es-ES')} ms`;
            document.getElementById('time-lexer').textContent = `${data.tiempos.lexer_ms.toLocaleString('es-ES')} ms`;
            document.getElementById('time-dfa').textContent = `${data.tiempos.dfa_ms.toLocaleString('es-ES')} ms`;
            document.getElementById('time-llm').textContent = `${data.tiempos.llm_ms.toLocaleString('es-ES')} ms`;
            document.getElementById('time-parser').textContent = `${data.tiempos.parser_ms.toLocaleString('es-ES')} ms`;
            document.getElementById('time-semantic').textContent = `${data.tiempos.semantic_ms.toLocaleString('es-ES')} ms`;
        } else {
            resetTimes();
        }
    }

    function resetTimes() {
        document.getElementById('time-total').textContent = '0.00 ms';
        document.getElementById('time-lexer').textContent = '0.00 ms';
        document.getElementById('time-dfa').textContent = '0.00 ms';
        document.getElementById('time-llm').textContent = '0.00 ms';
        document.getElementById('time-parser').textContent = '0.00 ms';
        document.getElementById('time-semantic').textContent = '0.00 ms';
    }

    function renderTokens(tokens) {
        clearTable();
        tokenCount.textContent = `${tokens.length} ${tokens.length === 1 ? 'Token' : 'Tokens'}`;
        
        if (tokens.length === 0) {
            tokensTable.innerHTML = `
                <tr class="empty-state">
                    <td colspan="3">
                        <div class="empty-message">
                            <i class="fa-solid fa-triangle-exclamation"></i>
                            <p>No se detectaron tokens en la entrada.</p>
                        </div>
                    </td>
                </tr>
            `;
            return;
        }

        tokens.forEach(token => {
            const row = document.createElement('tr');
            
            // Map token classes to styles
            let badgeClass = 'token-generic';
            if (token.tipo === 'VALOR') {
                badgeClass = 'token-VALOR'; // emerald
            } else if (token.tipo.startsWith('UNIDAD_ORIGEN_')) {
                badgeClass = 'token-UNIDAD_ORIGEN_C'; // indigo
            } else if (token.tipo.startsWith('UNIDAD_DESTINO_')) {
                badgeClass = 'token-UNIDAD_DESTINO_F'; // violet
            } else if (token.tipo.startsWith('ERROR_') || token.tipo === 'ERROR_LEXICO' || token.tipo === 'DESCONOCIDO') {
                badgeClass = 'token-ERROR_LLM'; // rose
            }
            
            // Thread Pill Styling
            const isMain = token.hilo_emisor === 'hilo-principal';
            const threadClass = isMain ? 'main-thread' : 'pool-thread';
            const threadIcon = isMain ? 'fa-solid fa-microchip' : 'fa-solid fa-diagram-project';

            row.innerHTML = `
                <td><span class="token-badge ${badgeClass}">${token.tipo}</span></td>
                <td><span class="lexeme-text">${escapeHtml(token.lexema)}</span></td>
                <td>
                    <span class="thread-pill ${threadClass}">
                        <i class="${threadIcon}"></i> ${escapeHtml(token.hilo_emisor)}
                    </span>
                </td>
            `;
            tokensTable.appendChild(row);
        });
    }

    function showErrorMessage(message) {
        tokensTable.innerHTML = `
            <tr class="empty-state">
                <td colspan="3">
                    <div class="empty-message text-rose" style="color: var(--accent-rose)">
                        <i class="fa-solid fa-circle-exclamation" style="opacity: 0.8"></i>
                        <p style="font-weight: 600">Error en el Proceso de Compilación</p>
                        <span style="font-size: 0.85rem; text-align: center; max-width: 80%">${escapeHtml(message)}</span>
                    </div>
                </td>
            </tr>
        `;
    }

    function escapeHtml(str) {
        return str
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;")
            .replace(/'/g, "&#039;");
    }

    // History log logic
    function addToHistory(text, seconds, count) {
        // Avoid duplicate consecutive entries
        if (history.length > 0 && history[0].text === text) return;
        
        history.unshift({ text, seconds, count, timestamp: new Date().toLocaleTimeString() });
        if (history.length > 5) history.pop();
        
        localStorage.setItem('compiler_history', JSON.stringify(history));
        updateHistoryUI();
    }

    function updateHistoryUI() {
        if (history.length === 0) {
            historyList.innerHTML = '<li class="empty-history">No hay ejecuciones recientes</li>';
            return;
        }

        historyList.innerHTML = '';
        history.forEach((item, index) => {
            const li = document.createElement('li');
            li.className = 'history-item';
            li.innerHTML = `
                <span class="history-text" title="${escapeHtml(item.text)}">${escapeHtml(item.text)}</span>
                <span class="history-meta">${item.seconds.toFixed(2)}s | ${item.count}T</span>
            `;
            li.addEventListener('click', () => {
                textInput.value = item.text;
                executeCompile();
            });
            historyList.appendChild(li);
        });
    }
});
