// Zeichnet das Diagramm der Statistik-Seite (UC31) mit Chart.js. Aufgerufen wird es von StatistikDiagrammAnsicht.java.
// Die Farben kommen aus den CSS-Variablen des Designs "Schlosspark" (styles.css), nicht von hier.
import {
    Chart, BarController, LineController, BarElement, LineElement, PointElement,
    CategoryScale, LinearScale, Tooltip, Filler
} from 'chart.js';

Chart.register(BarController, LineController, BarElement, LineElement, PointElement,
    CategoryScale, LinearScale, Tooltip, Filler);

// Liest eine CSS-Farbe so aus, wie der Browser sie berechnet (auch bei color-mix, oklch usw.).
function farbe(ausdruck) {
    const probe = document.createElement('span');
    probe.style.color = ausdruck;
    document.body.appendChild(probe);
    const wert = getComputedStyle(probe).color;
    probe.remove();
    return wert;
}

function zahlenformat(einheit) {
    switch (einheit) {
        case 'EURO':
            return wert => wert.toLocaleString('de-DE', {style: 'currency', currency: 'EUR'});
        case 'PROZENT':
            return wert => wert.toLocaleString('de-DE', {maximumFractionDigits: 1}) + ' %';
        default:
            return wert => wert.toLocaleString('de-DE', {maximumFractionDigits: 0});
    }
}

// canvas: das Zeichenfeld. art: "bar" oder "line". beschriftungen: durch Zeilenumbruch getrennt.
// werte: durch Komma getrennte Zahlen.
window.sparrenhofDiagramm = (canvas, art, einheit, titel, beschriftungen, werte) => {
    Chart.getChart(canvas)?.destroy();

    const gruen = farbe('var(--aura-accent-color, #2f4a35)');
    const gold = farbe('var(--sparrenhof-gold, #a88860)');
    const text = farbe('var(--vaadin-text-color-secondary, #666666)');
    const linie = farbe('var(--sparrenhof-linie, #ddd3bd)');
    const dunkel = farbe('var(--sparrenhof-gruen-dunkel, #1f3326)');
    const hell = farbe('var(--sparrenhof-karte, #fffdf8)');
    const flaeche = farbe('color-mix(in srgb, var(--aura-accent-color, #2f4a35) 14%, transparent)');
    const format = zahlenformat(einheit);
    const istLinie = art === 'line';

    new Chart(canvas, {
        type: istLinie ? 'line' : 'bar',
        data: {
            labels: beschriftungen.split('\n'),
            datasets: [{
                label: titel,
                data: werte.split(',').map(Number),
                backgroundColor: istLinie ? flaeche : gruen,
                hoverBackgroundColor: gold,
                borderColor: gruen,
                borderWidth: istLinie ? 2.5 : 0,
                fill: istLinie,
                tension: 0.3,
                pointRadius: 4,
                pointHoverRadius: 7,
                pointBackgroundColor: hell,
                pointBorderColor: gruen,
                pointHoverBorderColor: gold,
                pointBorderWidth: 2.5,
                maxBarThickness: 56
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            animation: {duration: 500},
            interaction: {mode: 'index', intersect: false},
            plugins: {
                legend: {display: false},
                tooltip: {
                    backgroundColor: dunkel,
                    titleColor: '#ffffffcc',
                    bodyColor: '#ffffff',
                    bodyFont: {size: 15, weight: 'bold'},
                    padding: 12,
                    cornerRadius: 0,
                    displayColors: false,
                    callbacks: {label: kontext => format(kontext.parsed.y)}
                }
            },
            scales: {
                x: {grid: {display: false}, ticks: {color: text, maxRotation: 45, autoSkip: true}},
                y: {
                    beginAtZero: true,
                    grid: {color: linie},
                    border: {display: false},
                    ticks: {color: text, callback: wert => format(wert)}
                }
            }
        }
    });
};
