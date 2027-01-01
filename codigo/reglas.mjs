// Reglas: de oleaje + viento a "piscina" / "movido" / "no-ir" por sitio.
// Los valores marcados SUPUESTO están sin calibrar; se ajustan con observaciones reales.
export const SITIOS = {
  anakena: { nombre: 'Anakena', lat: -27.07, lon: -109.32, mira: 335, abre: [30, 85, 0.1] }, // bahía angosta: entra el oleaje del noroeste al norte (Surf-Forecast da noroeste como mejor dirección); el del este casi no entra (video del 1-ene-2027). Ángulos SUPUESTO
  // Vinapu está pegado a Rano Kau, así que la sombra es más ancha y fuerte que en Vaihu. SUPUESTO.
  vinapu:  { nombre: 'Vinapu', lat: -27.20, lon: -109.40, mira: 165, sombra: { centro: 238, ancho: 50, factor: 0.35 } },
  // Bahía pesquera junto al ahu de Vaihu: se usa el mar de enfrente, igual que antes para Vaihu.
  hangatee:{ nombre: 'Vaihu', lat: -27.20, lon: -109.37, mira: 170,
    sombra: { centro: 240, ancho: 35, factor: 0.5 } }, // Rano Kau frena el oleaje del suroeste (buzos de la caleta); factor SUPUESTO
  hangaroa:{ nombre: 'Caleta de Hanga Roa', lat: -27.15, lon: -109.44, mira: 280, afuera: true }, // costa oeste; se nada por fuera del motu Hava, mar abierto
  // Frente al último moai al norte de Tahai. Los modelos no lo distinguen de la caleta: mismo punto de mar, otra orientación (SUPUESTO).
  hangakioe:{ nombre: "Último moai", lat: -27.15, lon: -109.44, mira: 290, afuera: true },
};
import { CLIMA } from './clima.mjs';
// Cada sitio se compara con su propio año: % del año con menos ola que ahora. Así se corrige que un modelo calcule siempre más alto.
// SUPUESTO, elegido para que haya algún sitio posible ~85% de los días (lo habitual según quien conoce los sitios).
// La caleta es más exigente: el 29-dic-2026 la salida era imposible con percentil 32 (modelos entre 8 y 64). El 31-dic-2026 a las 14:30, con 35 a 40 y oleaje del noroeste,
// entrar era difícil pero no imposible, y adentro estaba relativamente tranquilo: por eso "movido" llega hasta 40.
export const CORTES = { vinapu: [25, 45, 65], hangatee: [25, 45, 65], hangaroa: [10, 17, 40], hangakioe: [10, 17, 40], anakena: [25, 45, 65] }, OLAS = [40, 80, 93];
export function percentil(modelo, sitio, ola) {
  const q = CLIMA[modelo][sitio]; if (ola <= q[0]) return 0; if (ola >= q[20]) return 100;
  let i = 0; while (ola >= q[i + 1]) i++;
  return 5 * (i + (ola - q[i]) / (q[i + 1] - q[i]));
}
// Niveles: "bueno" es algo de movimiento, pero vale la pena ir (se prefiere aprovechar el día aunque no sea piscina).
export const NIVELES = ['piscina', 'bueno', 'movido', 'no-ir'];
// Error del promedio de los modelos, medido con un año de datos frente a ERA5 (puntos de percentil al cuadrado): fijo + parte por desacuerdo entre modelos + parte por días de anticipación.
export const ERROR = { vinapu: [60, 1.04], hangatee: [30, 0.95], hangaroa: [43, 0.7], hangakioe: [44, 0.77], anakena: [234, 0.65] }, POR_DIA = [0, 5, 13, 23, 40, 60, 90];
// Los modelos de viento se equivocan unos 6 km/h contra lo medido en el aeropuerto (15 días de diciembre de 2026), aunque coincidan entre ellos.
// El promedio de modelos aplana los días grandes: estirarlo 1,2 veces sube de 45 a 69% los días enormes avisados a 3 días (un año contra ERA5).
export const ESTIRA = 1.2;
export const ERROR_VIENTO = [-6, 0, 6];
const Z = [-1.5932, -0.9674, -0.5895, -0.2822, 0, 0.2822, 0.5895, 0.9674, 1.5932]; // nueve casos igual de probables
export const UMBRAL = { chica: 0.6, vientoAlgo: 12, vientoMovido: 20, vientoNoIr: 35, vientoFuerte: 45 }; // SUPUESTO
const difAng = (a, b) => Math.abs(((a - b + 540) % 360) - 180);

