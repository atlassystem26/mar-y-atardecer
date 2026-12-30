// Reglas: de oleaje + viento a "piscina" / "movido" / "no-ir" por sitio.
// Los valores marcados SUPUESTO están sin calibrar; se ajustan con observaciones reales.
export const SITIOS = {
  anakena: { nombre: 'Anakena', lat: -27.07, lon: -109.32, mira: 0 },      // costa norte (SUPUESTO: orientación aprox.)
  // Vinapu está pegado a Rano Kau, así que la sombra es más ancha y fuerte que en Vaihu. SUPUESTO.
  vinapu:  { nombre: 'Vinapu', lat: -27.20, lon: -109.40, mira: 165, sombra: { centro: 238, ancho: 50, factor: 0.35 } },
  // Bahía pesquera junto al ahu de Vaihu: se usa el mar de enfrente, igual que antes para Vaihu.
  hangatee:{ nombre: "Hanga Te'e", lat: -27.20, lon: -109.37, mira: 170,
    sombra: { centro: 240, ancho: 35, factor: 0.5 } }, // Rano Kau frena el oleaje del suroeste (buzos de la caleta); factor SUPUESTO
  hangaroa:{ nombre: 'Caleta de Hanga Roa', lat: -27.15, lon: -109.44, mira: 280, afuera: true }, // costa oeste; se nada por fuera del motu Hava, mar abierto
  // Frente al último moai al norte de Tahai. Los modelos no lo distinguen de la caleta: mismo punto de mar, otra orientación (SUPUESTO).
  hangakioe:{ nombre: "Hanga Kio'e", lat: -27.15, lon: -109.44, mira: 290, afuera: true },
};
import { CLIMA } from './clima.mjs';
// Cada sitio se compara con su propio año: % del año con menos ola que ahora. Así se corrige que un modelo calcule siempre más alto.
// SUPUESTO, elegido para que haya algún sitio posible ~85% de los días (lo habitual según quien conoce los sitios).
// La caleta es más exigente: el 29-dic-2026 la salida era imposible con percentiles 8 a 54 (mediana 29).
export const CORTES = { vinapu: [25, 65], hangatee: [25, 65], hangaroa: [10, 25], hangakioe: [10, 25], anakena: [25, 65] }, OLAS = [25, 60, 85];
export function percentil(modelo, sitio, ola) {
  const q = CLIMA[modelo][sitio]; if (ola <= q[0]) return 0; if (ola >= q[20]) return 100;
  let i = 0; while (ola >= q[i + 1]) i++;
  return 5 * (i + (ola - q[i]) / (q[i + 1] - q[i]));
}
export const UMBRAL = { chica: 0.6, vientoMovido: 20, vientoNoIr: 35, vientoFuerte: 45 }; // SUPUESTO
const difAng = (a, b) => Math.abs(((a - b + 540) % 360) - 180);

// Fracción de la altura que llega: total hasta 60° del frente, cae hasta 0.15 a 130° (la ola rodea la isla).
export function exposicion(dirDesde, mira) {
  const d = difAng(dirDesde, mira);
  if (d <= 60) return 1;
  if (d >= 130) return 0.15;
  return 0.15 + 0.85 * (0.5 + 0.5 * Math.cos(Math.PI * (d - 60) / 70));
}
// Exposición del sitio, contando la sombra de un volcán: máxima en su centro, nula en los bordes.
export function llega(dir, s) {
  let e = exposicion(dir, s.mira);
  if (s.sombra) {
    const d = difAng(dir, s.sombra.centro);
    if (d < s.sombra.ancho) e *= 1 - (1 - s.sombra.factor) * Math.cos(Math.PI / 2 * d / s.sombra.ancho);
  }
  return e;
}
// Oleaje del norte: agua turbia y olas impredecibles (buzos de la caleta, 29-dic-2026). Límites SUPUESTO.
export const oleajeNorte = trenes => trenes.some(({ h, dir, t }) => h >= 0.5 && t >= 8 && dir != null && difAng(dir, 0) <= 45);
// Viento contra la ola la levanta (buzos de la caleta). Aumento de 15% SUPUESTO.
const levanta = (dir, viento) => viento && viento.kmh >= 15 && difAng(dir, viento.dir) >= 120 ? 1.15 : 1;
// Altura al romper (Komar y Gaughan): a igual altura, un período más largo da una ola más grande.
export const rompiente = (h, t) => 0.39 * Math.pow(9.81, 0.2) * Math.pow(t * h * h, 0.4);

