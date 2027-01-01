import test from 'node:test'; import assert from 'node:assert/strict';
import { cara, combinar, percentil, sensacionAgua, SITIOS, llega, evaluar, exposicion, energia } from './reglas.mjs';
const sur = [{ h: 2.2, dir: 190, t: 12 }], chica = [{ h: 1, dir: 190, t: 10 }];
test('oleaje del sur: Vaihu malo, Anakena protegida', () => {
  assert.equal(evaluar('hangatee', sur, null).estado, 'no-ir');
  assert.equal(evaluar('anakena', chica, null).estado, 'piscina'); });
test('oleaje del norte invierte el resultado', () => {
  const n = [{ h: 1.5, dir: 350, t: 13 }];
  assert.equal(evaluar('anakena', n, null).estado, 'no-ir');
  assert.equal(evaluar('hangatee', n, null).estado, 'bueno'); }); // norte: turbio en todos
test('viento hacia la costa empeora; desde tierra no', () => {
  assert.equal(evaluar('anakena', chica, { kmh: 25, dir: 0 }).estado, 'movido');
  assert.equal(evaluar('anakena', chica, { kmh: 25, dir: 180 }).estado, 'piscina'); });
test('viento que agita sin ola no cuenta como olas entretenidas', () =>
  assert.equal(evaluar('anakena', [{ h: 1, dir: 190, t: 10 }], { kmh: 25, dir: 0 }).olas, 'sin-olas'));
test('sin datos no inventa', () => assert.equal(evaluar('anakena', [{ h: null }], null).estado, 'sin-datos'));
test('ángulos cruzan 0/360', () => assert.equal(exposicion(350, 0), exposicion(10, 0)));
test('en Anakena, más ola es mejor para nadar', () => {
  assert.equal(evaluar('anakena', [{ h: 2.2, dir: 0, t: 14 }], null).olas, 'enormes');
  assert.equal(evaluar('hangatee', sur, null).olas, undefined); });
test('energía coincide con Surf-Forecast (Anakena, 8 al 13 dic) dentro de 15% (sus alturas vienen redondeadas)', () => {
  for (const [h, t, kj] of [[2.3,14,2185],[1.3,15,714],[1.0,18,628],[2.0,17,2274],[1.0,20,753],[1.6,16,1140],[2.1,15,1932]])
    assert.ok(Math.abs(energia(h, t) / kj - 1) < 0.15, `${h} ${t} ${energia(h, t)} vs ${kj}`); });
test('buzos: suroeste frenado por Rano Kau en Vaihu, no en la caleta', () => {
  assert.ok(llega(235, SITIOS.hangatee) < 0.6); assert.equal(llega(235, SITIOS.hangaroa), 1); });
test('buzos: sureste deja la caleta más tranquila que Vaihu', () => {
  const se = [{ h: 1.5, dir: 135, t: 10 }];
  assert.ok(evaluar('hangaroa', se, null).ola < evaluar('hangatee', se, null).ola / 2); });
test('buzos: del norte la caleta nunca es buena', () => {
  const r = evaluar('hangaroa', [{ h: 0.6, dir: 340, t: 14 }], null);
  assert.equal(r.estado, 'movido'); assert.ok(r.turbia); });
test('buzos: viento contra la ola la levanta', () => {
  const o = [{ h: 1, dir: 170, t: 10 }];
  assert.ok(evaluar('hangatee', o, { kmh: 18, dir: 350 }).ola > evaluar('hangatee', o, { kmh: 18, dir: 170 }).ola); });
test('caleta: el viento desde tierra avisa que aleja de la costa', () => {
  const calmo = [{ h: 0.3, dir: 280, t: 8 }];
  assert.equal(evaluar('hangaroa', calmo, { kmh: 28, dir: 100 }).vientoAleja, true);
  assert.equal(evaluar('hangaroa', calmo, { kmh: 28, dir: 100 }).estado, 'movido');
  assert.equal(evaluar('hangaroa', calmo, { kmh: 8, dir: 100 }).estado, 'piscina'); });
test('caleta: el 29-dic y el 31-dic de 2026 salen difíciles, no buenas', () => {
  const o = (p, tu) => p.map((x, i) => ({ ola: 2.4, pct: x, turbia: !!tu[i] }));
  const a = combinar('hangaroa', o([19, 8, 38, 64], []), [{ kmh: 17, dir: 110 }], 0), b = combinar('hangaroa', o([29, 30, 31, 51], [1, 1, 0, 1]), [{ kmh: 13, dir: 70 }], 0);
  assert.equal(a.nivel, 2); assert.equal(b.nivel, 2); assert.ok(b.buena < 0.5);
  assert.equal(combinar('hangaroa', o([70, 70, 75, 80], []), [{ kmh: 13, dir: 70 }], 0).nivel, 3); });
