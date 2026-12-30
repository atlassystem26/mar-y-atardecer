import test from 'node:test'; import assert from 'node:assert/strict';
import { sensacionAgua, SITIOS, llega, evaluar, exposicion, energia } from './reglas.mjs';
const sur = [{ h: 1.5, dir: 190, t: 11 }];
test('oleaje del sur: Vaihu malo, Anakena protegida', () => {
  assert.equal(evaluar('vaihu', sur, null).estado, 'no-ir');
  assert.equal(evaluar('anakena', sur, null).estado, 'piscina'); });
test('oleaje del norte invierte el resultado', () => {
  const n = [{ h: 1.5, dir: 350, t: 13 }];
  assert.equal(evaluar('anakena', n, null).estado, 'no-ir');
  assert.equal(evaluar('vaihu', n, null).estado, 'movido'); }); // norte: turbio en todos
test('viento hacia la costa empeora; desde tierra no', () => {
  assert.equal(evaluar('anakena', sur, { kmh: 25, dir: 0 }).estado, 'movido');
  assert.equal(evaluar('anakena', sur, { kmh: 25, dir: 180 }).estado, 'piscina'); });
test('viento que agita sin ola no cuenta como olas entretenidas', () =>
  assert.equal(evaluar('anakena', sur, { kmh: 25, dir: 0 }).olas, 'sin-olas'));
test('sin datos no inventa', () => assert.equal(evaluar('anakena', [{ h: null }], null).estado, 'sin-datos'));
test('ángulos cruzan 0/360', () => assert.equal(exposicion(350, 0), exposicion(10, 0)));
test('en Anakena, más ola es mejor para nadar', () => {
  assert.equal(evaluar('anakena', [{ h: 2.2, dir: 0, t: 14 }], null).olas, 'enormes');
  assert.equal(evaluar('vaihu', sur, null).olas, undefined); });
test('energía coincide con Surf-Forecast (Anakena, 8 al 13 dic) dentro de 15% (sus alturas vienen redondeadas)', () => {
  for (const [h, t, kj] of [[2.3,14,2185],[1.3,15,714],[1.0,18,628],[2.0,17,2274],[1.0,20,753],[1.6,16,1140],[2.1,15,1932]])
    assert.ok(Math.abs(energia(h, t) / kj - 1) < 0.15, `${h} ${t} ${energia(h, t)} vs ${kj}`); });
test('buzos: suroeste frenado por Rano Kau en Vaihu, no en la caleta', () => {
  assert.ok(llega(235, SITIOS.vaihu) < 0.6); assert.equal(llega(235, SITIOS.hangaroa), 1); });
test('buzos: sureste deja la caleta más tranquila que Vaihu', () => {
  const se = [{ h: 1.5, dir: 135, t: 10 }];
  assert.ok(evaluar('hangaroa', se, null).ola < evaluar('vaihu', se, null).ola / 2); });
test('buzos: del norte la caleta siempre es mala', () => {
  const r = evaluar('hangaroa', [{ h: 0.6, dir: 340, t: 14 }], null);
  assert.equal(r.estado, 'no-ir'); assert.ok(r.turbia); });
test('buzos: viento contra la ola la levanta', () => {
  const o = [{ h: 1, dir: 170, t: 10 }];
  assert.ok(evaluar('vaihu', o, { kmh: 18, dir: 350 }).ola > evaluar('vaihu', o, { kmh: 18, dir: 170 }).ola); });
test('caleta: el viento desde tierra avisa que aleja de la costa', () => {
  const calmo = [{ h: 0.3, dir: 280, t: 8 }];
  assert.equal(evaluar('hangaroa', calmo, { kmh: 28, dir: 100 }).vientoAleja, true);
  assert.equal(evaluar('hangaroa', calmo, { kmh: 28, dir: 100 }).estado, 'movido');
  assert.equal(evaluar('hangaroa', calmo, { kmh: 8, dir: 100 }).estado, 'piscina'); });
test('caleta como el 29-dic (1.8 m): salida imposible', () => {
  const r = evaluar('hangaroa', [{ h: 1.28, dir: 186, t: 6.85 }, { h: 0.86, dir: 215, t: 13.1 }], null);
  assert.equal(r.salida, 'imposible'); assert.equal(r.estado, 'no-ir'); });
test('sensación del agua', () => assert.deepEqual([25, 24.9, 22.9, 20.9, null].map(sensacionAgua), ['calentita', 'agradable', 'fresca', 'fría', 'sin-datos']));