// trenes: [{h, dir, t}]. Se combinan por energía.
export function olaEnSitio(trenes, s, viento) {
  let e = 0;
  for (const { h, dir, t } of trenes) {
    if (!(h > 0) || dir == null || !(t > 0)) continue;
    e += rompiente(h * llega(dir, s) * levanta(dir, viento), t) ** 2;
  }
  return Math.sqrt(e);
}
// viento: {kmh, dir} o null si no hay dato (se informa, no se inventa).
export function evaluar(sitio, trenes, viento, modelo = 'meteofrance_wave') {
  const s = SITIOS[sitio];
  if (!trenes.some(x => x.h != null)) return { estado: 'sin-datos', ola: null, vientoDisponible: !!viento };
  const ola = olaEnSitio(trenes, s, viento), norte = oleajeNorte(trenes);
  const pct = percentil(modelo, sitio, ola), [a, b] = CORTES[sitio], base = ola < UMBRAL.chica || pct < a ? 0 : pct < b ? 1 : 2;
  let nivel = base;
  let aleja = false;
  if (norte) nivel = s.afuera ? 2 : Math.max(nivel, 1);
  if (viento) {
    const haciaCosta = viento.kmh * Math.max(0, Math.cos(difAng(viento.dir, s.mira) * Math.PI / 180));
    if (haciaCosta >= UMBRAL.vientoNoIr || viento.kmh >= UMBRAL.vientoFuerte) nivel = 2;
    else if (haciaCosta >= UMBRAL.vientoMovido) nivel = Math.max(nivel, 1);
    // Nadando afuera, el viento desde tierra aplana el agua pero aleja de la costa. Límite SUPUESTO.
    if (s.afuera && viento.kmh * -Math.cos(difAng(viento.dir, s.mira) * Math.PI / 180) >= UMBRAL.vientoMovido) { aleja = true; nivel = Math.max(nivel, 1); }
  }
  return { estado: ['piscina', 'movido', 'no-ir'][nivel], ola, pct, turbia: norte, vientoAleja: aleja,
    // Caleta: sale nadando desde la orilla junto al motu Hava; si la ola rompe ahí, no hay salida aunque afuera esté bien.
    // Observado: imposible con ola calculada de 1.8 m (29-dic-2026). Límites SUPUESTO.
    salida: s.afuera ? ['tranquila', 'con cuidado', 'imposible'][base] : undefined, energia: energiaEnSitio(trenes, s), vientoDisponible: !!viento,
    // En Anakena, mientras más grandes las olas, mejor: es aparte del estado para snorkel.
    olas: sitio === 'anakena' ? nivelOlas(pct) : undefined };
}
// kJ por metro de cresta y longitud de onda (rho*g*H^2/8 * 1.56*T^2). Reproduce los valores que publica Surf-Forecast.
export const energia = (h, t) => 1.96 * h * h * t * t;
export const energiaEnSitio = (trenes, s) => trenes.reduce((a, { h, dir, t }) =>
  h > 0 && t > 0 && dir != null ? a + energia(h * llega(dir, s), t) : a, 0);
export const nivelOlas = pct => pct < OLAS[0] ? 'sin-olas' : pct < OLAS[1] ? 'chicas' : pct < OLAS[2] ? 'buenas' : 'enormes'; // SUPUESTO
// Sensación del agua para nadar sin traje. Cortes para friolentos: 1 °C más que la primera versión.
export const sensacionAgua = c => c == null ? 'sin-datos' : c >= 25 ? 'calentita' : c >= 23 ? 'agradable' : c >= 21 ? 'fresca' : 'fría';