test('sensación del agua', () => assert.deepEqual([25, 24.9, 22.9, 20.9, null].map(sensacionAgua), ['calentita', 'agradable', 'fresca', 'fría', 'sin-datos']));
test('percentil: extremos, medio y sesgo entre modelos', () => {
  assert.equal(percentil('meteofrance_wave', 'hangatee', 0), 0); assert.equal(percentil('meteofrance_wave', 'hangatee', 99), 100);
  assert.equal(percentil('meteofrance_wave', 'hangatee', 2.25), 50);
  assert.ok(percentil('meteofrance_wave', 'anakena', 1.2) > percentil('ncep_gfswave025', 'anakena', 1.2) + 25); });
test("Último moai: mismo mar que la caleta, igual de exigente y nunca buena con oleaje del norte", () => {
  assert.equal(evaluar('hangakioe', [{ h: 0.6, dir: 340, t: 14 }], null).estado, 'movido');
  assert.equal(evaluar('hangakioe', [{ h: 0.3, dir: 280, t: 8 }], { kmh: 28, dir: 110 }).vientoAleja, true); });
const olas = ps => ps.map(pct => ({ ola: 2, pct, turbia: false })), calma = [{ kmh: 5, dir: 0 }];
test('combinar: de acuerdo y tranquilo da probabilidad alta; más lejos o en desacuerdo, menos', () => {
  const a = combinar('vinapu', olas([32, 33, 30, 31]), calma, 0), b = combinar('vinapu', olas([32, 33, 30, 31]), calma, 6), c = combinar('vinapu', olas([5, 10, 60, 30]), calma, 0);
  assert.ok(a.buena > 0.95 && b.buena < a.buena && c.buena < a.buena); });
test('combinar: viento en que solo la mitad de los modelos es malo', () => {
  const r = combinar('vinapu', olas([5, 5, 5, 5]), [{ kmh: 5, dir: 0 }, { kmh: 40, dir: 165 }], 0); assert.ok(Math.abs(r.buena - 0.5) < 1e-9); assert.equal(r.nivel, 2); });
test('cara: viento del norte pica la ola de Anakena, del sur la deja limpia', () => { const c = (kmh, dir) => cara(SITIOS.anakena, { kmh, dir }); assert.deepEqual([c(20, 335), c(10, 0), c(20, 155), c(5, 0), c(45, 180), c(25, 75)], [2, 1, 0, 0, 2, 1]); });
test('combinar: oleaje del norte nunca es bueno en la caleta', () => assert.equal(combinar('hangaroa', olas([1, 1, 1, 1]).map(x => ({ ...x, turbia: true })), calma, 0).buena, 0));
test('Anakena: olas grandes con probabilidad', () => assert.ok(combinar('anakena', olas([95, 96, 97, 95]), calma, 1).grandes > 0.95));
// 1-ene-2027, 14:00: un video muestra olas chicas; la 0.12 daba 'enormes' con 100% porque contaba entero el oleaje del este.
test('Anakena: el oleaje del este casi no entra, el del noroeste sí', () => {
  assert.ok(llega(78, SITIOS.anakena) < 0.15); assert.ok(llega(45, SITIOS.anakena) < 0.5); assert.equal(llega(318, SITIOS.anakena), 1);
  const dia = [['meteofrance_wave', [{ h: 1.12, dir: 45, t: 8.85 }, { h: 0.84, dir: 74, t: 7.6 }, { h: 0.6, dir: 66, t: 3.05 }]], ['ncep_gfswave025', [{ h: 1.62, dir: 78, t: 7.45 }, { h: 1.22, dir: 324, t: 15.05 }, { h: 0.66, dir: 223, t: 13.05 }, { h: 0.42, dir: 19, t: 10.45 }]], ['ecmwf_wam', [{ h: 2.18, dir: 40, t: 9.6 }]], ['dwd_gwam', [{ h: 1.1, dir: 78, t: 4.25 }, { h: 2.26, dir: 9, t: 11.15 }]]];
  const c = combinar('anakena', dia.map(([m, tr]) => evaluar('anakena', tr, null, m)), [{ kmh: 18, dir: 95 }], 0); assert.ok(c.olas < 3); assert.ok(c.grandes < 0.8); });