// Fracción de la altura que llega: total hasta 60° del frente, cae hasta 0.15 a 130° (la ola rodea la isla).
// Una bahía puede ser más angosta: abre = [ángulo con entrada total, ángulo donde casi no entra, lo que queda].
export function exposicion(dirDesde, mira, [a, b, m] = [60, 130, 0.15]) {
  const d = difAng(dirDesde, mira);
  if (d <= a) return 1;
  if (d >= b) return m;
  return m + (1 - m) * (0.5 + 0.5 * Math.cos(Math.PI * (d - a) / (b - a)));
}
// Exposición del sitio, contando la sombra de un volcán: máxima en su centro, nula en los bordes.
export function llega(dir, s) {
  let e = exposicion(dir, s.mira, s.abre);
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
// Con oleaje del norte: la caleta y su costa, nunca buenas (buzos), pero no siempre imposibles (visto el 31-dic-2026); Anakena, movida; la costa sur queda al otro lado de la isla: puede estar turbia, pero se puede nadar (SUPUESTO).
const pisoNorte = s => !s.afuera && llega(0, s) < 0.5 ? 1 : 2;
const base4 = (sitio, pct) => { const c = CORTES[sitio]; return pct < c[0] ? 0 : pct < c[1] ? 1 : pct < c[2] ? 2 : 3; };
// Lo peor que puede dejar el viento, sin mirar la ola.
export function piso(s, viento) {
  if (!viento) return { nivel: 0, aleja: false };
  const c = viento.kmh * Math.cos(difAng(viento.dir, s.mira) * Math.PI / 180), aleja = !!s.afuera && -c >= UMBRAL.vientoMovido;
  const nivel = c >= UMBRAL.vientoNoIr || viento.kmh >= UMBRAL.vientoFuerte ? 3 : c >= UMBRAL.vientoMovido || aleja ? 2 : c >= UMBRAL.vientoAlgo ? 1 : 0;
  return { nivel, aleja };
}
// Una ola chica no molesta para snorkel aunque sea grande para ese sitio: bajo 0,5 m no cuenta y desde 0,7 m cuenta entera.
const suave = ola => Math.max(0, Math.min(1, (ola - 0.5) / 0.2));
// Junta todos los modelos de ola y de viento: recorre cada caso posible y cuenta en cuántos el mar queda en cada nivel.
// olas: [{ola, pct, turbia}] uno por modelo; vientos: [{kmh, dir}]; dia: días que faltan.
export function combinar(sitio, olas, vientos, dia) {
  const s = SITIOS[sitio], p = olas.map(r => r.pct * suave(r.ola)), n = p.length, mo = olas.reduce((a, r) => a + r.pct, 0) / n, m = p.reduce((a, b) => a + b, 0) / n, v = p.reduce((a, b) => a + (b - m) ** 2, 0) / n;
  const [fijo, des] = ERROR[sitio], e = Math.sqrt(fijo + des * v + POR_DIA[Math.max(0, Math.min(6, dia))]), pn = olas.filter(r => r.turbia).length / n;
  const vs = vientos.length ? vientos.flatMap(w => ERROR_VIENTO.map(d => piso(s, { kmh: Math.max(0, w.kmh + d), dir: w.dir }).nivel)) : [0], cu = [0, 0, 0, 0], ol = [0, 0, 0, 0];
  for (const z of Z) {
    const q = Math.max(0, Math.min(100, m + e * z)), b = base4(sitio, q);
    const g = 50 + ESTIRA * (mo - 50) + e * z;
    ol[g < OLAS[0] ? 0 : g < OLAS[1] ? 1 : g < OLAS[2] ? 2 : 3] += 1 / Z.length;
    for (const w of vs) { const k = 1 / (Z.length * vs.length); cu[Math.max(b, w)] += k * (1 - pn); cu[Math.max(b, w, pisoNorte(s))] += k * pn; }
  }
  const centro = a => { let t = 0; for (let i = 0; i < 3; i++) { t += a[i]; if (t > 0.5 + 1e-9) return i; } return 3; }; // empate: el más cauto
  return { nivel: centro(cu), piscina: cu[0], buena: cu[0] + cu[1], pct: mo, olas: centro(ol), grandes: ol[2] + ol[3] };
}
// viento: {kmh, dir} o null si no hay dato (se informa, no se inventa).
export function evaluar(sitio, trenes, viento, modelo = 'meteofrance_wave') {
  const s = SITIOS[sitio];
  if (!trenes.some(x => x.h != null)) return { estado: 'sin-datos', ola: null, vientoDisponible: !!viento };
  const ola = olaEnSitio(trenes, s, viento), norte = oleajeNorte(trenes);
  const pct = percentil(modelo, sitio, ola), base = base4(sitio, ola < UMBRAL.chica ? 0 : pct), pv = piso(s, viento), aleja = pv.aleja;
  const nivel = Math.max(base, pv.nivel, norte ? pisoNorte(s) : 0);
  return { estado: NIVELES[nivel], ola, pct, turbia: norte, vientoAleja: aleja,
    // Caleta: sale nadando desde la orilla junto al motu Hava; si la ola rompe ahí, no hay salida aunque afuera esté bien.
    // Observado: imposible con ola calculada de 1.8 m (29-dic-2026). Límites SUPUESTO.
    salida: s.afuera ? ['tranquila', 'con cuidado', 'con cuidado', 'imposible'][base] : undefined, energia: energiaEnSitio(trenes, s), vientoDisponible: !!viento,
    // En Anakena, mientras más grandes las olas, mejor: es aparte del estado para snorkel.
    olas: sitio === 'anakena' ? nivelOlas(pct) : undefined };
}
// kJ por metro de cresta y longitud de onda (rho*g*H^2/8 * 1.56*T^2). Reproduce los valores que publica Surf-Forecast.
export const energia = (h, t) => 1.96 * h * h * t * t;
export const energiaEnSitio = (trenes, s) => trenes.reduce((a, { h, dir, t }) =>
  h > 0 && t > 0 && dir != null ? a + energia(h * llega(dir, s), t) : a, 0);
// Cara de la ola en Anakena: 0 limpia, 1 algo picada, 2 picada, según el viento que entra desde el mar. SUPUESTO.
export const cara = (s, v) => { const c = v.kmh * Math.cos(difAng(v.dir, s.mira) * Math.PI / 180); return c >= 18 || v.kmh >= 40 ? 2 : c >= 8 || (v.kmh >= 20 && c > -10) ? 1 : 0; };
export const nivelOlas = pct => pct < OLAS[0] ? 'sin-olas' : pct < OLAS[1] ? 'chicas' : pct < OLAS[2] ? 'buenas' : 'enormes'; // SUPUESTO
// Sensación del agua para nadar sin traje. Cortes para friolentos: 1 °C más que la primera versión.
export const sensacionAgua = c => c == null ? 'sin-datos' : c >= 25 ? 'calentita' : c >= 23 ? 'agradable' : c >= 21 ? 'fresca' : 'fría';
