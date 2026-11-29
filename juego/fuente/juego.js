// Operación Lobo — juego 3D de guerra moderna en mundo abierto (Three.js)
import * as THREE from 'three';
import { GLTFLoader } from 'three/examples/jsm/loaders/GLTFLoader.js';
import * as SkeletonUtils from 'three/examples/jsm/utils/SkeletonUtils.js';
import { Sky } from 'three/examples/jsm/objects/Sky.js';
import { mergeGeometries } from 'three/examples/jsm/utils/BufferGeometryUtils.js';
import soldadoGLB from './recursos/soldado.glb';
import tConcreto from './recursos/concreto.jpg';
import tConcretoN from './recursos/concreto_n.jpg';
import tCalle from './recursos/calle.jpg';
import tAsfaltoN from './recursos/asfalto_n.jpg';
import tAcera from './recursos/acera.jpg';
import tAceraN from './recursos/acera_n.jpg';
import tTierra from './recursos/tierra.jpg';
import tFachada from './recursos/fachada.jpg';
import tFachadaN from './recursos/fachada_n.jpg';
import tFachadaL from './recursos/fachada_ladrillo.jpg';
import tFachadaLN from './recursos/fachada_ladrillo_n.jpg';
import tLadrilloN from './recursos/ladrillo_n.jpg';
import tTecho from './recursos/techo.jpg';
import tMadera from './recursos/madera.jpg';
import tSaco from './recursos/saco.jpg';
import tMetal from './recursos/metal.jpg';
import tHoyo from './recursos/hoyo.png';
import tArena from './recursos/arena.jpg';
import tArenaN from './recursos/arena_n.jpg';
import tAdobe from './recursos/adobe.jpg';
import tAdobeN from './recursos/adobe_n.jpg';
import tPasto from './recursos/pasto.jpg';
import tPastoN from './recursos/pasto_n.jpg';
import tLamina from './recursos/lamina.jpg';
import tLaminaN from './recursos/lamina_n.jpg';
import tMalla from './recursos/malla.png';
import tAguaN from './recursos/agua_n.jpg';
import tFollaje from './recursos/follaje.png';
import SND from './recursos/sonidos/indice.js';
import tMata from './recursos/mata.png';

/* ============================================================ utilidades */
const $ = s => document.querySelector(s);
const clamp = (v, a, b) => v < a ? a : v > b ? b : v;
const lerp = (a, b, t) => a + (b - a) * t;
const angDif = (a, b) => { let d = (b - a) % (Math.PI * 2); if (d > Math.PI) d -= Math.PI * 2; if (d < -Math.PI) d += Math.PI * 2; return d; };
function semilla(s) { return () => { s |= 0; s = s + 0x6D2B79F5 | 0; let t = Math.imul(s ^ s >>> 15, 1 | s); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; }; }
const R = semilla(20261209);               // el mapa sale igual siempre
const rr = (a, b) => a + (b - a) * R();
const Ralea = Math.random;
const raleaE = (a, b) => a + (b - a) * Ralea();
const leer = (k, d) => { try { return Object.assign(d, JSON.parse(localStorage.getItem(k) || "{}")); } catch (e) { return d; } };
const AJ = leer("lobo_aj", {cam: "3p", calidad: "media", sens: "1", dif: "1", sonido: "1", musica: "1", vib: "1", mapa: "ciudad", infinita: "1", sinRecarga: "1"});
const MAPAS = {ciudad: "Ciudad en ruinas", desierto: "Desierto", selva: "Selva", base: "Base militar"};
const MAPA_ID = MAPAS[AJ.mapa] ? AJ.mapa : "ciudad";
// ambiente de cada escenario
const AMB = {
  ciudad: {niebla: 0xb8ab94, dens: 0.0095, elev: 19, azi: 215, turb: 12, sol: 0xffd6a8, solI: 2.8, cieloH: 0xcfdbe6, sueloH: 0x4f4234, hemiI: 0.5},
  desierto: {niebla: 0xd8c39b, dens: 0.0105, elev: 38, azi: 200, turb: 16, sol: 0xfff0d8, solI: 3.2, cieloH: 0xe3e6e8, sueloH: 0x9a7a52, hemiI: 0.6},
  selva: {niebla: 0x8d9a86, dens: 0.019, elev: 48, azi: 160, turb: 7, sol: 0xfff1d0, solI: 2.2, cieloH: 0xc8d8c8, sueloH: 0x2f3b22, hemiI: 0.65},
  base: {niebla: 0xaeb4b8, dens: 0.0085, elev: 28, azi: 230, turb: 8, sol: 0xffe6c4, solI: 2.7, cieloH: 0xd6e0ea, sueloH: 0x55524c, hemiI: 0.55},
}[MAPA_ID];
const HORA = ["dia", "atardecer", "noche"].includes(AJ.hora) ? AJ.hora : "dia", LLUVIA = AJ.clima === "lluvia";
const HORAS = {dia: "Día", atardecer: "Atardecer", noche: "Noche"};
AMB.luzElev = AMB.elev; AMB.exp = 1.0;
if (HORA === "atardecer") Object.assign(AMB, {elev: 4, luzElev: 9, azi: 250, turb: 14, sol: 0xff8c42, solI: 2.4, cieloH: 0xe9a070, sueloH: 0x3a2a20, hemiI: 0.42, niebla: 0xc48a5a, dens: AMB.dens * 1.05, exp: 1.05});
if (HORA === "noche") Object.assign(AMB, {elev: -4, luzElev: 42, azi: 120, turb: 2, sol: 0x9fb4e0, solI: 0.42, cieloH: 0x34446a, sueloH: 0x0b0d12, hemiI: 0.32, niebla: 0x10161f, dens: AMB.dens * 1.25, exp: 1.25});
if (LLUVIA) Object.assign(AMB, {solI: AMB.solI * 0.4, hemiI: AMB.hemiI * 1.1, dens: AMB.dens * 1.7, turb: Math.max(AMB.turb, 18), niebla: HORA === "noche" ? 0x0e1218 : HORA === "atardecer" ? 0x7d6a5c : 0x8a8f94, cieloH: HORA === "noche" ? AMB.cieloH : 0x9aa3ab});
const PROG = leer("lobo_prog", {mision: 0, bajas: 0});
const guardarAJ = () => { try { localStorage.setItem("lobo_aj", JSON.stringify(AJ)); } catch (e) {} };
const PK = MAPA_ID === "ciudad" ? "mision" : "mision_" + MAPA_ID; PROG[PK] = PROG[PK] || 0;
const guardarPROG = () => { try { localStorage.setItem("lobo_prog", JSON.stringify(PROG)); } catch (e) {} };
const vibrar = ms => { if (AJ.vib !== "1") return; try { if (window.Android && Android.vibrar) Android.vibrar(ms); else if (navigator.vibrate) navigator.vibrate(ms); } catch (e) {} };
const ESMOVIL = matchMedia("(pointer:coarse)").matches || "ontouchstart" in window;

/* ============================================================ render */
const lienzo = $("#lienzo");
const CAL = {baja: {pr: 1.25, sombra: 0, sm: 512, aa: false}, media: {pr: 1.75, sombra: 1, sm: 1024, aa: true}, alta: {pr: 2.6, sombra: 1, sm: 2048, aa: true}}[AJ.calidad] || {pr: 1.75, sombra: 1, sm: 1024, aa: true};
const renderer = new THREE.WebGLRenderer({canvas: lienzo, antialias: CAL.aa, powerPreference: "high-performance"});
renderer.setPixelRatio(Math.min(devicePixelRatio || 1, CAL.pr));
renderer.outputColorSpace = THREE.SRGBColorSpace;
renderer.toneMapping = THREE.ACESFilmicToneMapping;
renderer.toneMappingExposure = AMB.exp;
renderer.shadowMap.enabled = !!CAL.sombra;
renderer.shadowMap.type = THREE.PCFSoftShadowMap;
renderer.autoClear = false;

const escena = new THREE.Scene();
const COLOR_NIEBLA = new THREE.Color(AMB.niebla);
escena.fog = new THREE.FogExp2(COLOR_NIEBLA, AMB.dens);
const camara = new THREE.PerspectiveCamera(70, 1, 0.05, 700);
escena.add(camara);
const escenaArma = new THREE.Scene();          // arma de 1ª persona (se dibuja encima, sin atravesar paredes)
const camArma = new THREE.PerspectiveCamera(62, 1, 0.01, 10);

function ajustarTam() {
  const w = innerWidth, h = innerHeight;
  renderer.setSize(w, h, false);
  camara.aspect = camArma.aspect = w / h; camara.updateProjectionMatrix(); camArma.updateProjectionMatrix();
}
addEventListener("resize", ajustarTam); ajustarTam();

// Cielo y luz del sol
const sol = new THREE.Vector3(), dirLuz = new THREE.Vector3();
{
  const cielo = new Sky(); cielo.scale.setScalar(4000);
  const u = cielo.material.uniforms;
  u.turbidity.value = AMB.turb; u.rayleigh.value = 2.2; u.mieCoefficient.value = 0.008; u.mieDirectionalG.value = 0.88;
  sol.setFromSphericalCoords(1, THREE.MathUtils.degToRad(90 - AMB.elev), THREE.MathUtils.degToRad(AMB.azi));
  u.sunPosition.value.copy(sol);
  dirLuz.setFromSphericalCoords(1, THREE.MathUtils.degToRad(90 - AMB.luzElev), THREE.MathUtils.degToRad(AMB.azi));
  escena.add(cielo);
  const pm = new THREE.PMREMGenerator(renderer);
  const ec = new THREE.Scene(); const c2 = new Sky(); c2.scale.setScalar(100); c2.material.uniforms.sunPosition.value.copy(sol);
  Object.assign(c2.material.uniforms.turbidity, {value: 9}); ec.add(c2);
  escena.environment = pm.fromScene(ec, 0.04).texture;
  escena.environmentIntensity = HORA === "noche" ? 0.25 : LLUVIA ? 0.4 : 0.55;
  escenaArma.environment = null;
}
const hemi = new THREE.HemisphereLight(AMB.cieloH, AMB.sueloH, AMB.hemiI); escena.add(hemi);
const luzSol = new THREE.DirectionalLight(AMB.sol, AMB.solI);
luzSol.castShadow = !!CAL.sombra;
luzSol.shadow.mapSize.set(CAL.sm, CAL.sm);
Object.assign(luzSol.shadow.camera, {left: -38, right: 38, top: 38, bottom: -38, near: 1, far: 240});
luzSol.shadow.bias = -0.0006; luzSol.shadow.normalBias = 0.04;
escena.add(luzSol, luzSol.target);
escenaArma.add(new THREE.HemisphereLight(0xdfe6ee, 0x4a3c2e, 1.1));
const luzArma = new THREE.DirectionalLight(0xffe0bd, 1.1); luzArma.position.set(1, 2, 1); escenaArma.add(luzArma);

/* ============================================================ texturas y materiales */
const cargadorT = new THREE.TextureLoader();
function tex(src, srgb = true) {
  const t = cargadorT.load(src);
  t.wrapS = t.wrapT = THREE.RepeatWrapping; t.anisotropy = Math.min(4, renderer.capabilities.getMaxAnisotropy());
  if (srgb) t.colorSpace = THREE.SRGBColorSpace;
  return t;
}
const T = {conc: tex(tConcreto), concN: tex(tConcretoN, false), calle: tex(tCalle), asfN: tex(tAsfaltoN, false), acera: tex(tAcera), aceraN: tex(tAceraN, false), tierra: tex(tTierra), fach: tex(tFachada), fachN: tex(tFachadaN, false), fachL: tex(tFachadaL), fachLN: tex(tFachadaLN, false), ladN: tex(tLadrilloN, false), techo: tex(tTecho), madera: tex(tMadera), saco: tex(tSaco), metal: tex(tMetal)};
Object.assign(T, {arena: tex(tArena), arenaN: tex(tArenaN, false), adobe: tex(tAdobe), adobeN: tex(tAdobeN, false), pasto: tex(tPasto), pastoN: tex(tPastoN, false), lamina: tex(tLamina), laminaN: tex(tLaminaN, false), malla: tex(tMalla), aguaN: tex(tAguaN, false), follaje: tex(tFollaje), mata: tex(tMata)});
const nrm = (t, k = 1) => ({normalMap: t, normalScale: new THREE.Vector2(k, k)});
const M = {
  suelo: new THREE.MeshStandardMaterial({map: T.tierra, roughness: 1, ...nrm(T.concN, 0.6)}),
  calle: new THREE.MeshStandardMaterial({map: T.calle, roughness: 0.88, ...nrm(T.asfN, 0.9)}),
  acera: new THREE.MeshStandardMaterial({map: T.acera, roughness: 0.92, ...nrm(T.aceraN, 1)}),
  fach: new THREE.MeshStandardMaterial({map: T.fach, roughness: 0.92, ...nrm(T.fachN, 1.4)}),
  fachL: new THREE.MeshStandardMaterial({map: T.fachL, roughness: 0.9, ...nrm(T.fachLN, 1.4)}),
  techo: new THREE.MeshStandardMaterial({map: T.techo, roughness: 1, ...nrm(T.concN, 0.8)}),
  conc: new THREE.MeshStandardMaterial({map: T.conc, roughness: 0.95, ...nrm(T.concN, 1)}),
  escombro: new THREE.MeshStandardMaterial({map: T.conc, roughness: 1, color: 0xa39a8c, flatShading: true}),
  quemado: new THREE.MeshStandardMaterial({map: T.metal, color: 0x4a4038, roughness: 0.85, metalness: 0.4}),
  oxido: new THREE.MeshStandardMaterial({map: T.metal, color: 0x7a4626, roughness: 0.85, metalness: 0.35}),
  vidrioRoto: new THREE.MeshStandardMaterial({color: 0x101112, roughness: 0.15, metalness: 0.4}),
  llanta: new THREE.MeshStandardMaterial({color: 0x161514, roughness: 0.95}),
  saco: new THREE.MeshStandardMaterial({map: T.saco, roughness: 1}),
  madera: new THREE.MeshStandardMaterial({map: T.madera, roughness: 0.85, color: 0x9c8a6a}),
  barril: new THREE.MeshStandardMaterial({map: T.metal, color: 0x4a5a3a, roughness: 0.6, metalness: 0.5}),
  poste: new THREE.MeshStandardMaterial({color: 0x55524c, roughness: 0.7, metalness: 0.6}),
  lona: new THREE.MeshStandardMaterial({color: 0x6d6a45, roughness: 1, side: THREE.DoubleSide}),
  toldo1: new THREE.MeshStandardMaterial({color: 0x8c3b2c, roughness: 1, side: THREE.DoubleSide}),
  toldo2: new THREE.MeshStandardMaterial({color: 0x2f5470, roughness: 1, side: THREE.DoubleSide}),
  toldo3: new THREE.MeshStandardMaterial({color: 0xa7782d, roughness: 1, side: THREE.DoubleSide}),
  verde: new THREE.MeshStandardMaterial({color: 0x3f4a2c, roughness: 0.6, metalness: 0.3}),
  hoja: new THREE.MeshStandardMaterial({color: 0x4b5a2a, roughness: 1, flatShading: true}),
  tronco: new THREE.MeshStandardMaterial({color: 0x4a3a2a, roughness: 1}),
  cornisa: new THREE.MeshStandardMaterial({map: T.conc, color: 0xc9c2b4, roughness: 0.9, ...nrm(T.concN, 0.7)}),
  aire: new THREE.MeshStandardMaterial({map: T.metal, color: 0xb9b6ad, roughness: 0.55, metalness: 0.5}),
  baranda: new THREE.MeshStandardMaterial({color: 0x2a2826, roughness: 0.6, metalness: 0.7}),
  charco: new THREE.MeshStandardMaterial({color: 0x1a1c1e, roughness: 0.04, metalness: 0.9, transparent: true, opacity: 0.85}),
  hollin: new THREE.MeshBasicMaterial({color: 0x000000, transparent: true, opacity: 0.55, depthWrite: false}),
  arena: new THREE.MeshStandardMaterial({map: T.arena, roughness: 1, ...nrm(T.arenaN, 0.8)}),
  adobe: new THREE.MeshStandardMaterial({map: T.adobe, roughness: 0.95, ...nrm(T.adobeN, 1.3)}),
  techoAdobe: new THREE.MeshStandardMaterial({map: T.arena, color: 0xc9b393, roughness: 1}),
  pasto: new THREE.MeshStandardMaterial({map: T.pasto, roughness: 1, ...nrm(T.pastoN, 0.9)}),
  barro: new THREE.MeshStandardMaterial({map: T.tierra, color: 0x8a7458, roughness: 0.75}),
  agua: new THREE.MeshStandardMaterial({color: 0x3c4a3a, roughness: 0.08, metalness: 0.5, transparent: true, opacity: 0.88, ...nrm(T.aguaN, 0.6)}),
  hojaS: new THREE.MeshStandardMaterial({map: T.follaje, alphaTest: 0.45, side: THREE.DoubleSide, roughness: 0.85, color: 0xc8d8b8}),
  hojaS2: new THREE.MeshStandardMaterial({map: T.follaje, alphaTest: 0.45, side: THREE.DoubleSide, roughness: 0.85, color: 0xe8f0c8}),
  mata: new THREE.MeshStandardMaterial({map: T.mata, alphaTest: 0.45, side: THREE.DoubleSide, roughness: 0.9}),
  camino: new THREE.MeshStandardMaterial({map: T.arena, color: 0xc4ab88, roughness: 1}),
  troncoS: new THREE.MeshStandardMaterial({map: T.madera, color: 0x5a4a38, roughness: 1}),
  palma: new THREE.MeshStandardMaterial({color: 0x56692e, roughness: 0.85, side: THREE.DoubleSide, flatShading: true}),
  roca: new THREE.MeshStandardMaterial({map: T.conc, color: 0x8b847a, roughness: 1, flatShading: true}),
  lamina: new THREE.MeshStandardMaterial({map: T.lamina, color: 0x9ea39a, roughness: 0.6, metalness: 0.45, ...nrm(T.laminaN, 1)}),
  laminaV: new THREE.MeshStandardMaterial({map: T.lamina, color: 0x6b7552, roughness: 0.6, metalness: 0.4, ...nrm(T.laminaN, 1)}),
  cont1: new THREE.MeshStandardMaterial({map: T.lamina, color: 0x9c3a2c, roughness: 0.6, metalness: 0.4, ...nrm(T.laminaN, 1)}),
  cont2: new THREE.MeshStandardMaterial({map: T.lamina, color: 0x2f5b86, roughness: 0.6, metalness: 0.4, ...nrm(T.laminaN, 1)}),
  cont3: new THREE.MeshStandardMaterial({map: T.lamina, color: 0x5f6e3a, roughness: 0.6, metalness: 0.4, ...nrm(T.laminaN, 1)}),
  cont4: new THREE.MeshStandardMaterial({map: T.lamina, color: 0xb07a2a, roughness: 0.6, metalness: 0.4, ...nrm(T.laminaN, 1)}),
  malla: new THREE.MeshStandardMaterial({map: T.malla, alphaTest: 0.5, side: THREE.DoubleSide, color: 0xb0b0b0, metalness: 0.6, roughness: 0.5}),
  tanque: new THREE.MeshStandardMaterial({map: T.metal, color: 0x5d6447, roughness: 0.7, metalness: 0.35}),
  oscuro: new THREE.MeshStandardMaterial({color: 0x0d0c0b, roughness: 1}),
  alambre: new THREE.MeshStandardMaterial({color: 0x6a6660, roughness: 0.5, metalness: 0.8}),
  crater: new THREE.MeshStandardMaterial({color: 0x1d1a17, roughness: 1, transparent: true, opacity: 0.8, depthWrite: false}),
};
for (const k of ["suelo", "calle", "acera", "fach", "fachL", "techo", "conc", "escombro", "saco", "madera", "cornisa"]) M[k].envMapIntensity = 0.55;

/* ============================================================ colisiones (cajas) */
const CAJAS = [];                 // {x0,x1,z0,z1,y0,y1,bajo}
const CEL = 16, MAPA = 240, REJ = new Map();
const celK = (i, j) => i * 1000 + j;
function agregarCaja(x0, x1, z0, z1, y1, y0 = 0) {
  if (x0 > x1) [x0, x1] = [x1, x0]; if (z0 > z1) [z0, z1] = [z1, z0];
  const c = {x0, x1, z0, z1, y0, y1, bajo: y1 < 1.3};
  CAJAS.push(c);
  for (let i = Math.floor(x0 / CEL); i <= Math.floor(x1 / CEL); i++)
    for (let j = Math.floor(z0 / CEL); j <= Math.floor(z1 / CEL); j++) { const k = celK(i, j); if (!REJ.has(k)) REJ.set(k, []); REJ.get(k).push(c); }
  return c;
}
function cajasCerca(x, z, r) {
  const out = new Set();
  for (let i = Math.floor((x - r) / CEL); i <= Math.floor((x + r) / CEL); i++)
    for (let j = Math.floor((z - r) / CEL); j <= Math.floor((z + r) / CEL); j++) { const l = REJ.get(celK(i, j)); if (l) for (const c of l) out.add(c); }
  return out;
}
// empuja un círculo fuera de las cajas; devuelve true si chocó
function chocar(p, r, alto = 1.7) {
  let golpe = false;
  for (const c of cajasCerca(p.x, p.z, r + 1)) {
    if (p.y > c.y1 - 0.05 || p.y + alto < c.y0) continue;
    const cx = clamp(p.x, c.x0, c.x1), cz = clamp(p.z, c.z0, c.z1);
    let dx = p.x - cx, dz = p.z - cz; const d2 = dx * dx + dz * dz;
    if (d2 >= r * r) continue;
    golpe = true;
    if (d2 > 1e-6) { const d = Math.sqrt(d2); p.x = cx + dx / d * r; p.z = cz + dz / d * r; }
    else { // centro adentro: salir por el lado más cercano
      const op = [[p.x - c.x0, -1, 0], [c.x1 - p.x, 1, 0], [p.z - c.z0, 0, -1], [c.z1 - p.z, 0, 1]].sort((a, b) => a[0] - b[0])[0];
      if (op[1]) p.x = op[1] < 0 ? c.x0 - r : c.x1 + r; else p.z = op[2] < 0 ? c.z0 - r : c.z1 + r;
    }
  }
  p.x = clamp(p.x, -MAPA + 2, MAPA - 2); p.z = clamp(p.z, -MAPA + 2, MAPA - 2);
  return golpe;
}
// rayo contra cajas (devuelve distancia o Infinity)
function rayoCaja(o, d, c, max) {
  let t0 = 0, t1 = max;
  for (const [oo, dd, a, b] of [[o.x, d.x, c.x0, c.x1], [o.y, d.y, c.y0, c.y1], [o.z, d.z, c.z0, c.z1]]) {
    if (Math.abs(dd) < 1e-9) { if (oo < a || oo > b) return Infinity; continue; }
    let ta = (a - oo) / dd, tb = (b - oo) / dd; if (ta > tb) [ta, tb] = [tb, ta];
    t0 = Math.max(t0, ta); t1 = Math.min(t1, tb); if (t0 > t1) return Infinity;
  }
  return t0;
}
const _n = new THREE.Vector3();
function rayoMundo(o, d, max, ignorarBajos = false) {
  let mejor = Infinity, caja = null;
  // recorrer celdas a lo largo del rayo
  const pasos = Math.ceil(max / (CEL * 0.5)), vistos = new Set();
  for (let s = 0; s <= pasos; s++) {
    const t = Math.min(max, s * CEL * 0.5);
    if (t > mejor) break;
    const x = o.x + d.x * t, z = o.z + d.z * t;
    for (const c of cajasCerca(x, z, CEL * 0.5)) {
      if (vistos.has(c)) continue; vistos.add(c);
      if (ignorarBajos && c.bajo) continue;
      const h = rayoCaja(o, d, c, max); if (h < mejor) { mejor = h; caja = c; }
    }
  }
  if (o.y + d.y * Math.min(mejor, max) < 0 && d.y < 0) { const tg = -o.y / d.y; if (tg < mejor) { mejor = tg; caja = "suelo"; } }
  return {t: mejor, caja};
}
function normalCaja(p, c) {
  if (c === "suelo" || !c) return _n.set(0, 1, 0);
  const ds = [[Math.abs(p.x - c.x0), -1, 0, 0], [Math.abs(p.x - c.x1), 1, 0, 0], [Math.abs(p.y - c.y1), 0, 1, 0], [Math.abs(p.z - c.z0), 0, 0, -1], [Math.abs(p.z - c.z1), 0, 0, 1]].sort((a, b) => a[0] - b[0])[0];
  return _n.set(ds[1], ds[2], ds[3]);
}
const _o = new THREE.Vector3(), _d = new THREE.Vector3();
function hayVista(a, b) {   // línea de vista entre dos puntos (los obstáculos bajos no tapan)
  _d.subVectors(b, a); const L = _d.length(); _d.divideScalar(L);
  return rayoMundo(a, _d, L - 0.3, true).t >= L - 0.3;
}

/* ============================================================ constructor de geometría estática */
const LOTES = new Map();          // material -> [geometrías]
const _m4 = new THREE.Matrix4(), _q = new THREE.Quaternion(), _e = new THREE.Euler(), _s = new THREE.Vector3(), _p = new THREE.Vector3();
function poner(geo, mat, x, y, z, ry = 0, sx = 1, sy = 1, sz = 1, rx = 0, rz = 0) {
  const g = geo.index ? geo.toNonIndexed() : geo.clone();
  _m4.compose(_p.set(x, y, z), _q.setFromEuler(_e.set(rx, ry, rz)), _s.set(sx, sy, sz));
  g.applyMatrix4(_m4);
  for (const k of Object.keys(g.attributes)) if (!["position", "normal", "uv"].includes(k)) g.deleteAttribute(k);
  if (!g.attributes.uv) g.setAttribute("uv", new THREE.BufferAttribute(new Float32Array(g.attributes.position.count * 2), 2));
  if (!LOTES.has(mat)) LOTES.set(mat, []); LOTES.get(mat).push(g);
}
// plano con UV en metros (una baldosa cada `tile` m)
function plano(w, h, tileW, tileH) {
  const g = new THREE.PlaneGeometry(w, h); const uv = g.attributes.uv;
  for (let i = 0; i < uv.count; i++) uv.setXY(i, uv.getX(i) * w / tileW, uv.getY(i) * h / tileH);
  return g;
}
// caja con UV en metros
function cajaUV(w, h, d, tile = 2) {
  const g = new THREE.BoxGeometry(w, h, d); const uv = g.attributes.uv;
  const dims = [[d, h], [d, h], [w, d], [w, d], [w, h], [w, h]];
  for (let f = 0; f < 6; f++) for (let k = 0; k < 4; k++) { const i = f * 4 + k; uv.setXY(i, uv.getX(i) * dims[f][0] / tile, uv.getY(i) * dims[f][1] / tile); }
  return g;
}
function terminarLotes() {
  for (const [mat, geos] of LOTES) {
    for (let i = 0; i < geos.length; i += 4000) {
      const g = mergeGeometries(geos.slice(i, i + 4000), false); if (!g) continue;
      const m = new THREE.Mesh(g, mat);
      m.castShadow = ![M.suelo, M.calle, M.acera, M.hollin, M.charco, M.arena, M.pasto, M.barro, M.agua, M.crater, M.camino].includes(mat); m.receiveShadow = mat !== M.hollin;
      m.matrixAutoUpdate = false; m.updateMatrix(); escena.add(m);
    }
  }
  LOTES.clear();
  for (const [k, it] of INST) {
    const m = new THREE.InstancedMesh(it.geo, it.mat, it.mats.length);
    it.mats.forEach((mm, i) => m.setMatrixAt(i, mm));
    m.castShadow = it.sombra; m.receiveShadow = true; m.frustumCulled = false;
    if (it.mat.alphaTest) m.customDepthMaterial = new THREE.MeshDepthMaterial({depthPacking: THREE.RGBADepthPacking, map: it.mat.map, alphaTest: 0.45});
    escena.add(m);
  }
  INST.clear();
}
const INST = new Map();
function instancia(clave, geo, mat, x, y, z, ry = 0, sx = 1, sy = 1, sz = 1, sombra = true) {
  if (!INST.has(clave)) INST.set(clave, {geo, mat, mats: [], sombra});
  INST.get(clave).mats.push(new THREE.Matrix4().compose(new THREE.Vector3(x, y, z), new THREE.Quaternion().setFromEuler(new THREE.Euler(0, ry, 0)), new THREE.Vector3(sx, sy, sz)));
}

/* ============================================================ la ciudad */
const PASO = 48, ANCHO_CALLE = 10, BLOQ = PASO - ANCHO_CALLE;   // manzanas de 38 m
const centroManzana = i => -MAPA + PASO * i + PASO / 2;
const BASE = {x: 24, z: 24};
const ZONAS = [{x: -120, z: 72, r: 22}, {x: 120, z: -120, r: 22}, {x: 168, z: 168, r: 20}];
const MAPA2D = [];                // para el minimapa: [x0,z0,x1,z1,tipo]

function edificio(cx, cz, w, d, pisos, ruina, ladrillo) {
  const h = pisos * 3.5, mat = ladrillo ? M.fachL : M.fach, balcones = R() < 0.35;
  // paredes (cada baldosa = 1 ventana de 4 m x 3.5 m)
  poner(plano(w, h, 4, 3.5), mat, cx, h / 2, cz + d / 2, 0);
  poner(plano(w, h, 4, 3.5), mat, cx, h / 2, cz - d / 2, Math.PI);
  poner(plano(d, h, 4, 3.5), mat, cx + w / 2, h / 2, cz, Math.PI / 2);
  poner(plano(d, h, 4, 3.5), mat, cx - w / 2, h / 2, cz, -Math.PI / 2);
  poner(plano(w, d, 4, 4), M.techo, cx, h, cz, 0, 1, 1, 1, -Math.PI / 2);
  // cornisa, pretil y franjas entre pisos (dan profundidad)
  poner(cajaUV(w + 0.5, 0.4, d + 0.5, 2), M.cornisa, cx, h + 0.2, cz);
  poner(cajaUV(w + 0.2, 0.9, 0.2, 2), M.cornisa, cx, h + 0.75, cz + d / 2); poner(cajaUV(w + 0.2, 0.9, 0.2, 2), M.cornisa, cx, h + 0.75, cz - d / 2);
  poner(cajaUV(0.2, 0.9, d, 2), M.cornisa, cx + w / 2, h + 0.75, cz); poner(cajaUV(0.2, 0.9, d, 2), M.cornisa, cx - w / 2, h + 0.75, cz);
  for (let f = 1; f < pisos; f++) poner(cajaUV(w + 0.3, 0.22, d + 0.3, 2), M.cornisa, cx, f * 3.5 + 0.05, cz);
  poner(cajaUV(w + 0.15, 0.9, d + 0.15, 2), M.cornisa, cx, 0.45, cz);         // zócalo
  // aires acondicionados y balcones en la fachada frontal o trasera
  const nv = Math.floor(w / 4);
  for (let f = 1; f < pisos; f++) for (let k = 0; k < nv; k++) {
    const vx = cx - w / 2 + 2 + k * 4, lado = R() < 0.5 ? 1 : -1;
    if (R() < 0.16) poner(cajaUV(0.8, 0.5, 0.45, 1), M.aire, vx + 1.2, f * 3.5 + 0.9, cz + lado * (d / 2 + 0.22));
    if (balcones && R() < 0.55 && !ruina) {
      const bz = cz + lado * (d / 2 + 0.6);
      poner(cajaUV(2.6, 0.15, 1.2, 2), M.cornisa, vx, f * 3.5 + 0.1, bz);
      poner(cajaUV(2.6, 0.05, 0.05, 1), M.baranda, vx, f * 3.5 + 1.1, cz + lado * (d / 2 + 1.18));
      for (let b = 0; b < 7; b++) poner(new THREE.BoxGeometry(0.03, 0.95, 0.03), M.baranda, vx - 1.25 + b * 0.42, f * 3.5 + 0.65, cz + lado * (d / 2 + 1.18));
    }
  }
  // manchas de hollín de incendios
  if (ruina || R() < 0.3) for (let k = 0; k < 2; k++) { const lado = R() < 0.5 ? 1 : -1, hh = rr(3, Math.max(3.5, h - 1)); poner(new THREE.PlaneGeometry(rr(3, 6), rr(3, 6)), M.hollin, cx + rr(-w / 3, w / 3), hh, cz + lado * (d / 2 + 0.03), lado > 0 ? 0 : Math.PI); }
  agregarCaja(cx - w / 2, cx + w / 2, cz - d / 2, cz + d / 2, h + 0.4);
  MAPA2D.push([cx - w / 2, cz - d / 2, cx + w / 2, cz + d / 2, 1]);
  if (ruina) {
    // muros rotos arriba y escombros alrededor
    const n = 3 + Math.floor(R() * 4);
    for (let k = 0; k < n; k++) {
      const lado = Math.floor(R() * 4), t = rr(-0.4, 0.4), hh = rr(1, 4), ww = rr(1.5, 4);
      const x = lado < 2 ? cx + t * w : cx + (lado === 2 ? w / 2 - 0.2 : -w / 2 + 0.2);
      const z = lado >= 2 ? cz + t * d : cz + (lado === 0 ? d / 2 - 0.2 : -d / 2 + 0.2);
      poner(cajaUV(lado < 2 ? ww : 0.4, hh, lado < 2 ? 0.4 : ww, 3.5), mat, x, h + hh / 2, z);
    }
    for (let k = 0; k < 6; k++) escombros(cx + rr(-w / 2 - 2, w / 2 + 2), cz + (R() < 0.5 ? -1 : 1) * (d / 2 + rr(0.5, 2.5)));
  } else if (R() < 0.5) {
    // tanque de agua o antena en el techo
    poner(new THREE.CylinderGeometry(0.7, 0.7, 1.6, 10), M.oxido, cx + rr(-w / 4, w / 4), h + 1.2, cz + rr(-d / 4, d / 4));
  }
}
function escombros(x, z, s = 1) {
  const g = new THREE.DodecahedronGeometry(1, 0);
  const n = 3 + Math.floor(R() * 4);
  for (let k = 0; k < n; k++) poner(g, M.escombro, x + rr(-1.2, 1.2) * s, rr(-0.2, 0.2), z + rr(-1.2, 1.2) * s, rr(0, 6), rr(0.4, 1.1) * s, rr(0.25, 0.7) * s, rr(0.4, 1.1) * s, rr(0, 1));
  if (R() < 0.5) poner(cajaUV(rr(1, 2.5), 0.25, 0.3), M.oxido, x + rr(-1, 1), 0.4, z + rr(-1, 1), rr(0, 3), 1, 1, 1, rr(-0.4, 0.4));   // varilla
  agregarCaja(x - 0.9 * s, x + 0.9 * s, z - 0.9 * s, z + 0.9 * s, 0.9 * s);
}
// carro con silueta de sedán (perfil extruido), quemado o abandonado
const PERFIL_CARRO = (() => {
  const sh = new THREE.Shape(); const P = [[-2.2, 0.32], [-2.25, 0.62], [-2.15, 0.88], [-1.55, 0.97], [-1.05, 1.38], [0.45, 1.42], [1.1, 1.0], [2.12, 0.9], [2.25, 0.62], [2.2, 0.32]];
  sh.moveTo(P[0][0], P[0][1]); for (const q of P.slice(1)) sh.lineTo(q[0], q[1]);
  // huecos de las ruedas
  const g = new THREE.ExtrudeGeometry(sh, {depth: 1.7, bevelEnabled: true, bevelThickness: 0.06, bevelSize: 0.06, bevelSegments: 2, curveSegments: 4});
  g.translate(0, 0, -0.85); g.rotateY(-Math.PI / 2);
  const v = new THREE.Shape(); const V = [[-1.38, 0.98], [-0.98, 1.33], [0.42, 1.36], [0.98, 1.0]];
  v.moveTo(V[0][0], V[0][1]); for (const q of V.slice(1)) v.lineTo(q[0], q[1]);
  const gv = new THREE.ExtrudeGeometry(v, {depth: 1.62, bevelEnabled: false}); gv.translate(0, 0, -0.81); gv.rotateY(-Math.PI / 2);
  return {cuerpo: g, vidrio: gv};
})();
const PINTURAS = [0xb9ae96, 0xd8d4cb, 0x4f6178, 0x7d2f26, 0x5d6a4c].map(c => new THREE.MeshStandardMaterial({map: T.metal, color: c, roughness: 0.55, metalness: 0.3}));

function carroQuemado(x, z, ry) {
  const quemado = R() < 0.55;
  const g = new THREE.Group();
  const c = (geo, mat, px, py, pz, rx = 0, rz = 0, sx = 1) => { const m = new THREE.Mesh(geo, mat); m.position.set(px, py, pz); m.rotation.set(rx, 0, rz); m.scale.x = sx; g.add(m); };
  c(PERFIL_CARRO.cuerpo, quemado ? M.quemado : PINTURAS[Math.floor(R() * PINTURAS.length)], 0, 0, 0);
  c(PERFIL_CARRO.vidrio, M.vidrioRoto, 0, 0.005, 0, 0, 0, 1.06);
  c(cajaUV(1.95, 0.16, 0.18, 1), M.poste, 0, 0.45, 2.3); c(cajaUV(1.95, 0.16, 0.18, 1), M.poste, 0, 0.45, -2.3);
  const rueda = new THREE.CylinderGeometry(0.34, 0.34, 0.24, 14), rin = new THREE.CylinderGeometry(0.2, 0.2, 0.26, 10);
  for (const [px, pz] of [[0.86, 1.38], [-0.86, 1.38], [0.86, -1.35], [-0.86, -1.35]]) if (!quemado || R() < 0.6) { c(rueda, M.llanta, px, 0.34, pz, 0, Math.PI / 2); c(rin, M.poste, px * 1.01, 0.34, pz, 0, Math.PI / 2); }
  g.position.set(x, quemado ? -0.1 : 0, z); g.rotation.set(0, ry, quemado ? rr(-0.05, 0.05) : 0); g.updateMatrixWorld(true);
  g.traverse(o => { if (o.isMesh) { const gg = o.geometry.clone().applyMatrix4(o.matrixWorld); poner(gg, o.material, 0, 0, 0); } });
  const cs = Math.abs(Math.cos(ry)), sn = Math.abs(Math.sin(ry)), hx = 0.95 * cs + 2.2 * sn, hz = 0.95 * sn + 2.2 * cs;
  agregarCaja(x - hx, x + hx, z - hz, z + hz, 1.45);
  MAPA2D.push([x - hx, z - hz, x + hx, z + hz, 2]);
}
function barrera(x, z, ry) {   // barrera de concreto tipo jersey
  const g = new THREE.CylinderGeometry(0.18, 0.32, 0.95, 4, 1); g.rotateY(Math.PI / 4);
  poner(g, M.conc, x, 0.47, z, ry, 1, 1, 4.2);
  const cs = Math.abs(Math.cos(ry)), sn = Math.abs(Math.sin(ry)), hx = 0.35 * cs + 1.1 * sn, hz = 0.35 * sn + 1.1 * cs;
  agregarCaja(x - hx, x + hx, z - hz, z + hz, 0.95);
}
function sacos(x, z, ry, largo = 3, alto = 3) {
  const g = new THREE.CapsuleGeometry(0.17, 0.42, 3, 6); g.rotateZ(Math.PI / 2);
  for (let f = 0; f < alto; f++) for (let k = 0; k < largo / 0.6; k++) {
    const lx = -largo / 2 + 0.3 + k * 0.6 + (f % 2) * 0.3; if (lx > largo / 2 - 0.2) continue;
    const ox = Math.cos(ry) * lx, oz = -Math.sin(ry) * lx;
    poner(g, M.saco, x + ox, 0.17 + f * 0.3, z + oz, ry, 1, 0.85, 1.5);
  }
  const cs = Math.abs(Math.cos(ry)), sn = Math.abs(Math.sin(ry)), hx = largo / 2 * cs + 0.35 * sn, hz = largo / 2 * sn + 0.35 * cs;
  agregarCaja(x - hx, x + hx, z - hz, z + hz, alto * 0.3 + 0.1);
}
function barril(x, z) { poner(new THREE.CylinderGeometry(0.3, 0.3, 0.9, 12), R() < 0.5 ? M.barril : M.oxido, x, 0.45, z); agregarCaja(x - 0.3, x + 0.3, z - 0.3, z + 0.3, 0.9); }
function caja(x, z, s = 1) { poner(cajaUV(s, s, s, 1.2), M.madera, x, s / 2, z, rr(0, 1.5)); agregarCaja(x - s * 0.6, x + s * 0.6, z - s * 0.6, z + s * 0.6, s); }
function poste(x, z) {
  poner(new THREE.CylinderGeometry(0.08, 0.12, 7, 6), M.poste, x, 3.5, z, 0, 1, 1, 1, R() < 0.25 ? rr(-0.3, 0.3) : 0);
  agregarCaja(x - 0.12, x + 0.12, z - 0.12, z + 0.12, 7);
}
function arbol(x, z) {
  poner(new THREE.CylinderGeometry(0.15, 0.25, 3, 6), M.tronco, x, 1.5, z);
  const g = new THREE.IcosahedronGeometry(1.6, 0);
  poner(g, M.hoja, x, 3.6, z, rr(0, 3), 1, 0.8, 1); poner(g, M.hoja, x + 0.6, 3, z + 0.4, rr(0, 3), 0.7, 0.6, 0.7);
  agregarCaja(x - 0.25, x + 0.25, z - 0.25, z + 0.25, 3);
}
function muro(x0, z0, x1, z1, h = 2.6, mat = M.conc) {   // muro entre dos puntos
  const L = Math.hypot(x1 - x0, z1 - z0), ry = Math.atan2(x1 - x0, z1 - z0);
  poner(cajaUV(0.3, h, L, 2.5), mat, (x0 + x1) / 2, h / 2, (z0 + z1) / 2, ry);
  agregarCaja(Math.min(x0, x1) - 0.15, Math.max(x0, x1) + 0.15, Math.min(z0, z1) - 0.15, Math.max(z0, z1) + 0.15, h);
  MAPA2D.push([Math.min(x0, x1) - 0.15, Math.min(z0, z1) - 0.15, Math.max(x0, x1) + 0.15, Math.max(z0, z1) + 0.15, 1]);
}
function puesto(x, z, mat) {   // puesto de mercado con toldo
  for (const [a, b] of [[-1.2, -1], [1.2, -1], [-1.2, 1], [1.2, 1]]) poner(new THREE.CylinderGeometry(0.04, 0.04, 2.4, 5), M.poste, x + a, 1.2, z + b);
  poner(new THREE.PlaneGeometry(2.8, 2.4), mat, x, 2.45, z, 0, 1, 1, 1, -Math.PI / 2 + 0.12);
  poner(cajaUV(2.2, 0.85, 1.4, 1), M.madera, x, 0.43, z);
  agregarCaja(x - 1.1, x + 1.1, z - 0.7, z + 0.7, 0.85);
}

/* ---------- utilería de guerra (todos los mapas) */
function tanque(x, z, ry, destruido = true) {
  const g = new THREE.Group(), mt = destruido ? M.quemado : M.tanque;
  const c = (geo, mat, px, py, pz, rx = 0, rry = 0, rz = 0) => { const m = new THREE.Mesh(geo, mat); m.position.set(px, py, pz); m.rotation.set(rx, rry, rz); g.add(m); };
  c(cajaUV(3.3, 1.0, 6.6, 1.5), mt, 0, 1.05, 0);
  c(cajaUV(3.0, 0.5, 1.2, 1.5), mt, 0, 1.0, 3.5, 0.5);
  for (const sx of [-1, 1]) { c(cajaUV(0.65, 0.95, 6.9, 1), M.llanta, sx * 1.6, 0.48, 0); for (let k = 0; k < 6; k++) c(new THREE.CylinderGeometry(0.36, 0.36, 0.2, 12), M.poste, sx * 1.95, 0.45, -2.6 + k * 1.04, 0, 0, Math.PI / 2); }
  const torre = destruido ? rr(-0.6, 0.6) : 0;
  c(new THREE.CylinderGeometry(1.25, 1.45, 0.8, 8), mt, 0, 1.95, -0.3, 0, torre);
  c(new THREE.CylinderGeometry(0.1, 0.12, 4.2, 8), mt, Math.sin(torre) * 2.4, 2.05 - (destruido ? 0.3 : 0), -0.3 + Math.cos(torre) * 2.4, Math.PI / 2 + (destruido ? 0.12 : -0.03), torre);
  g.position.set(x, 0, z); g.rotation.y = ry; g.updateMatrixWorld(true);
  g.traverse(o => { if (o.isMesh) poner(o.geometry.clone().applyMatrix4(o.matrixWorld), o.material, 0, 0, 0); });
  const cs = Math.abs(Math.cos(ry)), sn = Math.abs(Math.sin(ry)), hx = 1.95 * cs + 3.4 * sn, hz = 1.95 * sn + 3.4 * cs;
  agregarCaja(x - hx, x + hx, z - hz, z + hz, 2.3); MAPA2D.push([x - hx, z - hz, x + hx, z + hz, 2]);
  if (destruido && R() < 0.6) fuegos.push({p: new THREE.Vector3(x, 2.2, z), t: 0});
}
function alambrada(x, z, ry, largo = 6) {   // alambre de púas en espiral
  const g = new THREE.TorusGeometry(0.42, 0.012, 3, 12);
  for (let k = 0; k < largo / 0.35; k++) { const t = -largo / 2 + k * 0.35; poner(g, M.alambre, x + Math.sin(ry) * t, 0.42, z + Math.cos(ry) * t, ry, 1, 1, 1, 0, rr(-0.3, 0.3)); }
  for (const t of [-largo / 2, largo / 2]) poner(new THREE.CylinderGeometry(0.03, 0.03, 1.1, 5), M.madera, x + Math.sin(ry) * t, 0.55, z + Math.cos(ry) * t);
  const cs = Math.abs(Math.cos(ry)), sn = Math.abs(Math.sin(ry)), hx = 0.45 * cs + largo / 2 * sn, hz = 0.45 * sn + largo / 2 * cs;
  agregarCaja(x - hx, x + hx, z - hz, z + hz, 0.85);
}
function crater(x, z, r = 2.5) {
  poner(new THREE.CircleGeometry(r, 16), M.crater, x, 0.035, z, 0, 1, 1, 1, -Math.PI / 2);
  const g = new THREE.DodecahedronGeometry(0.5, 0);
  for (let k = 0; k < 9; k++) { const a = k / 9 * 6.28 + rr(-0.3, 0.3); poner(g, M.escombro, x + Math.cos(a) * r, 0, z + Math.sin(a) * r, rr(0, 6), rr(0.5, 1.1), rr(0.3, 0.6), rr(0.5, 1.1)); }
}
function contenedor(x, z, ry, y = 0, mat = null) {
  mat = mat || [M.cont1, M.cont2, M.cont3, M.cont4][Math.floor(R() * 4)];
  poner(cajaUV(2.44, 2.6, 6.1, 2.6), mat, x, y + 1.3, z, ry);
  poner(plano(2.3, 2.45, 2.3, 2.45), M.oxido, x + Math.sin(ry) * 3.06, y + 1.3, z + Math.cos(ry) * 3.06, ry);
  if (y === 0) { const cs = Math.abs(Math.cos(ry)), sn = Math.abs(Math.sin(ry)), hx = 1.22 * cs + 3.05 * sn, hz = 1.22 * sn + 3.05 * cs; agregarCaja(x - hx, x + hx, z - hz, z + hz, 2.6); MAPA2D.push([x - hx, z - hz, x + hx, z + hz, 2]); }
  else { for (const c of cajasCerca(x, z, 1)) if (c.x0 <= x && c.x1 >= x && c.z0 <= z && c.z1 >= z && c.y1 >= 2.5 && c.y1 < 3) c.y1 = y + 2.6; }
}
function torreVigia(x, z, mat = M.madera) {
  for (const [a, b] of [[-1.3, -1.3], [1.3, -1.3], [-1.3, 1.3], [1.3, 1.3]]) poner(new THREE.CylinderGeometry(0.12, 0.15, 7, 6), mat, x + a, 3.5, z + b, 0, 1, 1, 1, a * 0.04, -b * 0.04);
  poner(cajaUV(3.4, 0.2, 3.4, 2), mat, x, 7, z); poner(cajaUV(3.4, 1.0, 0.1, 2), mat, x, 7.6, z + 1.65); poner(cajaUV(3.4, 1.0, 0.1, 2), mat, x, 7.6, z - 1.65);
  poner(cajaUV(0.1, 1.0, 3.4, 2), mat, x + 1.65, 7.6, z); poner(cajaUV(0.1, 1.0, 3.4, 2), mat, x - 1.65, 7.6, z);
  const tch = new THREE.ConeGeometry(2.7, 1.3, 4); tch.rotateY(Math.PI / 4); poner(tch, mat === M.madera ? M.lona : M.lamina, x, 9.4, z);
  for (const [a, b] of [[-1.3, -1.3], [1.3, -1.3], [-1.3, 1.3], [1.3, 1.3]]) agregarCaja(x + a - 0.15, x + a + 0.15, z + b - 0.15, z + b + 0.15, 7);
  MAPA2D.push([x - 1.7, z - 1.7, x + 1.7, z + 1.7, 3]);
}
function cerca(x0, z0, x1, z1, h = 2.6) {   // malla ciclón con postes
  const L = Math.hypot(x1 - x0, z1 - z0), ry = Math.atan2(x1 - x0, z1 - z0);
  poner(plano(L, h, 2.5, 2.5), M.malla, (x0 + x1) / 2, h / 2, (z0 + z1) / 2, ry + Math.PI / 2);
  for (let k = 0; k <= L / 3; k++) { const t = k * 3 / L; poner(new THREE.CylinderGeometry(0.04, 0.04, h + 0.3, 6), M.poste, lerp(x0, x1, t), (h + 0.3) / 2, lerp(z0, z1, t)); }
  agregarCaja(Math.min(x0, x1) - 0.1, Math.max(x0, x1) + 0.1, Math.min(z0, z1) - 0.1, Math.max(z0, z1) + 0.1, h).bajo = true;   // las balas pasan la malla
}
function carpa(x, z, ry = 0) {
  const g = new THREE.CylinderGeometry(2.2, 2.2, 5, 3, 1, true); g.rotateZ(Math.PI / 2);
  poner(g, M.lona, x, 1.1, z, ry);
  const cs = Math.abs(Math.cos(ry)), sn = Math.abs(Math.sin(ry)), hx = 2.5 * cs + 1.9 * sn, hz = 2.5 * sn + 1.9 * cs;
  agregarCaja(x - hx, x + hx, z - hz, z + hz, 2.2); MAPA2D.push([x - hx, z - hz, x + hx, z + hz, 3]);
}
function roca(x, z, s = 1) { poner(new THREE.DodecahedronGeometry(1, 0), M.roca, x, s * 0.3, z, rr(0, 6), s * rr(1, 1.8), s * rr(0.7, 1.2), s * rr(1, 1.8)); agregarCaja(x - s * 1.2, x + s * 1.2, z - s * 1.2, z + s * 1.2, s); }
/* ---------- desierto */
function casaAdobe(cx, cz, w, d, pisos = 1, ruina = false) {
  const h = pisos * 3.5;
  poner(plano(w, h, 4, 3.5), M.adobe, cx, h / 2, cz + d / 2, 0); poner(plano(w, h, 4, 3.5), M.adobe, cx, h / 2, cz - d / 2, Math.PI);
  poner(plano(d, h, 4, 3.5), M.adobe, cx + w / 2, h / 2, cz, Math.PI / 2); poner(plano(d, h, 4, 3.5), M.adobe, cx - w / 2, h / 2, cz, -Math.PI / 2);
  poner(plano(w, d, 4, 4), M.techoAdobe, cx, h, cz, 0, 1, 1, 1, -Math.PI / 2);
  // pretil y vigas de madera salientes
  for (const [a, b, ww, dd] of [[0, d / 2, w, 0.3], [0, -d / 2, w, 0.3], [w / 2, 0, 0.3, d], [-w / 2, 0, 0.3, d]]) poner(cajaUV(ww + 0.1, ruina ? rr(0.2, 0.7) : 0.7, dd + 0.1, 3.5), M.adobe, cx + a, h + 0.35, cz + b);
  for (let k = 0; k < w / 1.3; k++) poner(new THREE.CylinderGeometry(0.08, 0.08, 0.6, 5), M.troncoS, cx - w / 2 + 0.6 + k * 1.3, h - 0.3, cz + d / 2 + 0.25, 0, 1, 1, 1, Math.PI / 2);
  poner(plano(1.3, 2.2, 1.3, 2.2), M.oscuro, cx + rr(-w / 4, w / 4), 1.1, cz + d / 2 + 0.02, 0);   // puerta
  if (R() < 0.12 && !ruina) { poner(new THREE.SphereGeometry(Math.min(w, d) * 0.3, 14, 8, 0, Math.PI * 2, 0, Math.PI / 2), M.techoAdobe, cx, h, cz); }
  if (ruina) for (let k = 0; k < 4; k++) escombros(cx + rr(-w / 2 - 2, w / 2 + 2), cz + (R() < 0.5 ? -1 : 1) * (d / 2 + rr(0.5, 2)));
  agregarCaja(cx - w / 2, cx + w / 2, cz - d / 2, cz + d / 2, h + 0.7); MAPA2D.push([cx - w / 2, cz - d / 2, cx + w / 2, cz + d / 2, 1]);
}
function palmera(x, z) {
  const h = rr(6, 9), inc = rr(-0.25, 0.25), segs = 5;
  for (let k = 0; k < segs; k++) poner(new THREE.CylinderGeometry(0.17, 0.22, h / segs + 0.05, 7), M.troncoS, x + Math.sin(inc) * k * h / segs * 0.6, (k + 0.5) * h / segs, z, 0, 1, 1, 1, 0, -inc * 0.6);
  const tx = x + Math.sin(inc) * h * 0.6;
  for (let k = 0; k < 8; k++) { const a = k / 8 * 6.28 + rr(-0.2, 0.2), g = new THREE.PlaneGeometry(0.9, 3.4, 1, 3); g.translate(0, 1.7, 0); poner(g, M.palma, tx, h, z, a, 1, 1, 1, 1.15 + rr(-0.2, 0.25)); }
  agregarCaja(x - 0.25, x + 0.25, z - 0.25, z + 0.25, h);
}
function construirDesierto() {
  poner(plano(MAPA * 2 + 300, MAPA * 2 + 300, 6, 6), M.arena, 0, -0.02, 0, 0, 1, 1, 1, -Math.PI / 2);
  // dunas grandes fuera del área de juego (horizonte)
  const dg = new THREE.SphereGeometry(1, 16, 8, 0, Math.PI * 2, 0, Math.PI / 2);
  for (let k = 0; k < 40; k++) { const a = k / 40 * 6.28, r = rr(270, 360); poner(dg, M.arena, Math.cos(a) * r, -2, Math.sin(a) * r, rr(0, 3), rr(30, 60), rr(8, 22), rr(20, 40)); }
  // caminos de tierra apisonada
  for (let k = 0; k <= MAPA * 2 / PASO; k++) { const c = -MAPA + k * PASO; poner(plano(8, MAPA * 2, 8, 8), M.camino, c, 0.01, 0, 0, 1, 1, 1, -Math.PI / 2); poner(plano(8, MAPA * 2, 8, 8), M.camino, 0, 0.012, c, 0, 1, 1, 1, -Math.PI / 2, Math.PI / 2); }
  for (let i = 0; i < 10; i++) for (let j = 0; j < 10; j++) {
    const cx = centroManzana(i), cz = centroManzana(j);
    if (Math.hypot(cx - BASE.x, cz - BASE.z) < 5 || ZONAS.some(zn => Math.hypot(cx - zn.x, cz - zn.z) < 5)) continue;
    const q = R();
    if (q < 0.2) { for (let k = 0; k < 4; k++) palmera(cx + rr(-15, 15), cz + rr(-15, 15)); for (let k = 0; k < 3; k++) roca(cx + rr(-14, 14), cz + rr(-14, 14), rr(0.6, 1.4)); if (R() < 0.5) tanque(cx + rr(-8, 8), cz + rr(-8, 8), rr(0, 6)); }
    else {
      const n = 2 + Math.floor(R() * 4);
      for (let k = 0; k < n; k++) {
        const w = rr(6, 11), d = rr(6, 10), ox = rr(-BLOQ / 2 + w / 2 + 1, BLOQ / 2 - w / 2 - 1), oz = rr(-BLOQ / 2 + d / 2 + 1, BLOQ / 2 - d / 2 - 1);
        const cx2 = cx + ox, cz2 = cz + oz;
        if (CAJAS.some(c => c.y1 > 2 && cx2 + w / 2 + 1 > c.x0 && cx2 - w / 2 - 1 < c.x1 && cz2 + d / 2 + 1 > c.z0 && cz2 - d / 2 - 1 < c.z1)) continue;
        casaAdobe(cx2, cz2, w, d, R() < 0.25 ? 2 : 1, R() < 0.3);
      }
      if (R() < 0.6) muro(cx - 17, cz + rr(-17, 17), cx + rr(-5, 5), cz + rr(-17, 17), 1.9, M.adobe);
      if (R() < 0.5) palmera(cx + rr(-17, 17), cz + rr(-17, 17));
      if (R() < 0.5) barril(cx + rr(-15, 15), cz + rr(-15, 15));
    }
  }
  for (let k = 0; k <= 10; k++) for (let sI = 0; sI < 10; sI++) {
    const c = -MAPA + k * PASO, t = -MAPA + sI * PASO + PASO / 2;
    for (const [x, z, eje] of [[c, t, 0], [t, c, 1]]) {
      if (Math.hypot(x - BASE.x, z - BASE.z) < 26) continue;
      const q = R();
      if (q < 0.18) carroQuemado(eje ? x + rr(-12, 12) : x + rr(-2, 2), eje ? z + rr(-2, 2) : z + rr(-12, 12), (eje ? Math.PI / 2 : 0) + rr(-0.6, 0.6));
      else if (q < 0.26) tanque(x + rr(-3, 3), z + rr(-3, 3), (eje ? Math.PI / 2 : 0) + rr(-0.5, 0.5));
      else if (q < 0.36) { sacos(x, z, eje ? 0 : Math.PI / 2, 4, 3); alambrada(x + (eje ? 0 : 3), z + (eje ? 3 : 0), eje ? Math.PI / 2 : 0, 5); }
      else if (q < 0.44) crater(x + rr(-3, 3), z + rr(-3, 3), rr(1.8, 3));
    }
  }
  construirZonas();
}
/* ---------- selva */
const RIO = z => -70 + Math.sin(z / 55) * 35 + Math.sin(z / 23) * 8;
function choza(x, z, ry = 0) {   // choza de madera sobre pilotes
  for (const [a, b] of [[-2, -2], [2, -2], [-2, 2], [2, 2]]) poner(new THREE.CylinderGeometry(0.12, 0.14, 1.3, 6), M.troncoS, x + a, 0.65, z + b);
  poner(cajaUV(4.6, 0.15, 4.6, 2), M.madera, x, 1.3, z);
  poner(cajaUV(4.4, 2.2, 4.4, 1.2), M.madera, x, 2.5, z, ry);
  poner(plano(1, 1.8, 1, 1.8), M.oscuro, x + Math.sin(ry) * 2.22, 2.3, z + Math.cos(ry) * 2.22, ry);
  const t = new THREE.ConeGeometry(3.6, 2.2, 4); t.rotateY(Math.PI / 4); poner(t, M.palma, x, 4.7, z, ry);
  agregarCaja(x - 2.3, x + 2.3, z - 2.3, z + 2.3, 3.6); MAPA2D.push([x - 2.3, z - 2.3, x + 2.3, z + 2.3, 3]);
}
function arbolSelva(x, z) {
  const h = rr(9, 16), s = rr(0.8, 1.3);
  instancia("tronco", GEO_TRONCO, M.troncoS, x, 0, z, rr(0, 6), s, h, s);
  const k = Math.floor(R() * 2);
  for (let j = 0; j < 4; j++) { const sc = rr(5, 8.5); instancia("copa" + ((j + k) % 2), GEO_COPA, (j + k) % 2 ? M.hojaS : M.hojaS2, x + rr(-2, 2), h - rr(0, 3.5), z + rr(-2, 2), rr(0, 6), sc, sc * rr(0.55, 0.8), sc); }
  if (R() < 0.6) { const sc = rr(3, 5); instancia("copa0", GEO_COPA, M.hojaS2, x + rr(-1, 1), h * rr(0.45, 0.65), z + rr(-1, 1), rr(0, 6), sc, sc * 0.6, sc); }
  agregarCaja(x - 0.4 * s, x + 0.4 * s, z - 0.4 * s, z + 0.4 * s, h);
}
const GEO_TRONCO = (() => { const g = new THREE.CylinderGeometry(0.28, 0.45, 1, 7); g.translate(0, 0.5, 0); return g; })();
const cruzado = (n, horiz) => { const gs = []; for (let k = 0; k < n; k++) { const g = new THREE.PlaneGeometry(1, 1); g.rotateY(k / n * Math.PI); gs.push(g); } if (horiz) for (const y of [-0.15, 0.2]) { const g = new THREE.PlaneGeometry(1, 1); g.rotateX(-Math.PI / 2); g.rotateY(Math.random() * 3); g.translate(0, y, 0); gs.push(g); } return mergeGeometries(gs); };
const GEO_COPA = cruzado(3, true);
const GEO_MATA = (() => { const g = cruzado(3, false); g.translate(0, 0.5, 0); return g; })();
function construirSelva() {
  poner(plano(MAPA * 2 + 300, MAPA * 2 + 300, 6, 6), M.pasto, 0, -0.02, 0, 0, 1, 1, 1, -Math.PI / 2);
  // río serpenteante con orillas de barro
  for (let z = -MAPA - 40; z < MAPA + 40; z += 6) {
    const x0 = RIO(z), x1 = RIO(z + 6), L = Math.hypot(x1 - x0, 6), ry = Math.atan2(x1 - x0, 6);
    poner(plano(24, L + 0.6, 6, 6), M.barro, (x0 + x1) / 2, 0.01, z + 3, ry, 1, 1, 1, -Math.PI / 2);
    poner(plano(14, L + 0.6, 8, 8), M.agua, (x0 + x1) / 2, 0.05, z + 3, ry, 1, 1, 1, -Math.PI / 2);
    MAPA2D.push([(x0 + x1) / 2 - 7, z, (x0 + x1) / 2 + 7, z + 6, 4]);
  }
  // puentes de madera
  for (const z of [-150, -20, 110]) { const x = RIO(z); poner(cajaUV(18, 0.25, 3.2, 1.2), M.madera, x, 0.35, z); for (const b of [-1.5, 1.5]) poner(cajaUV(18, 0.1, 0.1, 1), M.madera, x, 1.2, z + b); }
  // árboles, matas y rocas
  const libre = (x, z, m) => Math.abs(x - RIO(z)) > 11 && Math.hypot(x - BASE.x, z - BASE.z) > 30 && ZONAS.every(zn => Math.hypot(x - zn.x, z - zn.z) > 26) && Math.abs(x) < MAPA - 3 && Math.abs(z) < MAPA - 3 && (m || !CAMPOS.some(c => Math.hypot(x - c.x, z - c.z) < 14));
  const CAMPOS = [];
  for (let k = 0; k < 7; k++) { let x, z; do { x = rr(-210, 210); z = rr(-210, 210); } while (!libre(x, z, true)); CAMPOS.push({x, z}); }
  for (let k = 0; k < 900; k++) { const x = rr(-MAPA, MAPA), z = rr(-MAPA, MAPA); if (libre(x, z)) arbolSelva(x, z); }
  for (let k = 0; k < 2600; k++) { const x = rr(-MAPA, MAPA), z = rr(-MAPA, MAPA); if (Math.abs(x - RIO(z)) > 9 && Math.hypot(x - BASE.x, z - BASE.z) > 16) { const sc = rr(1.2, 2.6); instancia("mata", GEO_MATA, M.mata, x, -0.1, z, rr(0, 6), sc, sc * rr(0.6, 1), sc, false); } }
  for (let k = 0; k < 60; k++) { const x = rr(-MAPA, MAPA), z = rr(-MAPA, MAPA); if (libre(x, z)) roca(x, z, rr(0.8, 2.2)); }
  // árboles altos en el horizonte (fuera del área)
  for (let k = 0; k < 220; k++) { const a = R() * 6.28, r = rr(MAPA + 5, MAPA + 90); arbolSelva(Math.cos(a) * r, Math.sin(a) * r); }
  // campamentos enemigos
  for (const c of CAMPOS) { choza(c.x + 4, c.z, rr(0, 6)); carpa(c.x - 5, c.z + 3, rr(0, 3)); sacos(c.x, c.z - 7, 0, 4, 3); caja(c.x - 3, c.z - 3); barril(c.x + 1, c.z + 6); if (R() < 0.5) torreVigia(c.x - 8, c.z - 8); }
  construirZonas();
}
/* ---------- base militar */
function hangar(x, z, w, d, ry = 0) {
  const h = 9, g = new THREE.Group();
  const c = (geo, mat, px, py, pz, rx = 0, rry = 0) => { const m = new THREE.Mesh(geo, mat); m.position.set(px, py, pz); m.rotation.set(rx, rry, 0); g.add(m); };
  c(cajaUV(0.3, h, d, 3), M.lamina, w / 2, h / 2, 0); c(cajaUV(0.3, h, d, 3), M.lamina, -w / 2, h / 2, 0);
  c(cajaUV(w, h, 0.3, 3), M.lamina, 0, h / 2, -d / 2);
  const techo = new THREE.CylinderGeometry(w / 2, w / 2, d, 20, 1, true, Math.PI / 2, Math.PI); techo.rotateX(Math.PI / 2);
  c(techo, M.lamina, 0, h - 0.3, 0, 0, 0); g.children[g.children.length - 1].scale.y = 0.35;
  c(plano(w - 6, h - 1, w - 6, h - 1), M.oscuro, 0, (h - 1) / 2, d / 2 + 0.01);
  c(cajaUV(3, h, 0.3, 3), M.lamina, w / 2 - 1.5, h / 2, d / 2); c(cajaUV(3, h, 0.3, 3), M.lamina, -w / 2 + 1.5, h / 2, d / 2);
  g.position.set(x, 0, z); g.rotation.y = ry; g.updateMatrixWorld(true);
  g.traverse(o => { if (o.isMesh) poner(o.geometry.clone().applyMatrix4(o.matrixWorld), o.material, 0, 0, 0); });
  // colisiones de las paredes (el interior se puede recorrer)
  const pts = [[w / 2, 0, 0.3, d], [-w / 2, 0, 0.3, d], [0, -d / 2, w, 0.3], [w / 2 - 1.5, d / 2, 3, 0.3], [-w / 2 + 1.5, d / 2, 3, 0.3]];
  for (const [a, b, ww, dd] of pts) { const cs = Math.cos(ry), sn = Math.sin(ry), px = x + a * cs + b * sn, pz = z - a * sn + b * cs, cw = Math.abs(ww * cs) + Math.abs(dd * sn), cd = Math.abs(ww * sn) + Math.abs(dd * cs); agregarCaja(px - cw / 2, px + cw / 2, pz - cd / 2, pz + cd / 2, h); MAPA2D.push([px - cw / 2, pz - cd / 2, px + cw / 2, pz + cd / 2, 1]); }
}
function tanqueComb(x, z) { poner(new THREE.CylinderGeometry(3, 3, 6, 20), M.lamina, x, 3, z); poner(new THREE.CylinderGeometry(3.05, 3.05, 0.3, 20), M.cont3, x, 6, z); agregarCaja(x - 3, x + 3, z - 3, z + 3, 6); MAPA2D.push([x - 3, z - 3, x + 3, z + 3, 1]); }
function construirBaseMilitar() {
  poner(plano(MAPA * 2 + 300, MAPA * 2 + 300, 4, 4), M.acera, 0, -0.02, 0, 0, 1, 1, 1, -Math.PI / 2);
  // pista de aterrizaje y calles
  poner(plano(30, MAPA * 2, 10, 10), M.calle, 0, 0.01, 120, 0, 1, 1, 1, -Math.PI / 2, Math.PI / 2);
  MAPA2D.push([-MAPA, 105, MAPA, 135, 5]);
  for (const c of [-144, -48, 48, 144]) { poner(plano(ANCHO_CALLE, MAPA * 2, 10, 10), M.calle, c, 0.008, 0, 0, 1, 1, 1, -Math.PI / 2); poner(plano(ANCHO_CALLE, MAPA * 2, 10, 10), M.calle, 0, 0.009, c === 144 ? 72 : c, 0, 1, 1, 1, -Math.PI / 2, Math.PI / 2); }
  // hangares al lado de la pista
  for (const x of [-200, -150, -100, 60, 110, 200]) hangar(x, 160, 22, 26, Math.PI);
  // cuarteles y oficinas
  for (let i = 0; i < 10; i++) for (let j = 0; j < 10; j++) {
    const cx = centroManzana(i), cz = centroManzana(j);
    if (cz > 90 || Math.hypot(cx - BASE.x, cz - BASE.z) < 5 || ZONAS.some(zn => Math.hypot(cx - zn.x, cz - zn.z) < 5)) continue;
    const q = R();
    if (q < 0.35) { edificio(cx - 7, cz, 10, 24, 1 + Math.floor(R() * 2), R() < 0.2, false); edificio(cx + 8, cz, 10, 24, 1, R() < 0.2, false); }
    else if (q < 0.6) { for (let a = 0; a < 3; a++) for (let b = 0; b < 2; b++) { const x = cx - 8 + a * 8, z = cz - 5 + b * 10; contenedor(x, z, 0); if (R() < 0.4) contenedor(x, z, 0, 2.6); } }
    else if (q < 0.72) { tanqueComb(cx - 7, cz - 7); tanqueComb(cx + 7, cz + 7); cerca(cx - 15, cz - 15, cx + 15, cz - 15); }
    else if (q < 0.86) { for (let k = 0; k < 3; k++) tanque(cx - 10 + k * 10, cz + rr(-4, 4), rr(-0.2, 0.2), R() < 0.4); }
    else { carpa(cx - 6, cz - 5); carpa(cx + 6, cz + 4, 1.5); sacos(cx, cz + 12, 0, 6, 3); caja(cx + 3, cz - 8); }
  }
  // perímetro: cerca, torres y alambre
  for (let k = -MAPA + 10; k < MAPA - 10; k += 40) { torreVigia(k, -MAPA + 8, M.conc); torreVigia(-MAPA + 8, k, M.conc); }
  for (let k = 0; k < 14; k++) alambrada(rr(-200, 200), rr(-200, 80), R() < 0.5 ? 0 : Math.PI / 2, 6);
  for (let k = 0; k < 10; k++) { barrera(rr(-200, 200), rr(-200, 200), rr(0, 3)); }
  construirZonas();
}
/* ---------- zonas de misión (adaptadas a cada mapa) */
function construirZonas() {
  construirBase();
  const z0 = ZONAS[0], z1 = ZONAS[1];
  if (MAPA_ID === "desierto") {
    const mats = [M.toldo1, M.toldo2, M.toldo3];
    for (let i = 0; i < 3; i++) for (let j = 0; j < 3; j++) puesto(z0.x - 7 + i * 7, z0.z - 7 + j * 7, mats[(i + j) % 3]);
    casaAdobe(z0.x - 15, z0.z + 13, 8, 7, 2); casaAdobe(z0.x + 15, z0.z - 13, 9, 7, 1, true); palmera(z0.x + 14, z0.z + 14); tanque(z0.x - 14, z0.z - 14, 0.7);
    // fuerte de adobe para el rehén
    muro(z1.x - 16, z1.z - 16, z1.x + 16, z1.z - 16, 3.2, M.adobe); muro(z1.x - 16, z1.z - 16, z1.x - 16, z1.z + 16, 3.2, M.adobe); muro(z1.x + 16, z1.z - 16, z1.x + 16, z1.z + 16, 3.2, M.adobe);
    muro(z1.x - 16, z1.z + 16, z1.x - 4, z1.z + 16, 3.2, M.adobe); muro(z1.x + 4, z1.z + 16, z1.x + 16, z1.z + 16, 3.2, M.adobe);
    casaAdobe(z1.x - 6, z1.z - 8, 12, 9, 2); casaAdobe(z1.x + 9, z1.z - 9, 7, 7, 1, true); torreVigia(z1.x + 13, z1.z + 13);
  } else if (MAPA_ID === "selva") {
    choza(z0.x - 8, z0.z - 6); choza(z0.x + 8, z0.z + 6, 2); carpa(z0.x + 9, z0.z - 8); carpa(z0.x - 9, z0.z + 8, 1.4); torreVigia(z0.x, z0.z - 14);
    sacos(z0.x, z0.z + 3, 0, 4, 3); caja(z0.x + 2, z0.z - 2); barril(z0.x - 3, z0.z + 1);
    for (let k = -16; k <= 16; k += 1.2) for (const [a, b] of [[k, -16], [-16, k], [16, k]]) poner(new THREE.CylinderGeometry(0.16, 0.18, 3.4, 6), M.troncoS, z1.x + a, 1.7, z1.z + b);
    agregarCaja(z1.x - 16.2, z1.x + 16.2, z1.z - 16.2, z1.z - 15.8, 3.4); agregarCaja(z1.x - 16.2, z1.x - 15.8, z1.z - 16, z1.z + 16, 3.4); agregarCaja(z1.x + 15.8, z1.x + 16.2, z1.z - 16, z1.z + 16, 3.4);
    choza(z1.x - 6, z1.z - 8); choza(z1.x + 8, z1.z - 8); torreVigia(z1.x + 12, z1.z + 12);
  } else if (MAPA_ID === "base") {
    for (let a = 0; a < 4; a++) for (let b = 0; b < 2; b++) { contenedor(z0.x - 12 + a * 8, z0.z - 6 + b * 12, 0); if ((a + b) % 2) contenedor(z0.x - 12 + a * 8, z0.z - 6 + b * 12, 0, 2.6); }
    tanque(z0.x + 14, z0.z + 14, 0.5, false); barrera(z0.x, z0.z + 18, 0);
    cerca(z1.x - 16, z1.z - 16, z1.x + 16, z1.z - 16, 3.5); cerca(z1.x - 16, z1.z - 16, z1.x - 16, z1.z + 16, 3.5); cerca(z1.x + 16, z1.z - 16, z1.x + 16, z1.z + 16, 3.5);
    cerca(z1.x - 16, z1.z + 16, z1.x - 4, z1.z + 16, 3.5); cerca(z1.x + 4, z1.z + 16, z1.x + 16, z1.z + 16, 3.5);
    edificio(z1.x - 6, z1.z - 8, 14, 9, 2, false, false); torreVigia(z1.x + 13, z1.z + 13, M.conc); torreVigia(z1.x - 13, z1.z + 13, M.conc);
  }
  rehenPos = {x: z1.x + 4, z: z1.z + 2};
  sacos(z1.x + 2, z1.z + 10, 0, 4, 3); sacos(z1.x - 9, z1.z + 6, Math.PI / 2, 3.5, 3); caja(z1.x + 10, z1.z + 5); barril(z1.x - 12, z1.z + 12);
  construirHelipuerto();
  for (const s of [-1, 1]) { agregarCaja(-MAPA - 5, MAPA + 5, s * MAPA - 2 + (s > 0 ? 0 : -3), s * MAPA + 2 + (s > 0 ? 3 : 0), 30); agregarCaja(s * MAPA - 2 + (s > 0 ? 0 : -3), s * MAPA + 2 + (s > 0 ? 3 : 0), -MAPA - 5, MAPA + 5, 30); }
  terminarLotes();
}
function construirMundo() {
  if (MAPA_ID === "desierto") construirDesierto();
  else if (MAPA_ID === "selva") construirSelva();
  else if (MAPA_ID === "base") construirBaseMilitar();
  else construirCiudad();
}
function construirCiudad() {
  // suelo, calles, aceras
  poner(plano(MAPA * 2 + 300, MAPA * 2 + 300, 8, 8), M.suelo, 0, -0.02, 0, 0, 1, 1, 1, -Math.PI / 2);
  for (let k = 0; k <= MAPA * 2 / PASO; k++) {
    const c = -MAPA + k * PASO;
    poner(plano(ANCHO_CALLE, MAPA * 2, 10, 10), M.calle, c, 0, 0, 0, 1, 1, 1, -Math.PI / 2);
    poner(plano(ANCHO_CALLE, MAPA * 2, 10, 10), M.calle, 0, 0.005, c, 0, 1, 1, 1, -Math.PI / 2, Math.PI / 2);
  }
  for (let i = 0; i < 10; i++) for (let j = 0; j < 10; j++) {
    const cx = centroManzana(i), cz = centroManzana(j);
    poner(plano(BLOQ, BLOQ, 2, 2), M.acera, cx, 0.03, cz, 0, 1, 1, 1, -Math.PI / 2);
    for (const [a, b, w, d] of [[0, BLOQ / 2, BLOQ, 0.3], [0, -BLOQ / 2, BLOQ, 0.3], [BLOQ / 2, 0, 0.3, BLOQ], [-BLOQ / 2, 0, 0.3, BLOQ]]) poner(cajaUV(w, 0.16, d, 2), M.cornisa, cx + a, 0.08, cz + b);
    const esp = Math.hypot(cx - BASE.x, cz - BASE.z) < 5 || ZONAS.some(zn => Math.hypot(cx - zn.x, cz - zn.z) < 5);
    if (esp) continue;
    const tipo = R();
    if (tipo < 0.22) {            // lote baldío con escombros, árboles y carros
      for (let k = 0; k < 4; k++) escombros(cx + rr(-14, 14), cz + rr(-14, 14), rr(0.8, 1.6));
      for (let k = 0; k < 2; k++) arbol(cx + rr(-15, 15), cz + rr(-15, 15));
      if (R() < 0.6) carroQuemado(cx + rr(-10, 10), cz + rr(-10, 10), rr(0, 3));
      if (R() < 0.5) sacos(cx + rr(-8, 8), cz + rr(-8, 8), rr(0, 3), 3.5, 3);
    } else if (tipo < 0.5) {      // un edificio grande
      const w = rr(18, 28), d = rr(18, 28);
      edificio(cx + rr(-3, 3), cz + rr(-3, 3), w, d, 2 + Math.floor(R() * 5), R() < 0.4, R() < 0.5);
    } else {                      // 2 a 4 edificios
      const n = 2 + Math.floor(R() * 3);
      const pos = [[-1, -1], [1, -1], [-1, 1], [1, 1]].sort(() => R() - 0.5).slice(0, n);
      for (const [a, b] of pos) {
        const w = rr(10, 15), d = rr(10, 15);
        edificio(cx + a * (BLOQ / 2 - w / 2 - 1), cz + b * (BLOQ / 2 - d / 2 - 1), w, d, 1 + Math.floor(R() * 4), R() < 0.4, R() < 0.5);
      }
      if (R() < 0.6) caja(cx + rr(-3, 3), cz + rr(-3, 3), rr(0.8, 1.2));
      if (R() < 0.5) barril(cx + rr(-3, 3), cz + rr(-3, 3));
    }
  }
  // en las calles: carros quemados, barreras, postes, escombros
  for (let k = 0; k <= 10; k++) for (let s = 0; s < 10; s++) {
    const c = -MAPA + k * PASO, t = -MAPA + s * PASO + PASO / 2;
    for (const [x, z, eje] of [[c, t, 0], [t, c, 1]]) {
      if (Math.hypot(x - BASE.x, z - BASE.z) < 26) continue;
      const q = R();
      const off = rr(-2.5, 2.5);
      if (q < 0.3) carroQuemado(eje ? x + rr(-12, 12) : x + off, eje ? z + off : z + rr(-12, 12), (eje ? Math.PI / 2 : 0) + rr(-0.5, 0.5));
      else if (q < 0.42) { const ry = eje ? 0 : Math.PI / 2; barrera(x + (eje ? -1.3 : 0), z + (eje ? 0 : -1.3), ry); barrera(x + (eje ? 1.3 : 0), z + (eje ? 0 : 1.3), ry + 0.2); }
      else if (q < 0.5) escombros(x + (eje ? rr(-10, 10) : off), z + (eje ? off : rr(-10, 10)), rr(0.8, 1.4));
      if (R() < 0.45) poste(x + (eje ? rr(-15, 15) : 5.6), z + (eje ? 5.6 : rr(-15, 15)));
    }
  }
  for (let k = 0; k < 9; k++) { const v = -MAPA + (1 + Math.floor(R() * 9)) * PASO, t = -MAPA + Math.floor(R() * 10) * PASO + PASO / 2; R() < 0.5 ? tanque(v + rr(-2, 2), t, rr(-0.4, 0.4)) : tanque(t, v + rr(-2, 2), Math.PI / 2 + rr(-0.4, 0.4)); }
  for (let k = 0; k < 40; k++) { const v = -MAPA + Math.floor(R() * 11) * PASO, t = rr(-MAPA + 10, MAPA - 10); R() < 0.5 ? crater(v + rr(-2, 2), t, rr(1.5, 2.8)) : crater(t, v + rr(-2, 2), rr(1.5, 2.8)); }
  for (let k = 0; k < 16; k++) { const v = -MAPA + (1 + Math.floor(R() * 9)) * PASO, t = -MAPA + Math.floor(R() * 10) * PASO + PASO / 2; if (Math.hypot(v - BASE.x, t - BASE.z) < 30) continue; R() < 0.5 ? (sacos(v, t, 0, 5, 3), alambrada(v, t - 3, Math.PI / 2, 8)) : (sacos(t, v, Math.PI / 2, 5, 3), alambrada(t - 3, v, 0, 8)); }
  for (let k = 0; k < 70; k++) {   // charcos que reflejan el cielo
    const v = -MAPA + Math.floor(R() * 11) * PASO, t = rr(-MAPA + 10, MAPA - 10), g = new THREE.CircleGeometry(1, 18);
    const [x, z] = R() < 0.5 ? [v + rr(-3.5, 3.5), t] : [t, v + rr(-3.5, 3.5)];
    poner(g, M.charco, x, 0.02, z, 0, rr(0.8, 2.2), rr(0.6, 1.4), 1, -Math.PI / 2, rr(0, 3));
  }
  construirMercado(); construirBodega(); construirZonas();
}
let caja_municion = null, bandera = null;
function construirBase() {
  const {x, z} = BASE;
  // muro de sacos en U
  sacos(x, z - 12, 0, 14, 4); sacos(x - 12, z, Math.PI / 2, 14, 4); sacos(x + 12, z - 4, Math.PI / 2, 8, 4);
  sacos(x - 6, z + 12, 0, 8, 4);
  // carpas
  for (const [a, b] of [[-5, -5], [5, -6]]) {
    const g = new THREE.CylinderGeometry(2.2, 2.2, 5, 3, 1, true); g.rotateZ(Math.PI / 2);
    poner(g, M.lona, x + a, 1.1, z + b, 0, 1, 1, 1);
    agregarCaja(x + a - 2.5, x + a + 2.5, z + b - 1.9, z + b + 1.9, 2.2);
    MAPA2D.push([x + a - 2.5, z + b - 1.9, x + a + 2.5, z + b + 1.9, 3]);
  }
  caja(x + 4, z + 4, 1.1); caja(x + 5.3, z + 4.2, 0.9); barril(x - 4, z + 5); barril(x - 3.3, z + 5.6);
  caja_municion = {x: x + 4.5, z: z + 6};
  poner(cajaUV(1.2, 0.5, 0.6, 1), M.verde, caja_municion.x, 0.25, caja_municion.z);
  poner(new THREE.CylinderGeometry(0.05, 0.05, 8, 6), M.poste, x, 4, z);
  agregarCaja(x - 0.1, x + 0.1, z - 0.1, z + 0.1, 8);
  // bandera negra con dorado (se mueve)
  const cv = document.createElement("canvas"); cv.width = 256; cv.height = 160; const c = cv.getContext("2d");
  c.fillStyle = "#111"; c.fillRect(0, 0, 256, 160); c.strokeStyle = "#c9a24a"; c.lineWidth = 8; c.strokeRect(8, 8, 240, 144);
  c.fillStyle = "#e9c46a"; c.font = "900 64px sans-serif"; c.textAlign = "center"; c.textBaseline = "middle"; c.fillText("LOBO", 128, 84);
  const tb = new THREE.CanvasTexture(cv); tb.colorSpace = THREE.SRGBColorSpace;
  bandera = new THREE.Mesh(new THREE.PlaneGeometry(2.4, 1.5, 12, 4), new THREE.MeshStandardMaterial({map: tb, side: THREE.DoubleSide, roughness: 0.9}));
  bandera.position.set(x + 1.2, 7.1, z); bandera.castShadow = true; escena.add(bandera);
  bandera.userData.base = bandera.geometry.attributes.position.array.slice();
}
function construirMercado() {
  const {x, z} = ZONAS[0];
  const mats = [M.toldo1, M.toldo2, M.toldo3];
  for (let i = 0; i < 4; i++) for (let j = 0; j < 3; j++) if (R() < 0.85) puesto(x - 10 + i * 6.5 + rr(-0.5, 0.5), z - 8 + j * 7 + rr(-0.5, 0.5), mats[(i + j) % 3]);
  edificio(x - 13, z + 14, 10, 6, 2, true, true); edificio(x + 13, z - 14, 9, 7, 3, false, false);
  carroQuemado(x + 12, z + 10, 0.4); barrera(x - 15, z - 4, 0); barrera(x - 15, z - 8, 0.2);
  for (let k = 0; k < 4; k++) caja(x + rr(-14, 14), z + rr(-14, 14), rr(0.8, 1.1));
  sacos(x + 3, z + 15, 0, 4, 3); sacos(x - 4, z - 15, 0, 4, 3);
}
let rehenPos = null;
function construirBodega() {
  const {x, z} = ZONAS[1];
  // muro perimetral con portón al norte (hacia la base)
  muro(x - 16, z - 16, x + 16, z - 16); muro(x - 16, z - 16, x - 16, z + 16); muro(x + 16, z - 16, x + 16, z + 16);
  muro(x - 16, z + 16, x - 4, z + 16); muro(x + 4, z + 16, x + 16, z + 16);
  edificio(x - 6, z - 7, 14, 10, 2, false, false);
  edificio(x + 9, z - 9, 8, 8, 1, true, true);
  caja(x + 11, z + 6.2, 0.8); barril(x + 12, z + 12);
  carroQuemado(x + 8, z + 26, 1.2);
}
let heliPos = null;
function construirHelipuerto() {
  const {x, z} = ZONAS[2];
  heliPos = {x, z};
  const cv = document.createElement("canvas"); cv.width = 256; cv.height = 256; const c = cv.getContext("2d");
  c.fillStyle = "#5c5a55"; c.fillRect(0, 0, 256, 256); c.strokeStyle = "#ddd6c4"; c.lineWidth = 12; c.beginPath(); c.arc(128, 128, 104, 0, 7); c.stroke();
  c.fillStyle = "#ddd6c4"; c.fillRect(78, 60, 22, 136); c.fillRect(156, 60, 22, 136); c.fillRect(78, 117, 100, 22);
  const t = new THREE.CanvasTexture(cv); t.colorSpace = THREE.SRGBColorSpace;
  const m = new THREE.Mesh(new THREE.PlaneGeometry(16, 16), new THREE.MeshStandardMaterial({map: t, roughness: 0.95}));
  m.rotation.x = -Math.PI / 2; m.position.set(x, 0.05, z); m.receiveShadow = true; escena.add(m);
  for (let k = 0; k < 8; k++) { const a = k / 8 * Math.PI * 2 + 0.3; barrera(x + Math.cos(a) * 13, z + Math.sin(a) * 13, -a); }
  sacos(x - 16, z + 4, Math.PI / 2, 4, 3); sacos(x + 16, z - 4, Math.PI / 2, 4, 3);
  caja(x + 9, z + 9); caja(x - 9, z - 9); barril(x - 9, z + 9);
}

/* ============================================================ arma (procedural) */
const MAT_ARMA = new THREE.MeshStandardMaterial({map: T.metal, color: 0x1c1c1b, roughness: 0.55, metalness: 0.35, envMapIntensity: 0.35});
const MAT_ARMA2 = new THREE.MeshStandardMaterial({color: 0x3a372f, roughness: 0.85, metalness: 0.1, envMapIntensity: 0.4});
const MAT_MADERA_ARMA = new THREE.MeshStandardMaterial({map: T.madera, color: 0x7a5a3a, roughness: 0.7});
const MAT_VERDE_ARMA = new THREE.MeshStandardMaterial({color: 0x3d4a2c, roughness: 0.75, metalness: 0.2});
// cad: segundos entre tiros · dmg: daño · mag: cargador · res: reserva · disp: dispersión (cadera / mira) · zoom: campo de visión al apuntar
const ARMAS = [
  {id: "rifle", n: "Rifle de asalto", cad: 0.1, auto: 1, dmg: [28, 36], cab: 100, mag: 30, res: 240, disp: 0.022, dispA: 0.004, rec: 0.011, zoom: 42, recT: 2.1, ads: 0.128, son: [3200, 0.22, 0.55]},
  {id: "subfusil", n: "Subfusil", cad: 0.062, auto: 1, dmg: [17, 23], cab: 60, mag: 35, res: 280, disp: 0.03, dispA: 0.008, rec: 0.006, zoom: 50, recT: 1.7, ads: 0.115, son: [4400, 0.14, 0.42]},
  {id: "escopeta", n: "Escopeta", cad: 0.85, auto: 0, dmg: [13, 17], cab: 22, mag: 7, res: 56, perd: 9, rango: 45, disp: 0.075, dispA: 0.055, rec: 0.05, zoom: 55, recT: 2.6, ads: 0.085, son: [1700, 0.45, 0.85]},
  {id: "francotirador", n: "Francotirador", cad: 1.25, auto: 0, dmg: [92, 110], cab: 250, mag: 5, res: 40, rango: 450, disp: 0.07, dispA: 0, rec: 0.05, zoom: 13, mira: 1, recT: 2.8, ads: 0.14, son: [2500, 0.65, 0.9]},
  {id: "pistola", n: "Pistola", cad: 0.15, auto: 0, dmg: [24, 30], cab: 90, mag: 12, res: 96, disp: 0.018, dispA: 0.006, rec: 0.02, zoom: 55, recT: 1.4, ads: 0.075, son: [3900, 0.15, 0.45]},
  {id: "ametralladora", n: "Ametralladora", cad: 0.075, auto: 1, dmg: [30, 38], cab: 100, mag: 100, res: 300, disp: 0.034, dispA: 0.012, rec: 0.009, zoom: 45, recT: 3.8, lento: 0.75, ads: 0.13, son: [2400, 0.26, 0.62]},
  {id: "lanzagranadas", n: "Lanzagranadas", cad: 0.9, auto: 0, proy: "lanza", mag: 1, res: 12, rec: 0.06, zoom: 50, recT: 1.8, ads: 0.11, son: [500, 0.35, 0.7]},
  {id: "granada", n: "Granadas", cad: 0.9, auto: 0, proy: "granada", mag: 1, res: 6, rec: 0, zoom: 70, recT: 0.5, ads: 0.05, son: null},
];
const ARMA = Object.fromEntries(ARMAS.map(a => [a.id, a]));
function crearArma(id = "rifle") {   // mira hacia +Z, empuñadura en el origen
  const g = new THREE.Group();
  const p = (geo, mat, x, y, z, rx = 0) => { const m = new THREE.Mesh(geo, mat); m.position.set(x, y, z); m.rotation.x = rx; m.castShadow = true; g.add(m); return m; };
  const B = (w, h, d) => new THREE.BoxGeometry(w, h, d), C = (r, l, n = 8) => new THREE.CylinderGeometry(r, r, l, n);
  let boca = 0.93, bocaY = 0.05;
  if (id === "rifle") {
    p(B(0.06, 0.09, 0.42), MAT_ARMA, 0, 0.04, 0.12); p(B(0.07, 0.07, 0.3), MAT_ARMA2, 0, 0.045, 0.45);
    p(C(0.012, 0.32), MAT_ARMA, 0, 0.05, 0.72, Math.PI / 2); p(C(0.02, 0.07), MAT_ARMA, 0, 0.05, 0.89, Math.PI / 2);
    p(B(0.045, 0.16, 0.08), MAT_ARMA, 0, -0.07, 0.22, -0.25); p(B(0.04, 0.12, 0.05), MAT_ARMA2, 0, -0.06, 0.0, 0.3);
    p(B(0.05, 0.1, 0.28), MAT_ARMA2, 0, 0.0, -0.2); p(B(0.025, 0.02, 0.36), MAT_ARMA, 0, 0.095, 0.2);
    g.userData.mira = p(C(0.022, 0.13, 10), MAT_ARMA, 0, 0.125, 0.14, Math.PI / 2);
    for (let k = 0; k < 6; k++) p(B(0.075, 0.012, 0.025), MAT_ARMA, 0, 0.082, 0.33 + k * 0.045);
    p(B(0.03, 0.025, 0.04), MAT_ARMA, 0, 0.11, 0.58); p(C(0.014, 0.05), MAT_ARMA2, 0, -0.035, 0.38, Math.PI / 2 - 0.4); p(B(0.052, 0.035, 0.1), MAT_ARMA2, 0, -0.045, -0.33);
  } else if (id === "subfusil") {
    p(B(0.055, 0.085, 0.3), MAT_ARMA, 0, 0.04, 0.1); p(C(0.026, 0.22, 10), MAT_ARMA, 0, 0.045, 0.38, Math.PI / 2);   // silenciador
    p(B(0.035, 0.2, 0.05), MAT_ARMA, 0, -0.09, 0.17, -0.12); p(B(0.04, 0.11, 0.05), MAT_ARMA2, 0, -0.055, 0.0, 0.3);
    p(B(0.012, 0.05, 0.22), MAT_ARMA, 0.02, 0.03, -0.14); p(B(0.012, 0.05, 0.22), MAT_ARMA, -0.02, 0.03, -0.14); p(B(0.05, 0.07, 0.02), MAT_ARMA, 0, 0.03, -0.25);
    g.userData.mira = p(B(0.03, 0.04, 0.05), MAT_ARMA, 0, 0.11, 0.08); boca = 0.5; bocaY = 0.045;
  } else if (id === "escopeta") {
    p(B(0.055, 0.08, 0.3), MAT_ARMA, 0, 0.03, 0.08); p(C(0.016, 0.6), MAT_ARMA, 0, 0.055, 0.5, Math.PI / 2); p(C(0.014, 0.5), MAT_ARMA, 0, 0.018, 0.45, Math.PI / 2);
    p(C(0.024, 0.16, 10), MAT_MADERA_ARMA, 0, 0.018, 0.4, Math.PI / 2);   // corredera
    p(B(0.045, 0.11, 0.06), MAT_MADERA_ARMA, 0, -0.05, -0.02, 0.35); p(B(0.05, 0.11, 0.32), MAT_MADERA_ARMA, 0, -0.01, -0.24, 0.08);
    g.userData.mira = p(B(0.01, 0.015, 0.01), MAT_ARMA, 0, 0.075, 0.78); boca = 0.81; bocaY = 0.055;
  } else if (id === "francotirador") {
    p(B(0.06, 0.08, 0.38), MAT_VERDE_ARMA, 0, 0.03, 0.1); p(C(0.014, 0.62), MAT_ARMA, 0, 0.05, 0.6, Math.PI / 2); p(C(0.024, 0.08), MAT_ARMA, 0, 0.05, 0.93, Math.PI / 2);
    g.userData.mira = p(C(0.03, 0.32, 12), MAT_ARMA, 0, 0.125, 0.1, Math.PI / 2); p(C(0.038, 0.06, 12), MAT_ARMA, 0, 0.125, 0.27, Math.PI / 2); p(C(0.034, 0.05, 12), MAT_ARMA, 0, 0.125, -0.06, Math.PI / 2);
    p(B(0.04, 0.1, 0.06), MAT_ARMA, 0, -0.07, 0.12); p(B(0.06, 0.13, 0.38), MAT_VERDE_ARMA, 0, -0.02, -0.25); p(C(0.012, 0.06), MAT_ARMA, 0.045, 0.06, 0.02, 0);
    for (const sx of [-1, 1]) { const b = p(C(0.008, 0.22), MAT_ARMA, sx * 0.04, -0.06, 0.62); b.rotation.z = sx * 0.4; }
    boca = 0.97;
  } else if (id === "pistola") {
    p(B(0.032, 0.04, 0.2), MAT_ARMA, 0, 0.05, 0.08); p(B(0.03, 0.03, 0.18), MAT_ARMA2, 0, 0.018, 0.07);
    p(B(0.03, 0.12, 0.05), MAT_ARMA2, 0, -0.04, -0.005, 0.25); g.userData.mira = p(B(0.008, 0.01, 0.01), MAT_ARMA, 0, 0.075, 0.17); boca = 0.19; bocaY = 0.055;
  } else if (id === "ametralladora") {
    p(B(0.08, 0.11, 0.45), MAT_ARMA, 0, 0.04, 0.1); p(C(0.016, 0.5), MAT_ARMA, 0, 0.05, 0.55, Math.PI / 2); p(C(0.028, 0.3, 10), MAT_ARMA2, 0, 0.05, 0.45, Math.PI / 2);
    p(B(0.11, 0.12, 0.14), MAT_VERDE_ARMA, -0.06, -0.06, 0.12); p(B(0.04, 0.12, 0.05), MAT_ARMA2, 0, -0.07, -0.02, 0.3); p(B(0.06, 0.12, 0.28), MAT_ARMA2, 0, 0.0, -0.25);
    p(B(0.02, 0.05, 0.16), MAT_ARMA, 0, 0.12, 0.12); g.userData.mira = p(B(0.03, 0.03, 0.06), MAT_ARMA, 0, 0.11, 0.0);
    for (const sx of [-1, 1]) { const b = p(C(0.009, 0.26), MAT_ARMA, sx * 0.05, -0.07, 0.7); b.rotation.z = sx * 0.35; }
    boca = 0.81;
  } else if (id === "lanzagranadas") {
    p(C(0.045, 0.62, 14), MAT_VERDE_ARMA, 0, 0.06, 0.2, Math.PI / 2); p(C(0.052, 0.06, 14), MAT_ARMA, 0, 0.06, 0.5, Math.PI / 2);
    p(B(0.04, 0.12, 0.05), MAT_ARMA2, 0, -0.04, 0.0, 0.3); p(B(0.04, 0.1, 0.05), MAT_ARMA2, 0, -0.03, 0.26, 0.2); p(B(0.05, 0.08, 0.2), MAT_ARMA2, 0, 0.02, -0.2);
    g.userData.mira = p(B(0.02, 0.05, 0.03), MAT_ARMA, 0, 0.12, 0.12); boca = 0.53; bocaY = 0.06;
  } else {   // granada en la mano
    g.userData.mira = p(new THREE.SphereGeometry(0.04, 10, 8), MAT_VERDE_ARMA, 0, 0.02, 0.05); p(C(0.012, 0.04), MAT_ARMA, 0, 0.07, 0.05); boca = 0.06; bocaY = 0.02;
  }
  const b = new THREE.Object3D(); b.position.set(0, bocaY, boca); g.add(b); g.userData.boca = b;
  return g;
}
const crearRifle = () => crearArma("rifle");
// destello del disparo
const texDestello = (() => {
  const cv = document.createElement("canvas"); cv.width = cv.height = 64; const c = cv.getContext("2d");
  const gr = c.createRadialGradient(32, 32, 0, 32, 32, 32); gr.addColorStop(0, "rgba(255,250,220,1)"); gr.addColorStop(0.25, "rgba(255,200,90,.9)"); gr.addColorStop(1, "rgba(255,120,20,0)");
  c.fillStyle = gr; c.fillRect(0, 0, 64, 64); return new THREE.CanvasTexture(cv);
})();
function crearDestello() {
  const s = new THREE.Sprite(new THREE.SpriteMaterial({map: texDestello, blending: THREE.AdditiveBlending, depthWrite: false, transparent: true}));
  s.scale.setScalar(0.35); s.visible = false; return s;
}

/* ============================================================ personajes */
let SOLDADO = null, ANIMS = null;
const huesoN = ["mixamorigRightArm", "mixamorigRightForeArm", "mixamorigRightHand", "mixamorigLeftArm", "mixamorigLeftForeArm", "mixamorigLeftHand", "mixamorigSpine2", "mixamorigHead"];
const RAG_H = ["Spine", "Spine1", "Spine2", "Neck", "Head", "LeftArm", "LeftForeArm", "RightArm", "RightForeArm", "LeftUpLeg", "LeftLeg", "RightUpLeg", "RightLeg"];
class Personaje {
  constructor(tinte = null, conArma = true) {
    this.raiz = new THREE.Group();
    this.modelo = SkeletonUtils.clone(SOLDADO);
    this.modelo.rotation.y = Math.PI;                 // el soldado viene mirando a -Z
    this.raiz.add(this.modelo);
    this.modelo.traverse(o => {
      if (o.isMesh) { o.castShadow = true; o.receiveShadow = false; o.frustumCulled = false; if (tinte) { o.material = o.material.clone(); o.material.color.multiply(new THREE.Color(tinte)); } }
    });
    this.h = {}; this.hh = {};
    this.modelo.traverse(o => { if (huesoN.includes(o.name)) this.h[o.name] = o; if (o.isBone) this.hh[o.name.replace("mixamorig", "")] = o; });
    this.mixer = new THREE.AnimationMixer(this.modelo);
    this.acc = {quieto: this.mixer.clipAction(ANIMS[0]), caminar: this.mixer.clipAction(ANIMS[3]), correr: this.mixer.clipAction(ANIMS[1])};
    for (const a of Object.values(this.acc)) { a.play(); a.setEffectiveWeight(0); }
    this.acc.quieto.setEffectiveWeight(1);
    this.pesos = {quieto: 1, caminar: 0, correr: 0};
    this.conArma = conArma;
    if (conArma) { this.rifle = crearRifle(); this.raiz.add(this.rifle); this.destello = crearDestello(); this.rifle.userData.boca.add(this.destello); }
    this.apunte = 0;       // inclinación del arma (radianes)
    this.fase = Ralea() * 10;
    this.agache = 0; this.agacheObj = 0;     // 0 de pie · 1 agachado
    this.golpe = 0; this.golpeLado = 1;      // sacudida al recibir un tiro
    this.recarga = 0;                        // 0..1 progreso del cambio de cargador (0 = no recarga)
    this.giro = 0; this.rel = 0;             // dirección de las piernas respecto al torso
    this.rag = null;
  }
  // vel en m/s → mezcla de animaciones; rel = ángulo del movimiento respecto a donde mira
  animar(dt, vel, rel = 0) {
    if (this.rag) return;
    const obj = vel < 0.25 ? "quieto" : vel < 3.6 ? "caminar" : "correr";
    for (const k in this.pesos) { this.pesos[k] = lerp(this.pesos[k], k === obj ? 1 : 0, Math.min(1, dt * 8)); this.acc[k].setEffectiveWeight(this.pesos[k]); }
    // de espaldas: la animación corre al revés y las piernas giran lo que falta
    let a = rel, atras = false;
    if (vel > 0.25) { if (a > Math.PI / 2 + 0.2) { a -= Math.PI; atras = true; } else if (a < -Math.PI / 2 - 0.2) { a += Math.PI; atras = true; } } else a = 0;
    this.giro = lerp(this.giro, clamp(a, -1.25, 1.25), Math.min(1, dt * 8));
    const s = atras ? -1 : 1;
    this.acc.caminar.timeScale = s * clamp(vel / 1.6, 0.6, 1.8); this.acc.correr.timeScale = s * clamp(vel / 5, 0.8, 1.3);
    this.agache = lerp(this.agache, this.agacheObj, Math.min(1, dt * 9));
    this.mixer.update(dt);
    this.poseCuerpo(dt);
    this.raiz.updateMatrixWorld(true);
    if (this.conArma) this.poseArma();
  }
  poseCuerpo(dt) {
    const H = this.hh, k = this.agache, g = this.giro;
    // piernas hacia donde camina, torso hacia donde apunta
    if (Math.abs(g) > 0.01) { H.Hips.rotation.y += g; H.Spine.rotation.y -= g * 0.45; H.Spine1.rotation.y -= g * 0.3; H.Spine2.rotation.y -= g * 0.25; }
    // agachado
    this.modelo.position.y = -0.46 * k;
    if (k > 0.01) {
      for (const l of ["Left", "Right"]) { H[l + "UpLeg"].rotation.x -= 1.3 * k; H[l + "Leg"].rotation.x += 2.05 * k; H[l + "Foot"].rotation.x -= 0.55 * k; }
      H.Spine.rotation.x += 0.22 * k;
    }
    // sacudida por impacto
    if (this.golpe > 0) {
      this.golpe = Math.max(0, this.golpe - dt);
      const s = Math.sin((1 - this.golpe / 0.32) * Math.PI) * 0.4;
      H.Spine1.rotation.x -= s; H.Spine2.rotation.z += s * 0.5 * this.golpeLado; H.Head.rotation.x -= s * 0.8;
    }
  }
  sacudir() { this.golpe = 0.32; this.golpeLado = Ralea() < 0.5 ? -1 : 1; }
  // brazos sosteniendo el rifle (se sobreescribe la animación)
  poseArma() {
    const p = this.apunte, cp = Math.cos(p), sp = Math.sin(p), b = -0.46 * this.agache;
    const piv = [0, 1.42 + b, 0];
    const L = (x, y, z) => { y += b; const yy = y - piv[1], zz = z - piv[2]; return _v1.set(x, piv[1] + yy * cp + zz * sp, piv[2] - yy * sp + zz * cp); };
    const r = this.recarga > 0 ? Math.sin(Math.min(1, this.recarga) * Math.PI) : 0;
    this.rifle.position.copy(L(-0.12, 1.4 - r * 0.12, 0.2 - r * 0.05));
    this.rifle.rotation.set(-p + r * 0.35, 0, r * 0.5);
    this.alinear("mixamorigRightArm", "mixamorigRightForeArm", L(-0.3, 1.15, 0.05));
    this.alinear("mixamorigRightForeArm", "mixamorigRightHand", L(-0.13, 1.32 - r * 0.12, 0.2 - r * 0.05));
    this.alinear("mixamorigLeftArm", "mixamorigLeftForeArm", L(0.12 + r * 0.05, 1.12 - r * 0.1, 0.22 - r * 0.1));
    // en la recarga la mano izquierda baja al cinturón y vuelve con el cargador
    const lx = lerp(-0.1, 0.16, r), ly = lerp(1.38, 0.98, r), lz = lerp(0.55, 0.12, r);
    this.alinear("mixamorigLeftForeArm", "mixamorigLeftHand", L(lx, ly, lz));
  }
  alinear(nB, nC, puntoLocal) {
    const b = this.h[nB], c = this.h[nC]; if (!b || !c) return;
    const meta = this.raiz.localToWorld(_v2.copy(puntoLocal));
    b.getWorldPosition(_v3); c.getWorldPosition(_v4);
    const act = _v4.sub(_v3).normalize(), des = meta.sub(_v3).normalize();
    _q1.setFromUnitVectors(act, des);
    b.getWorldQuaternion(_q2); _q2.premultiply(_q1);
    b.parent.getWorldQuaternion(_q3).invert();
    b.quaternion.copy(_q3.multiply(_q2));
    b.updateMatrixWorld(true);
  }
  // ── muñeco de trapo: el cuerpo cae con gravedad, rebota y las articulaciones quedan sueltas ──
  iniciarRag(fuerza = 1, adelante = false) {
    const huesos = RAG_H.map(n => {
      const o = this.hh[n];
      const blando = n.includes("Arm") ? 1.4 : n.includes("Leg") ? 0.9 : 0.55;
      const meta = new THREE.Vector3(raleaE(-0.6, 0.6), raleaE(-0.5, 0.5), raleaE(-0.9, 0.9)).multiplyScalar(blando);
      if (n.endsWith("Leg") && !n.includes("Up")) meta.x = raleaE(0.4, 1.3);         // rodillas dobladas
      if (n.includes("UpLeg")) meta.x = raleaE(-0.9, -0.2);
      if (n === "Head" || n === "Neck") meta.x = raleaE(-0.5, 0.6);
      return {o, base: o.quaternion.clone(), a: new THREE.Vector3(), v: new THREE.Vector3(raleaE(-3, 3), raleaE(-3, 3), raleaE(-3, 3)).multiplyScalar(fuerza), meta};
    });
    this.rag = {ang: 0, w: (adelante ? -1 : 1) * (1.2 + fuerza * 1.6), dir: adelante ? -1 : 1, quieto: false, huesos, giro: raleaE(-1, 1) * fuerza, rebotes: 0};
    if (this.conArma) this.rifle.visible = false;
  }
  actualizarRag(dt, enAire = false) {
    const R = this.rag; if (!R || R.quieto) return;
    const lim = Math.PI / 2 * 0.97;
    // péndulo invertido: entre más inclinado, más rápido cae
    R.w += R.dir * (2.5 + 13 * Math.abs(Math.sin(R.ang))) * dt;
    R.ang += R.w * dt;
    if (!enAire && Math.abs(R.ang) >= lim) {
      R.ang = R.dir * lim;
      if (Math.abs(R.w) > 1.2 && R.rebotes < 2) { R.w = -R.w * 0.28; R.rebotes++; for (const h of R.huesos) h.v.addScalar(raleaE(-1, 1) * 9); }
      else R.w = 0;
    }
    if (enAire) this.raiz.rotation.y += R.giro * dt * 4;
    this.modelo.rotation.x = -R.ang;
    const k = Math.min(1, Math.abs(R.ang) / lim);
    this.modelo.position.y = 0.13 * k;
    // articulaciones: resortes flojos hacia una postura floja (rebotan al golpear el suelo)
    let mov = Math.abs(R.w);
    for (const h of R.huesos) {
      const meta = _v5.copy(h.meta).multiplyScalar(0.35 + 0.65 * k);
      h.v.addScaledVector(_v4.subVectors(meta, h.a), 38 * dt).multiplyScalar(Math.exp(-5.5 * dt));
      h.a.addScaledVector(h.v, dt);
      h.o.quaternion.copy(h.base).multiply(_q1.setFromEuler(_e1.set(h.a.x, h.a.y, h.a.z)));
      mov += h.v.length() * 0.1;
    }
    if (k >= 0.99 && mov < 0.05 && !enAire) R.quieto = true;
  }
  revivir() { this.rag = null; this.modelo.rotation.x = 0; this.modelo.position.y = 0; if (this.conArma) this.rifle.visible = true; }
  bocaMundo(v) { return this.rifle.userData.boca.getWorldPosition(v); }
  ponerArma(id) {
    if (!this.conArma) return;
    this.raiz.remove(this.rifle); this.rifle = crearArma(id); this.raiz.add(this.rifle);
    this.rifle.userData.boca.add(this.destello);
  }
}
const _e1 = new THREE.Euler();
const _v1 = new THREE.Vector3(), _v2 = new THREE.Vector3(), _v3 = new THREE.Vector3(), _v4 = new THREE.Vector3(), _v5 = new THREE.Vector3();
const _q1 = new THREE.Quaternion(), _q2 = new THREE.Quaternion(), _q3 = new THREE.Quaternion();

/* ============================================================ efectos */
const trazas = [];
const matTraza = new THREE.LineBasicMaterial({color: 0xffe7a0, transparent: true, opacity: 0.85, blending: THREE.AdditiveBlending, depthWrite: false});
for (let i = 0; i < 24; i++) { const g = new THREE.BufferGeometry().setFromPoints([new THREE.Vector3(), new THREE.Vector3()]); const l = new THREE.Line(g, matTraza); l.visible = false; l.frustumCulled = false; escena.add(l); trazas.push({l, t: 0}); }
let iTraza = 0;
function traza(a, b) { const z = trazas[iTraza++ % trazas.length]; const p = z.l.geometry.attributes.position; p.setXYZ(0, a.x, a.y, a.z); p.setXYZ(1, b.x, b.y, b.z); p.needsUpdate = true; z.l.visible = true; z.t = 0.05; }
const parts = [];
const texPolvo = (() => { const cv = document.createElement("canvas"); cv.width = cv.height = 32; const c = cv.getContext("2d"); const g = c.createRadialGradient(16, 16, 0, 16, 16, 16); g.addColorStop(0, "rgba(255,255,255,1)"); g.addColorStop(1, "rgba(255,255,255,0)"); c.fillStyle = g; c.fillRect(0, 0, 32, 32); return new THREE.CanvasTexture(cv); })();
for (let i = 0; i < 70; i++) { const s = new THREE.Sprite(new THREE.SpriteMaterial({map: texPolvo, transparent: true, depthWrite: false})); s.visible = false; escena.add(s); parts.push({s, v: new THREE.Vector3(), t: 0, vida: 1, crece: 1}); }
let iPart = 0;
function chispa(p, n, tipo) {
  const cols = {polvo: 0xb7ab96, sangre: 0x7a0c0c, chispa: 0xffc870, humo: 0x555049};
  for (let k = 0; k < n; k++) {
    const q = parts[iPart++ % parts.length];
    q.s.position.copy(p); q.s.visible = true; q.s.material.color.setHex(cols[tipo]);
    q.s.material.blending = tipo === "chispa" ? THREE.AdditiveBlending : THREE.NormalBlending;
    q.v.set(raleaE(-1, 1), raleaE(0.3, 1.5), raleaE(-1, 1)).multiplyScalar(tipo === "chispa" ? 4 : tipo === "humo" ? 0.6 : 1.6);
    q.vida = q.t = tipo === "humo" ? 2.5 : tipo === "chispa" ? 0.25 : 0.6;
    q.crece = tipo === "humo" ? 2.2 : 1; q.s.scale.setScalar(tipo === "chispa" ? 0.08 : tipo === "humo" ? 1 : 0.25);
    q.s.material.opacity = tipo === "humo" ? 0.5 : 0.9;
  }
}
function actualizarEfectos(dt) {
  for (const z of trazas) if (z.l.visible && (z.t -= dt) <= 0) z.l.visible = false;
  for (const q of parts) if (q.s.visible) {
    q.t -= dt; if (q.t <= 0) { q.s.visible = false; continue; }
    q.s.position.addScaledVector(q.v, dt); q.v.y -= (q.crece > 1 ? -0.3 : 6) * dt;
    q.s.scale.multiplyScalar(1 + (q.crece - 1) * dt); q.s.material.opacity = (q.crece > 1 ? 0.5 : 0.9) * q.t / q.vida;
  }
}
// humo de incendios en la ciudad
const fuegos = [];
function sembrarHumo() { const r2 = semilla(77); for (let k = 0; k < 10; k++) fuegos.push({p: new THREE.Vector3((r2() - 0.5) * 400, 1, (r2() - 0.5) * 400), t: 0}); }

// hoyos de bala en paredes
const texHoyo = (() => { const t = cargadorT.load(tHoyo); t.colorSpace = THREE.SRGBColorSpace; return t; })();
const matHoyo = new THREE.MeshStandardMaterial({map: texHoyo, transparent: true, depthWrite: false, polygonOffset: true, polygonOffsetFactor: -4, roughness: 1});
const hoyos = []; let iHoyo = 0;
const geoHoyo = new THREE.PlaneGeometry(0.14, 0.14);
function hoyo(p, n) {
  let m = hoyos[iHoyo % 90];
  if (!m) { m = new THREE.Mesh(geoHoyo, matHoyo); m.receiveShadow = true; escena.add(m); hoyos.push(m); }
  iHoyo++;
  m.position.copy(p).addScaledVector(n, 0.012); m.lookAt(_v4.copy(m.position).add(n)); m.rotateZ(Ralea() * 6); m.scale.setScalar(raleaE(0.7, 1.3));
}
// partículas de polvo flotando cerca del jugador
const polvo = (() => {
  const n = 900, g = new THREE.BufferGeometry(), p = new Float32Array(n * 3);
  for (let i = 0; i < n; i++) { p[i * 3] = raleaE(-50, 50); p[i * 3 + 1] = raleaE(0, 9); p[i * 3 + 2] = raleaE(-50, 50); }
  g.setAttribute("position", new THREE.BufferAttribute(p, 3));
  const m = new THREE.Points(g, new THREE.PointsMaterial({map: texPolvo, color: 0xe8d8b8, size: 0.09, transparent: true, opacity: 0.55, depthWrite: false}));
  m.frustumCulled = false; escena.add(m); return m;
})();
// columnas de humo grandes en el horizonte
const columnas = [];
function crearColumnas() {
  const mat = new THREE.SpriteMaterial({map: texPolvo, color: 0x2e2a26, transparent: true, opacity: 0.5, depthWrite: false, fog: true});
  const r2 = semilla(91);
  for (let k = 0; k < 7; k++) {
    const x = (r2() - 0.5) * 420, z = (r2() - 0.5) * 420, g = new THREE.Group(); g.position.set(x, 0, z); escena.add(g);
    for (let j = 0; j < 14; j++) { const s = new THREE.Sprite(mat.clone()); s.userData = {f: j / 14, v: 0.5 + r2() * 0.5, d: r2() * 6}; g.add(s); }
    columnas.push(g);
  }
}
function actualizarColumnas(dt, t) {
  for (const g of columnas) for (const s of g.children) {
    const u = s.userData; u.f = (u.f + dt * 0.02 * u.v) % 1;
    const y = u.f * 60, w = 4 + u.f * 22;
    s.position.set(Math.sin(t * 0.1 + u.d) * u.f * 6 + u.f * 14, y + 2, Math.cos(u.d) * u.f * 4);
    s.scale.set(w, w, 1); s.material.opacity = 0.55 * Math.sin(u.f * Math.PI) * (1 - u.f * 0.4);
    s.material.color.setScalar(u.f < 0.08 ? 0.5 : 0.18 + u.f * 0.15);
  }
}

/* ============================================================ sonido */
let AC = null, ruidoB = null, mezcla = null;
function iniciarAudio() {
  if (AC || AJ.sonido !== "1") return;
  try {
    AC = new (window.AudioContext || window.webkitAudioContext)();
    mezcla = AC.createGain(); mezcla.gain.value = 0.8; mezcla.connect(AC.destination);
    ruidoB = AC.createBuffer(1, AC.sampleRate, AC.sampleRate); const d = ruidoB.getChannelData(0); for (let i = 0; i < d.length; i++) d[i] = Math.random() * 2 - 1;
    // viento de fondo
    cargarSonidos();
    if (false) { const ll = AC.createBufferSource(); ll.buffer = ruidoB; ll.loop = true; const fl = AC.createBiquadFilter(); fl.type = "highpass"; fl.frequency.value = 1200; const gl = AC.createGain(); gl.gain.value = 0.13; ll.connect(fl).connect(gl).connect(mezcla); ll.start(); }
  } catch (e) { AC = null; }
}
/* ---------- motor de sonidos grabados (muestras) con posición en el espacio */
const BUF = {};
let musicaT = null, musicaC = null, ambiente = null, lluviaS = null;
async function cargarSonidos() {
  for (const [k, u8] of Object.entries(SND)) { try { BUF[k] = await AC.decodeAudioData(u8.buffer.slice(u8.byteOffset, u8.byteOffset + u8.byteLength)); } catch (e) {} }
  ambiente = tocar(MAPA_ID === "selva" ? "selva" : "viento", {vol: MAPA_ID === "selva" ? 0.35 : 0.25, loop: true});
  if (LLUVIA) lluviaS = tocar("lluvia", {vol: 0.4, loop: true});
  if (AJ.musica === "1") { musicaT = tocar("musica_tension", {vol: 0.18, loop: true}); musicaC = tocar("musica_combate", {vol: 0, loop: true}); }
}
function tocar(nombre, o = {}) {
  const b = BUF[nombre]; if (!AC || !b || AJ.sonido !== "1") return null;
  const s = AC.createBufferSource(); s.buffer = b; s.loop = !!o.loop; s.playbackRate.value = o.rate || 1;
  let n = s; const g = AC.createGain(); g.gain.value = o.vol ?? 1;
  if (o.lp) { const f = AC.createBiquadFilter(); f.type = "lowpass"; f.frequency.value = o.lp; n.connect(f); n = f; }
  if (o.pan && AC.createStereoPanner) { const pn = AC.createStereoPanner(); pn.pan.value = o.pan; n.connect(pn); n = pn; }
  n.connect(g).connect(mezcla);
  if (o.dur) s.start(0, o.desde || 0, o.dur); else s.start(0, o.desde || 0);
  return {s, g};
}
// suena en un punto del mundo: volumen, filtro y lado según dónde está
function tocarEn(nombre, p, o = {}) {
  const d = p.distanceTo(camara.position), alc = o.alcance || 120;
  if (d > alc * 1.6) return null;
  camara.getWorldDirection(_dA); _rA.set(-_dA.z, 0, _dA.x).normalize();
  _pA.subVectors(p, camara.position).normalize();
  return tocar(nombre, {...o, vol: (o.vol ?? 1) * clamp(1 - d / (alc * 1.6), 0.03, 1) / (1 + d / 25), lp: d > 12 ? Math.max(700, 9000 - d * 70) : null, pan: clamp(_pA.dot(_rA), -1, 1) * 0.75});
}
const _dA = new THREE.Vector3(), _rA = new THREE.Vector3(), _pA = new THREE.Vector3();
const SONIDO_ARMA = {rifle: "rifle", subfusil: "subfusil", escopeta: "escopeta", francotirador: "franco", pistola: "pistola", ametralladora: "ametra", lanzagranadas: "lanza"};
let tVoz = 0;
function voz(nombre, p, texto) {   // gritos de los enemigos (con espera para que no hablen todos a la vez)
  if (tVoz > 0) return; tVoz = 2.5;
  tocarEn(nombre + "_" + Math.floor(Ralea() * 2), p, {vol: 1.4, alcance: 60});
}
let tRadio = 0;
function radio(nombre, texto) {
  tocar(nombre, {vol: 1.1});
  const r = $("#radio"); r.innerHTML = "<b>HALCÓN</b>" + texto; r.classList.remove("oculto"); tRadio = Math.max(3.5, texto.length / 14);
}
let tPaso = 0;
function sonidosJugador(dt) {
  if (!AC) return;
  if (tVoz > 0) tVoz -= dt; if (tGranadaE > 0) tGranadaE -= dt;
  if (tRadio > 0 && (tRadio -= dt) <= 0) $("#radio").classList.add("oculto");
  if (J.enSuelo && J.vel > 0.6 && !J.muerto) {
    tPaso -= dt * J.vel;
    if (tPaso <= 0) { tPaso = J.vel > 4.5 ? 1.25 : 0.9; tocar(MAPA_ID === "selva" || MAPA_ID === "desierto" ? "pasos_tierra" : "pasos", {desde: Math.floor(Ralea() * 4) * 0.5, dur: 0.18, vol: J.agachado ? 0.25 : 0.55, rate: raleaE(0.9, 1.1)}); }
  }
  // música: tensión o combate según si te están atacando
  if (musicaC && AJ.musica !== "1") { musicaC.g.gain.value = 0; musicaT.g.gain.value = 0; }
  else if (musicaC) {
    const peleando = ENEMIGOS.some(e => e.estado === "combate" && e.pos.distanceTo(J.pos) < 70);
    musicaC.g.gain.value = lerp(musicaC.g.gain.value, peleando ? 0.26 : 0, Math.min(1, dt * 0.8));
    musicaT.g.gain.value = lerp(musicaT.g.gain.value, peleando ? 0.05 : 0.16, Math.min(1, dt * 0.8));
  }
}
function sonido(tipo, dist = 0, extra = null) {
  if (BUF.rifle) {   // con muestras cargadas
    if (tipo === "disparo") { if (!dist) { const A = armaAct(); return tocar(SONIDO_ARMA[A.id] || "rifle", {rate: raleaE(0.95, 1.05), vol: 0.9}); } return; }
    if (tipo === "explosion") return tocar(dist < 70 ? "explosion" : "explosion_lejos", {vol: clamp(1.6 - dist / 120, 0.2, 1.3), lp: dist > 25 ? 2000 : null});
    if (tipo === "impacto") return tocar("hit", {vol: 0.5});
    if (tipo === "baja") return tocar("baja", {vol: 0.45});
    if (tipo === "recarga") { const A = armaAct(); return tocar(A.id === "escopeta" ? "recarga_escopeta" : "recarga", {rate: A.recT ? clamp(1.9 / A.recT, 0.6, 1.5) : 1, vol: 0.8}); }
    if (tipo === "click") return tocar("seguro", {vol: 0.6});
  }
  if (!AC || AJ.sonido !== "1") return;
  const t = AC.currentTime, vol = clamp(1 - dist / 140, 0.04, 1);
  const g = AC.createGain(); g.connect(mezcla);
  if (tipo === "explosion") {
    const s = AC.createBufferSource(); s.buffer = ruidoB; const f = AC.createBiquadFilter(); f.type = "lowpass"; f.frequency.value = 500;
    s.connect(f).connect(g); g.gain.setValueAtTime(0.9 * vol, t); g.gain.exponentialRampToValueAtTime(0.001, t + 1.4); s.start(t); s.stop(t + 1.5);
    const o = AC.createOscillator(); o.frequency.setValueAtTime(70, t); o.frequency.exponentialRampToValueAtTime(25, t + 0.6);
    const g2 = AC.createGain(); g2.gain.setValueAtTime(0.9 * vol, t); g2.gain.exponentialRampToValueAtTime(0.001, t + 0.7); o.connect(g2).connect(mezcla); o.start(t); o.stop(t + 0.75);
  } else if (tipo === "disparo") {
    const [fr, du, vo] = extra || [3200, 0.22, 0.55];
    const s = AC.createBufferSource(); s.buffer = ruidoB; const f = AC.createBiquadFilter(); f.type = "lowpass"; f.frequency.value = dist > 5 ? 1400 - Math.min(dist, 100) * 9 : fr;
    s.connect(f).connect(g); g.gain.setValueAtTime(vo * vol, t); g.gain.exponentialRampToValueAtTime(0.001, t + (dist > 5 ? 0.35 : du)); s.start(t, Math.random() * 0.5); s.stop(t + du + 0.2);
    const o = AC.createOscillator(); o.frequency.setValueAtTime(140, t); o.frequency.exponentialRampToValueAtTime(40, t + 0.12);
    const g2 = AC.createGain(); g2.gain.setValueAtTime(0.5 * vol, t); g2.gain.exponentialRampToValueAtTime(0.001, t + 0.14); o.connect(g2).connect(mezcla); o.start(t); o.stop(t + 0.15);
  } else if (tipo === "click" || tipo === "recarga") {
    for (const dt of tipo === "click" ? [0] : [0, 0.9, 1.7]) {
      const o = AC.createOscillator(); o.type = "square"; o.frequency.value = 1800 + Math.random() * 600;
      const gg = AC.createGain(); gg.gain.setValueAtTime(0.08, t + dt); gg.gain.exponentialRampToValueAtTime(0.001, t + dt + 0.04); o.connect(gg).connect(mezcla); o.start(t + dt); o.stop(t + dt + 0.05);
    }
  } else if (tipo === "impacto") {
    const o = AC.createOscillator(); o.type = "triangle"; o.frequency.value = 2400;
    g.gain.setValueAtTime(0.12, t); g.gain.exponentialRampToValueAtTime(0.001, t + 0.06); o.connect(g); o.start(t); o.stop(t + 0.07);
  } else if (tipo === "herido") {
    const s = AC.createBufferSource(); s.buffer = ruidoB; const f = AC.createBiquadFilter(); f.type = "bandpass"; f.frequency.value = 300;
    s.connect(f).connect(g); g.gain.setValueAtTime(0.4, t); g.gain.exponentialRampToValueAtTime(0.001, t + 0.25); s.start(t); s.stop(t + 0.3);
  } else if (tipo === "casquillo") {
    const o = AC.createOscillator(); o.type = "sine"; o.frequency.value = 4200 + Math.random() * 1500;
    g.gain.setValueAtTime(0.04, t); g.gain.exponentialRampToValueAtTime(0.001, t + 0.08); o.connect(g); o.start(t); o.stop(t + 0.09);
  } else if (tipo === "racha") {
    [392, 523, 659].forEach((fr, i) => { const o = AC.createOscillator(); o.type = "sawtooth"; o.frequency.value = fr; const gg = AC.createGain(); gg.gain.setValueAtTime(0.0001, t + i * 0.06); gg.gain.exponentialRampToValueAtTime(0.08, t + i * 0.06 + 0.02); gg.gain.exponentialRampToValueAtTime(0.001, t + i * 0.06 + 0.35); const fl = AC.createBiquadFilter(); fl.frequency.value = 2200; o.connect(fl).connect(gg).connect(mezcla); o.start(t + i * 0.06); o.stop(t + i * 0.06 + 0.4); });
  } else if (tipo === "rango") {
    [523, 659, 784, 1046, 784, 1046].forEach((fr, i) => { const o = AC.createOscillator(); o.type = "triangle"; o.frequency.value = fr; const gg = AC.createGain(); const ti = t + i * 0.13; gg.gain.setValueAtTime(0.0001, ti); gg.gain.exponentialRampToValueAtTime(0.22, ti + 0.02); gg.gain.exponentialRampToValueAtTime(0.001, ti + (i === 5 ? 1.2 : 0.3)); o.connect(gg).connect(mezcla); o.start(ti); o.stop(ti + 1.3); });
  } else if (tipo === "trueno") {
    const s = AC.createBufferSource(); s.buffer = ruidoB; const f = AC.createBiquadFilter(); f.type = "lowpass"; f.frequency.value = 220;
    s.connect(f).connect(g); g.gain.setValueAtTime(0.0001, t); g.gain.exponentialRampToValueAtTime(0.9, t + 0.15); g.gain.exponentialRampToValueAtTime(0.001, t + 2.6); s.loop = true; s.start(t); s.stop(t + 2.7);
  } else if (tipo === "mision") {
    [523, 659, 784].forEach((fr, i) => { const o = AC.createOscillator(); o.type = "triangle"; o.frequency.value = fr; const gg = AC.createGain(); gg.gain.setValueAtTime(0.0001, t + i * 0.14); gg.gain.exponentialRampToValueAtTime(0.18, t + i * 0.14 + 0.02); gg.gain.exponentialRampToValueAtTime(0.001, t + i * 0.14 + 0.5); o.connect(gg).connect(mezcla); o.start(t + i * 0.14); o.stop(t + i * 0.14 + 0.55); });
  }
}
let heliSon = null;
function sonidoHeli(on, vol = 0.3) {
  if (!AC) return;
  if (BUF.heli) { if (on && !heliSon) { const t = tocar("heli", {loop: true, vol: 0}); heliSon = t; } if (heliSon) heliSon.g.gain.value = on ? vol * 2.2 : 0; return; }
  if (on && !heliSon) {
    const s = AC.createBufferSource(); s.buffer = ruidoB; s.loop = true; const f = AC.createBiquadFilter(); f.type = "lowpass"; f.frequency.value = 200;
    const g = AC.createGain(); g.gain.value = 0; const lfo = AC.createOscillator(); lfo.frequency.value = 11; const lg = AC.createGain(); lg.gain.value = 0.15;
    lfo.connect(lg).connect(g.gain); s.connect(f).connect(g).connect(mezcla); s.start(); lfo.start(); heliSon = {s, g, lfo};
  }
  if (heliSon) heliSon.g.gain.value = on ? vol : 0;
}

/* ============================================================ jugador */
const J = {
  pos: new THREE.Vector3(BASE.x, 0, BASE.z + 3), vy: 0, yaw: Math.PI, pitch: 0, vida: 100, tHerido: 9,
  cargador: 30, reserva: 210, recargando: 0, tDisparo: 0, apuntando: false, agachado: false, vel: 0, enSuelo: true,
  retroceso: 0, cam: AJ.cam, pj: null, muerto: false, bajas: 0, disparos: 0, aciertos: 0, armaI: 0, mun: {}, temblor: 0, soltoGatillo: true,
};
const armaAct = () => ARMAS[J.armaI];
function llenarMunicion() { for (const a of ARMAS) J.mun[a.id] = {c: a.mag, r: a.res}; }
llenarMunicion();
const INFINITA = () => AJ.infinita === "1", SIN_RECARGA = () => AJ.sinRecarga === "1";
function cambiarArma(paso = 1) {
  J.armaI = (J.armaI + paso + ARMAS.length) % ARMAS.length; J.recargando = 0; H.recarga.classList.add("oculto"); J.tDisparo = 0.35;
  const A = armaAct(); J.pj.ponerArma(A.id); aplicarCamo(J.pj.rifle); mostrarVistaArma(); pintarBalas(); sonido("click");
  $("#armaN").textContent = A.n;
}
const vista = {arma: null, brazos: null, bob: 0, ads: 0, destello: null, luz: null};
function crearVista() {
  const g = new THREE.Group();
  vista.armas = {};
  for (const A of ARMAS) {
    const r = crearArma(A.id); r.visible = false; g.add(r); vista.armas[A.id] = r;
    if (A.id !== "granada" && r.userData.mira && A.id !== "francotirador") r.userData.mira.visible = A.id !== "rifle";
    r.traverse(o => { if (o.isMesh) { o.material = o.material.clone(); o.material.metalness = 0.1; o.material.roughness = 0.6; o.material.color.multiplyScalar(o.material.map === T.metal ? 4.5 : 1.6); o.castShadow = false; } });
  }
  const piel = new THREE.MeshStandardMaterial({color: 0x2b2a24, roughness: 0.9});
  const manga = new THREE.MeshStandardMaterial({color: 0x5a5440, roughness: 1});
  const brazo = (x, y, z, rx, ry) => { const b = new THREE.Mesh(new THREE.CylinderGeometry(0.035, 0.045, 0.42, 8), manga); b.position.set(x, y, z); b.rotation.set(rx, ry, 0); g.add(b); };
  brazo(0.08, -0.15, -0.15, 1.2, 0.3); brazo(-0.1, -0.07, 0.24, 1.35, -0.5);
  const m1 = new THREE.Mesh(new THREE.SphereGeometry(0.045, 8, 6), piel); m1.scale.set(1, 0.8, 1.4); m1.position.set(0, -0.04, 0); g.add(m1);
  vista.mano2 = new THREE.Mesh(new THREE.SphereGeometry(0.045, 8, 6), piel); vista.mano2.scale.set(1, 0.8, 1.4); vista.mano2.position.set(0, 0, 0.42); g.add(vista.mano2);
  vista.destello = crearDestello(); vista.destello.scale.setScalar(0.28);
  vista.luz = new THREE.PointLight(0xffb560, 0, 8); escena.add(vista.luz);
  g.rotation.y = Math.PI;   // las armas apuntan a +Z; la cámara mira a -Z
  vista.grupo = g; escenaArma.add(g); camArma.add(g); escenaArma.add(camArma);
  mostrarVistaArma();
}
function mostrarVistaArma() {
  const A = armaAct();
  for (const k in vista.armas) vista.armas[k].visible = k === A.id;
  vista.arma = vista.armas[A.id]; vista.arma.userData.boca.add(vista.destello);
  vista.mano2.position.z = A.id === "pistola" ? 0.04 : A.id === "granada" ? 0.05 : A.id === "subfusil" ? 0.3 : 0.42;
}

/* ============================================================ enemigos */
const TINTE_ENEMIGO = 0xa46f5a, TINTE_REHEN = 0x7d9cc0;
// tipos de enemigo
const TIPOS = {
  soldado: {vida: 100, arma: "rifle", tinte: TINTE_ENEMIGO, vel: 1, escala: 1, xp: 0},
  franco:  {vida: 80, arma: "francotirador", tinte: 0x6f7650, vel: 0.9, escala: 1, xp: 40},
  pesado:  {vida: 320, arma: "ametralladora", tinte: 0x46464e, vel: 0.62, escala: 1.13, xp: 80},
  rapido:  {vida: 70, arma: "escopeta", tinte: 0x9a5a40, vel: 1.6, escala: 0.97, xp: 30},
};
function tipoAzar(sinFranco = false) { const r = Ralea(); return r < 0.13 ? "rapido" : r < 0.23 ? "pesado" : (r < 0.36 && !sinFranco) ? "franco" : "soldado"; }
const texBrillo = texDestello;
let tGranadaE = 0;              // espera global entre granadas enemigas
// busca un obstáculo bajo (sacos, barreras, cajas, carros) cerca para cubrirse del jugador
function buscarCobertura(p, desde, max = 15) {
  let mejor = null, md = 1e9;
  for (const c of cajasCerca(p.x, p.z, max)) {
    if (c.y1 < 0.75 || c.y1 > 1.5 || c.y0 > 0.1) continue;
    const cx = (c.x0 + c.x1) / 2, cz = (c.z0 + c.z1) / 2;
    let dx = cx - desde.x, dz = cz - desde.z; const dl = Math.hypot(dx, dz) || 1; dx /= dl; dz /= dl;
    if (dl < 6) continue;
    const ext = Math.abs(dx) * (c.x1 - c.x0) / 2 + Math.abs(dz) * (c.z1 - c.z0) / 2;
    const q = {x: cx + dx * (ext + 0.55), z: cz + dz * (ext + 0.55)};
    const d = Math.hypot(q.x - p.x, q.z - p.z);
    if (d < md && d < max) { md = d; mejor = q; }
  }
  return mejor;
}
// desvío local cuando algo bloquea el camino: prueba 12 direcciones y escoge la libre que más acerca
function desvio(p, meta) {
  let mejor = null, md = 1e9;
  for (let i = 0; i < 12; i++) {
    const a = i / 12 * 6.283, dx = Math.sin(a), dz = Math.cos(a);
    _v4.set(p.x, 0.5, p.z); _d.set(dx, 0, dz);
    if (rayoMundo(_v4, _d, 4.5).t < 4.4) continue;
    const q = {x: p.x + dx * 4, z: p.z + dz * 4}, d = Math.hypot(meta.x - q.x, meta.z - q.z);
    if (d < md) { md = d; mejor = q; }
  }
  return mejor;
}
const ENEMIGOS = [];
class Enemigo {
  constructor(x, z, opc = {}) {
    this.tipo = TIPOS[opc.tipo] ? opc.tipo : "soldado"; const T = this.T = TIPOS[this.tipo];
    this.pj = new Personaje(T.tinte); escena.add(this.pj.raiz);
    if (T.arma !== "rifle") this.pj.ponerArma(T.arma);
    this.pj.raiz.scale.setScalar(T.escala);
    this.pos = this.pj.raiz.position.set(x, 0, z); this.yaw = Ralea() * 6.28;
    this.vida = this.vidaMax = T.vida; this.estado = opc.estado || "patrulla"; this.casa = {x, z}; this.radio = this.tipo === "franco" ? 3 : (opc.radio || 14);
    this.mision = opc.mision ?? null; this.grupo = opc.grupo ?? null;
    this.meta = null; this.tEspera = raleaE(0, 3); this.tVista = Ralea() * 0.3; this.veo = false; this.ultimo = null; this.tPerdido = 0;
    this.tDisparo = raleaE(0.5, 1.5); this.rafaga = 0; this.tMov = 0; this.dirLat = Ralea() < 0.5 ? -1 : 1; this.vel = 0;
    this.tMuerto = 0; this.atascado = 0; this.prev = new THREE.Vector3(x, 0, z);
    this.balas = 30; this.tRecarga = 0; this.cobertura = null; this.tCob = 0; this.asomado = false; this.rol = null; this.tRol = 0;
    this.tGranada = raleaE(6, 14); this.tApunta = 0; this.desv = null;
    if (this.tipo === "franco") { this.brillo = new THREE.Sprite(new THREE.SpriteMaterial({map: texBrillo, color: 0xfff2c0, blending: THREE.AdditiveBlending, depthWrite: false, transparent: true})); this.brillo.visible = false; escena.add(this.brillo); }
    if (opc.alerta) { this.estado = "combate"; this.ultimo = J.pos.clone(); }
    ENEMIGOS.push(this);
  }
  cabeza(v) { return v.set(this.pos.x, this.pos.y + 1.6 * this.T.escala - 0.46 * this.pj.agache, this.pos.z); }
  entrarCombate(visto) {
    if (this.estado === "combate") return;
    this.estado = "combate"; this.ultimo = J.pos.clone(); this.tDisparo = raleaE(0.6, 1.2);
    if (visto) voz(Ralea() < 0.5 ? "e0" : "e8", this.pos);
    // algunos soldados rodean por el lado
    if (this.tipo === "soldado" && Ralea() < 0.3) { this.rol = "flanco"; this.tRol = 12; this.dirLat = Ralea() < 0.5 ? -1 : 1; setTimeout(() => voz("e6", this.pos), 1200); }
    if (this.tipo === "rapido") this.rol = "asalto";
  }
  herir(d, cabeza, desde = null, explosivo = false) {
    if (this.estado === "muerto") return false;
    this.vida -= d; chispa(_v5.set(this.pos.x, this.pos.y + (cabeza ? 1.65 : 1.2), this.pos.z), 4, "sangre");
    numeroDanio(_v5.set(this.pos.x, this.pos.y + (cabeza ? 1.9 : 1.5), this.pos.z), d, this.vida <= 0 ? "muerte" : cabeza ? "cabeza" : "");
    if (this.estado !== "combate") { this.entrarCombate(false); alertar(this.pos, 28); }
    if (this.vida <= 0) {
      const o = desde || J.pos;
      this.yaw = Math.atan2(o.x - this.pos.x, o.z - this.pos.z); this.pj.raiz.rotation.y = this.yaw;   // cae lejos del disparo
      if (explosivo) { this.vuelo = new THREE.Vector3(this.pos.x - o.x, 0, this.pos.z - o.z).normalize().multiplyScalar(raleaE(3, 6)); this.vuelo.y = raleaE(5, 8); }
      this.pj.iniciarRag(explosivo ? 2.2 : cabeza ? 1.3 : 1, !explosivo && Ralea() < 0.3);
      this.morir(); registrarBaja(this, cabeza, explosivo); return true;
    }
    this.pj.sacudir();
    if (Ralea() < 0.4) voz("e3", this.pos);
    // herido: el soldado busca dónde cubrirse
    if (this.tipo === "soldado" && !this.cobertura && this.vida < this.vidaMax * 0.7) this.irACobertura();
    return false;
  }
  irACobertura() {
    const c = buscarCobertura(this.pos, J.pos);
    if (c) { this.cobertura = c; this.tCob = 0; this.rol = null; voz("e2", this.pos); }
  }
  morir() {
    this.estado = "muerto"; this.tMuerto = 0; this.pj.destello.visible = false;
    if (this.brillo) this.brillo.visible = false;
    J.bajas++; PROG.bajas = (PROG.bajas || 0) + 1;
    if (this.T.xp) ganarXP(this.T.xp, this.tipo === "pesado" ? "Pesado abatido" : this.tipo === "franco" ? "Francotirador abatido" : "Asaltante abatido");
    if (Ralea() < 0.6) soltarMunicion(this.pos.x, this.pos.z);
    for (const o of ENEMIGOS) if (o !== this && o.estado === "combate" && o.pos.distanceTo(this.pos) < 25) { setTimeout(() => voz("e7", o.pos), 500); break; }
    alMorirEnemigo(this);
  }
  actualizar(dt) {
    const pj = this.pj;
    if (this.estado === "muerto") {
      this.tMuerto += dt;
      if (this.vuelo) { this.vuelo.y -= 16 * dt; this.pos.addScaledVector(this.vuelo, dt); chocar(this.pos, 0.3); if (this.pos.y <= 0) { this.pos.y = 0; this.vuelo = null; } }
      pj.actualizarRag(dt, !!this.vuelo);
      if (this.tMuerto > 25) { this.quitar(); }
      return;
    }
    const dJ = Math.hypot(J.pos.x - this.pos.x, J.pos.z - this.pos.z);
    const lejos = dJ > 130;
    const franco = this.tipo === "franco", pesado = this.tipo === "pesado", rapido = this.tipo === "rapido";
    pj.raiz.visible = dJ < (franco ? 200 : 160);
    // vista (cada 0.3 s)
    if ((this.tVista -= dt) <= 0) {
      this.tVista = 0.3;
      this.veo = false;
      const maxV = franco ? 125 : 70;
      if (!J.muerto && dJ < maxV) {
        const ang = Math.abs(angDif(this.yaw, Math.atan2(J.pos.x - this.pos.x, J.pos.z - this.pos.z)));
        const alcance = this.estado === "combate" ? maxV : (franco ? 95 : J.agachado ? 26 : 45);
        if (dJ < alcance && (ang < 1.15 || dJ < 9 || this.estado === "combate") && hayVista(this.cabeza(_v1), _v2.set(J.pos.x, J.pos.y + (J.agachado ? 1.0 : 1.5), J.pos.z))) {
          this.veo = true; this.ultimo = J.pos.clone(); this.tPerdido = 0;
          if (this.estado !== "combate") { this.entrarCombate(true); alertar(this.pos, 25); }
        }
      }
    }
    let mx = 0, mz = 0, rapidez = 0, agachar = 0;
    const V = this.T.vel;
    if (this.tRecarga > 0) { this.tRecarga -= dt; pj.recarga = 1 - this.tRecarga / 2.4; if (this.tRecarga <= 0) { pj.recarga = 0; this.balas = pesado ? 100 : rapido ? 7 : franco ? 5 : 30; } }
    if (this.estado === "patrulla") {
      if (!this.meta) {
        if ((this.tEspera -= dt) <= 0) { const a = Ralea() * 6.28, r = Ralea() * this.radio; this.meta = {x: this.casa.x + Math.cos(a) * r, z: this.casa.z + Math.sin(a) * r}; }
      } else {
        const dx = this.meta.x - this.pos.x, dz = this.meta.z - this.pos.z, d = Math.hypot(dx, dz);
        if (d < 0.6 || this.atascado > 1.5) { this.meta = null; this.tEspera = raleaE(2, 6); this.atascado = 0; }
        else { mx = dx / d; mz = dz / d; rapidez = 1.4; }
      }
    } else if (this.estado === "combate") {
      if (!this.veo) { this.tPerdido += dt; if (this.tPerdido > 14) { this.estado = "patrulla"; this.casa = {x: this.pos.x, z: this.pos.z}; this.cobertura = null; this.rol = null; } }
      const obj = this.ultimo || J.pos;
      const dx = obj.x - this.pos.x, dz = obj.z - this.pos.z, d = Math.hypot(dx, dz) || 1;
      let meta = null;
      if (this.cobertura) {
        // ir a la cobertura y alternar entre esconderse y asomarse a disparar
        const cx = this.cobertura.x - this.pos.x, cz = this.cobertura.z - this.pos.z, cd = Math.hypot(cx, cz);
        if (cd > 0.5) { meta = this.cobertura; rapidez = 3.6; }
        else {
          this.tCob -= dt;
          if (this.tCob <= 0) { this.asomado = !this.asomado; this.tCob = this.asomado ? raleaE(1.6, 3) : raleaE(1, 2.2); }
          agachar = this.asomado && this.tRecarga <= 0 ? 0 : 1;
          if (d < 6 || (this.tPerdido > 6)) this.cobertura = null;     // el jugador lo rodeó
        }
      } else if (this.rol === "flanco" && (this.tRol -= dt) > 0) {
        // rodear: llegar a un punto al costado del jugador
        const a = Math.atan2(this.pos.x - obj.x, this.pos.z - obj.z) + this.dirLat * 1.2;
        meta = {x: obj.x + Math.sin(a) * 16, z: obj.z + Math.cos(a) * 16}; rapidez = 4.2;
        if (Math.hypot(meta.x - this.pos.x, meta.z - this.pos.z) < 2) this.rol = null;
      } else if (rapido) {
        // asaltante: corre directo en zigzag y dispara de cerca
        if (d > 5) { mx = dx / d; mz = dz / d; const z = Math.sin(performance.now() / 300 + this.pj.fase) * 0.7; mx += -dz / d * z; mz += dx / d * z; rapidez = 4.6; }
        else if (this.veo) { mx = -dz / d * this.dirLat; mz = dx / d * this.dirLat; rapidez = 2.5; }
      } else if (franco) {
        // francotirador: se queda quieto lejos; si el jugador se acerca, se aleja
        if (this.veo && d < 22) { mx = -dx / d; mz = -dz / d; rapidez = 3; }
        else if (!this.veo && this.tPerdido > 4 && d < 90) { meta = obj; rapidez = 2.2; }
      } else if (this.veo) {
        if ((this.tMov -= dt) <= 0) {
          this.tMov = raleaE(1, 2.5); this.dirLat = Ralea() < 0.5 ? -1 : 1; this.quieto = Ralea() < 0.45;
          if (!pesado && Ralea() < 0.35) this.irACobertura();
        }
        if (d > (pesado ? 18 : 32)) { mx = dx / d; mz = dz / d; rapidez = 3.2; }
        else if (d < 7) { mx = -dx / d; mz = -dz / d; rapidez = 2; }
        else if (!this.quieto) { mx = -dz / d * this.dirLat; mz = dx / d * this.dirLat; rapidez = 1.8; }
      } else if (d > 2) {
        // no lo ve: si está cerca de donde lo vio por última vez, le tira una granada
        if (this.tipo === "soldado" && this.tPerdido > 2 && d > 8 && d < 28 && (this.tGranada -= dt) <= 0 && tGranadaE <= 0) this.lanzarGranada(obj, d);
        meta = obj; rapidez = 3.4;
      }
      if (meta) {
        // si algo bloquea, toma un desvío
        if (this.desv) { if (Math.hypot(this.desv.x - this.pos.x, this.desv.z - this.pos.z) < 0.8) this.desv = null; else meta = this.desv; }
        const ex = meta.x - this.pos.x, ez = meta.z - this.pos.z, el = Math.hypot(ex, ez) || 1; mx = ex / el; mz = ez / el;
      }
      // mirar al jugador (o al último lugar visto)
      const yObj = (meta && !this.veo) ? Math.atan2(mx, mz) : Math.atan2(dx, dz);
      this.yaw += angDif(this.yaw, yObj) * Math.min(1, dt * 6);
      pj.apunte = lerp(pj.apunte, Math.atan2((J.pos.y + 1.3) - (this.pos.y + 1.4 - agachar * 0.46), d), dt * 5);
      // disparar
      if (this.veo && !J.muerto && !agachar && this.tRecarga <= 0) this.combate(dt, dJ);
      else this.tApunta = 0;
    }
    if (this.estado === "patrulla" && (mx || mz)) this.yaw += angDif(this.yaw, Math.atan2(mx, mz)) * Math.min(1, dt * 4);
    // separarse de otros enemigos
    if (!lejos) for (const o of ENEMIGOS) if (o !== this && o.estado !== "muerto") {
      const dx = this.pos.x - o.pos.x, dz = this.pos.z - o.pos.z, d2 = dx * dx + dz * dz;
      if (d2 < 1.5 && d2 > 0.0001) { const d = Math.sqrt(d2); mx += dx / d * 0.8; mz += dz / d * 0.8; rapidez = Math.max(rapidez, 1); }
    }
    rapidez *= V * (agachar ? 0 : 1);
    this.prev.copy(this.pos);
    const ml = Math.hypot(mx, mz);
    if (ml > 0.01) { this.pos.x += mx / ml * rapidez * dt; this.pos.z += mz / ml * rapidez * dt; }
    chocar(this.pos, 0.4);
    const real = this.prev.distanceTo(this.pos) / Math.max(dt, 1e-4);
    if (rapidez > 0.5 && real < rapidez * 0.3) {
      this.atascado += dt;
      if (this.estado === "combate" && this.atascado > 0.5) {
        this.atascado = 0;
        const m = this.cobertura || this.ultimo || J.pos, q = desvio(this.pos, m);
        if (q) this.desv = q; else { this.dirLat *= -1; this.tMov = 1; }
        if (this.cobertura && Ralea() < 0.4) this.cobertura = null;
      }
    } else this.atascado = Math.max(0, this.atascado - dt);
    this.vel = lerp(this.vel, real, Math.min(1, dt * 10));
    pj.raiz.rotation.y = this.yaw;
    pj.agacheObj = agachar;
    const rel = real > 0.3 ? angDif(0, Math.atan2(this.pos.x - this.prev.x, this.pos.z - this.prev.z) - this.yaw) : 0;
    if (!lejos) pj.animar(dt, this.vel / this.T.escala, rel); else pj.mixer.update(0);
    if (pj.destello.visible && (this.tDest -= dt) <= 0) pj.destello.visible = false;
    if (this.brillo) {
      // destello de la mira del francotirador: avisa que te está apuntando
      this.brillo.visible = this.tApunta > 0 && dJ > 12;
      if (this.brillo.visible) { this.cabeza(this.brillo.position); this.brillo.position.y -= 0.05; const s = (0.35 + dJ * 0.018) * (0.7 + 0.3 * Math.sin(performance.now() / 70)); this.brillo.scale.setScalar(s); }
    }
  }
  combate(dt, dJ) {
    this.tDisparo -= dt;
    if (this.tipo === "franco") {
      // apunta 1.8 s (con brillo) y dispara un tiro fuerte
      this.tApunta += dt;
      if (this.tApunta > 1.8 / Math.sqrt(Number(AJ.dif))) { this.tApunta = -raleaE(1.2, 2.4); this.disparar(dJ); }
      return;
    }
    if (this.tDisparo > 0) return;
    if (this.rafaga <= 0) { this.rafaga = this.tipo === "pesado" ? 8 + Math.floor(Ralea() * 8) : this.tipo === "rapido" ? 1 : 2 + Math.floor(Ralea() * 4); if (this.tipo === "pesado" && Ralea() < 0.25) voz("e5", this.pos); }
    if (this.tipo === "rapido" && dJ > 22) return;
    this.disparar(dJ);
    this.rafaga--; this.balas--;
    if (this.balas <= 0) { this.tRecarga = 2.4; this.rafaga = 0; voz("e4", this.pos); tocarEn("recarga", this.pos, {vol: 0.5, alcance: 25}); if (this.tipo === "soldado" && !this.cobertura) this.irACobertura(); }
    const cad = this.tipo === "pesado" ? 0.085 : this.tipo === "rapido" ? 0 : 0.11;
    this.tDisparo = this.rafaga > 0 ? cad : (this.tipo === "rapido" ? raleaE(0.8, 1.2) : raleaE(0.9, 2.0)) / Number(AJ.dif);
  }
  lanzarGranada(obj, d) {
    this.tGranada = raleaE(14, 22); tGranadaE = 7;
    voz("e1", this.pos); this.pj.sacudir();
    const boca = _v1.set(this.pos.x, 1.7, this.pos.z), t = clamp(d / 14, 0.9, 1.6);
    const destino = _v2.set(obj.x + raleaE(-2, 2), 0.1, obj.z + raleaE(-2, 2));
    const v = new THREE.Vector3((destino.x - boca.x) / t, (destino.y - boca.y + 0.5 * 9.8 * t * t) / t, (destino.z - boca.z) / t);
    const m = new THREE.Mesh(geoProy, MAT_VERDE_ARMA); m.castShadow = true; m.position.copy(boca); m.scale.setScalar(1.3); escena.add(m);
    PROY.push({m, v, t: t + 1.1, tipo: "granada", enemigo: true});
    setTimeout(() => { if (estadoJuego === "jugando") feed("⚠ ¡Granada enemiga!"); }, 300);
  }
  disparar(dJ) {
    const boca = this.pj.bocaMundo(_v1);
    this.pj.destello.visible = true; this.pj.destello.material.rotation = Ralea() * 6; this.tDest = 0.05;
    const tp = this.tipo;
    const snd = tp === "franco" ? "franco" : tp === "pesado" ? "ametra" : tp === "rapido" ? "escopeta" : (dJ > 45 ? "lejano" : "rifle");
    tocarEn(snd, this.pos, {rate: raleaE(0.92, 1.05), vol: 0.8, alcance: tp === "franco" ? 220 : 160});
    let prob, dano;
    if (tp === "franco") { prob = 0.55 - (J.vel > 2 ? 0.2 : 0) - (J.agachado ? 0.1 : 0); dano = raleaE(32, 45); }
    else if (tp === "rapido") { prob = dJ < 12 ? 0.75 : 0.35; dano = raleaE(18, 28) * clamp(1.3 - dJ / 18, 0.3, 1); }
    else if (tp === "pesado") { prob = 0.2 - dJ * 0.003 - (J.vel > 2 ? 0.06 : 0); dano = raleaE(5, 8); }
    else { prob = 0.3 - dJ * 0.005 - (J.vel > 2 ? 0.1 : 0) - (J.agachado ? 0.08 : 0); dano = raleaE(6, 10); }
    prob = clamp(prob * Number(AJ.dif), 0.04, tp === "franco" ? 0.75 : 0.8);
    const pech = _v2.set(J.pos.x, J.pos.y + (J.agachado ? 0.9 : 1.3), J.pos.z);
    if (Ralea() < prob && hayVista(boca, pech)) { traza(boca, pech); herirJugador(dano, this.pos); if (tp === "franco") { J.temblor = Math.max(J.temblor, 0.35); tocar("imp_carne", {vol: 0.9}); } }
    else { pech.x += raleaE(-1.5, 1.5); pech.y += raleaE(-0.6, 1.2); pech.z += raleaE(-1.5, 1.5); _d.subVectors(pech, boca).normalize(); const h = rayoMundo(boca, _d, 90); const fin = _v3.copy(boca).addScaledVector(_d, Math.min(h.t, 90)); traza(boca, fin); if (h.t < 90) { chispa(fin, 2, "polvo"); if (fin.distanceTo(J.pos) < 6) tocarEn("imp_concreto", fin, {vol: 0.6, alcance: 30}); }
      const cab = _v4.set(J.pos.x, J.pos.y + 1.5, J.pos.z), tt = clamp(_v5.subVectors(cab, boca).dot(_d), 0, Math.min(h.t, 90)), cerca = _v5.copy(boca).addScaledVector(_d, tt); if (cerca.distanceTo(cab) < 2.2 && Ralea() < 0.6) tocarEn(Ralea() < 0.3 ? "rebote" : "zumbido", cerca, {vol: 0.9, alcance: 20}); }
  }
  quitar() { escena.remove(this.pj.raiz); if (this.brillo) escena.remove(this.brillo); const i = ENEMIGOS.indexOf(this); if (i >= 0) ENEMIGOS.splice(i, 1); }
}
function alertar(p, r) {
  for (const e of ENEMIGOS) if (e.estado === "patrulla" && Math.hypot(e.pos.x - p.x, e.pos.z - p.z) < r) { e.entrarCombate(false); e.tDisparo = raleaE(0.8, 1.6); }
}
// rehén
let REHEN = null;
class Rehen {
  constructor(x, z) {
    this.pj = new Personaje(TINTE_REHEN, false); escena.add(this.pj.raiz);
    this.pos = this.pj.raiz.position.set(x, 0, z); this.yaw = 0; this.sigue = false; this.vel = 0; this.vida = 100; this.prev = new THREE.Vector3();
  }
  actualizar(dt) {
    let rap = 0, mx = 0, mz = 0;
    if (this.sigue) {
      const dx = J.pos.x - this.pos.x, dz = J.pos.z - this.pos.z, d = Math.hypot(dx, dz);
      if (d > 2.6) { mx = dx / d; mz = dz / d; rap = d > 8 ? 5.5 : 3; this.yaw += angDif(this.yaw, Math.atan2(dx, dz)) * Math.min(1, dt * 6); }
      if (d > 40) { this.pos.set(J.pos.x - Math.sin(J.yaw) * 2, 0, J.pos.z - Math.cos(J.yaw) * 2); }
    }
    this.prev.copy(this.pos);
    this.pos.x += mx * rap * dt; this.pos.z += mz * rap * dt; chocar(this.pos, 0.4);
    this.vel = lerp(this.vel, this.prev.distanceTo(this.pos) / Math.max(dt, 1e-4), Math.min(1, dt * 10));
    this.pj.raiz.rotation.y = this.yaw; this.pj.animar(dt, this.vel);
  }
  quitar() { escena.remove(this.pj.raiz); }
}
// helicóptero
let HELI = null;
function crearHeli() {
  const g = new THREE.Group(), mat = new THREE.MeshStandardMaterial({color: 0x5a6444, roughness: 0.7, metalness: 0.25}), vid = new THREE.MeshStandardMaterial({color: 0x1a2228, roughness: 0.15, metalness: 0.6});
  const c = (geo, m, x, y, z, rx = 0, ry = 0, rz = 0) => { const o = new THREE.Mesh(geo, m); o.position.set(x, y, z); o.rotation.set(rx, ry, rz); o.castShadow = true; g.add(o); return o; };
  const cuerpo = c(new THREE.CapsuleGeometry(1.1, 3.2, 6, 12), mat, 0, 1.9, 0, Math.PI / 2); cuerpo.scale.set(1, 1, 0.95);
  c(new THREE.SphereGeometry(1.05, 12, 8, 0, Math.PI * 2, 0, Math.PI / 2), vid, 0, 2.0, 2.05, Math.PI / 2.3);
  c(new THREE.CylinderGeometry(0.22, 0.4, 5, 8), mat, 0, 2.3, -4.4, Math.PI / 2);
  c(new THREE.BoxGeometry(0.1, 1.3, 0.8), mat, 0, 2.9, -6.8);
  for (const s of [-1, 1]) { c(new THREE.CylinderGeometry(0.07, 0.07, 4.2, 6), MAT_ARMA, s * 1.1, 0.1, 0.3, Math.PI / 2); c(new THREE.CylinderGeometry(0.05, 0.05, 0.8, 6), MAT_ARMA, s * 1.0, 0.5, 1.2, 0, 0, s * 0.3); c(new THREE.CylinderGeometry(0.05, 0.05, 0.8, 6), MAT_ARMA, s * 1.0, 0.5, -0.6, 0, 0, s * 0.3); }
  c(new THREE.CylinderGeometry(0.15, 0.15, 0.6, 8), MAT_ARMA, 0, 3.2, 0);
  const rotor = new THREE.Group(); rotor.position.set(0, 3.5, 0); g.add(rotor);
  for (let k = 0; k < 4; k++) { const p = new THREE.Mesh(new THREE.BoxGeometry(0.28, 0.04, 7.5), MAT_ARMA); p.rotation.y = k * Math.PI / 4 * 2 / 2 + k * Math.PI / 4; p.position.z = 0; rotor.add(p); }
  const cola = new THREE.Group(); cola.position.set(0.15, 2.9, -6.8); g.add(cola);
  for (let k = 0; k < 2; k++) { const p = new THREE.Mesh(new THREE.BoxGeometry(0.03, 1.4, 0.12), MAT_ARMA); p.rotation.x = k * Math.PI / 2; cola.add(p); }
  g.userData = {rotor, cola};
  return g;
}

/* ============================================================ munición en el piso */
const PICKS = [];
const geoPick = new THREE.BoxGeometry(0.4, 0.22, 0.25);
function soltarMunicion(x, z) { const m = new THREE.Mesh(geoPick, M.verde); m.position.set(x + raleaE(-0.5, 0.5), 0.11, z + raleaE(-0.5, 0.5)); m.castShadow = true; escena.add(m); PICKS.push({m, t: 60}); }

/* ============================================================ HUD */
const H = {
  obj: $("#objT"), objD: $("#objD"), balas: $("#balas"), vida: $("#vidaI"), sangre: $("#sangre"), golpe: $("#golpe"), marca: $("#marcaD"),
  aviso: $("#aviso"), avisoT: $("#avisoT"), avisoS: $("#avisoS"), feed: $("#feed"), tiempo: $("#tiempo"), recarga: $("#recarga"), mira: $("#mira"),
  mini: $("#mini").getContext("2d"), accion: $("#bAccion"), accionT: $("#bAccionT"), accionP: $("#bAccionP"),
};
let tAviso = 0, tGolpe = 0;
function aviso(t, s, dur = 3) { H.avisoT.textContent = t; H.avisoS.textContent = s || ""; H.aviso.style.opacity = 1; tAviso = dur; }
function feed(t) { const d = document.createElement("div"); d.textContent = t; H.feed.prepend(d); setTimeout(() => d.remove(), 4000); while (H.feed.children.length > 4) H.feed.lastChild.remove(); }
function marcarGolpe(muerte) { H.golpe.className = muerte ? "muerte" : ""; H.golpe.style.opacity = 1; tGolpe = 0.18; }
function pintarBalas() {
  const A = armaAct(), m = J.mun[A.id]; if (!m) return;
  H.balas.innerHTML = SIN_RECARGA() ? "∞" : m.c + " <small>/ " + (INFINITA() ? "∞" : m.r) + "</small>";
  H.balas.style.color = !SIN_RECARGA() && m.c <= Math.ceil(A.mag / 6) ? "#ff6b5a" : "#fff";
}
function pintarVida() { H.vida.style.width = Math.max(0, J.vida) + "%"; H.sangre.style.opacity = clamp((70 - J.vida) / 60, 0, 0.85); }
function dibujarMini() {
  const c = H.mini, W = 264, esc = 1.7, cx = W / 2;
  c.clearRect(0, 0, W, W); c.save(); c.beginPath(); c.arc(cx, cx, cx, 0, 7); c.clip();
  c.fillStyle = {ciudad: "rgba(60,54,44,.75)", desierto: "rgba(150,124,86,.8)", selva: "rgba(38,58,32,.85)", base: "rgba(70,72,72,.8)"}[MAPA_ID]; c.fillRect(0, 0, W, W);
  c.translate(cx, cx); c.rotate(J.yaw + Math.PI); c.scale(esc, esc); c.translate(-J.pos.x, -J.pos.z);
  // calles
  if (MAPA_ID === "ciudad" || MAPA_ID === "desierto") {
    c.fillStyle = MAPA_ID === "ciudad" ? "rgba(25,25,25,.9)" : "rgba(120,96,66,.9)";
    for (let k = 0; k <= 10; k++) { const v = -MAPA + k * PASO; c.fillRect(v - 5, -MAPA, 10, MAPA * 2); c.fillRect(-MAPA, v - 5, MAPA * 2, 10); }
  }
  for (const [x0, z0, x1, z1, t] of MAPA2D) { if (Math.abs(x0 - J.pos.x) > 90 || Math.abs(z0 - J.pos.z) > 90) continue; c.fillStyle = ["", "#9a917f", "#5b4636", "#6d6a45", "#3f6f8f", "#222"][t]; c.fillRect(x0, z0, x1 - x0, z1 - z0); }
  // base
  c.fillStyle = "rgba(90,160,255,.9)"; c.beginPath(); c.arc(BASE.x, BASE.z, 3, 0, 7); c.fill();
  // enemigos que te ven o están cerca
  for (const e of ENEMIGOS) if (e.estado !== "muerto" && (e.estado === "combate" || Math.hypot(e.pos.x - J.pos.x, e.pos.z - J.pos.z) < 30)) { c.fillStyle = "#ff4a3a"; c.beginPath(); c.arc(e.pos.x, e.pos.z, 1.8, 0, 7); c.fill(); }
  if (REHEN) { c.fillStyle = "#fff"; c.beginPath(); c.arc(REHEN.pos.x, REHEN.pos.z, 1.8, 0, 7); c.fill(); }
  c.restore();
  // objetivo (en el borde si está lejos)
  if (objetivo) {
    const th = J.yaw + Math.PI, dx = objetivo.x - J.pos.x, dz = objetivo.z - J.pos.z;
    let px = (dx * Math.cos(th) - dz * Math.sin(th)) * esc, pz = (dx * Math.sin(th) + dz * Math.cos(th)) * esc;
    const r = Math.hypot(px, pz), lim = cx - 12; if (r > lim) { px *= lim / r; pz *= lim / r; }
    c.fillStyle = "#e9c46a"; c.font = "bold 22px sans-serif"; c.textAlign = "center"; c.textBaseline = "middle"; c.fillText("◆", cx + px, cx + pz);
  }
  // jugador
  c.fillStyle = "#fff"; c.beginPath(); c.moveTo(cx, cx - 9); c.lineTo(cx - 6, cx + 7); c.lineTo(cx + 6, cx + 7); c.closePath(); c.fill();
}
const _proj = new THREE.Vector3();
function marcaObjetivo() {
  if (!objetivo) { H.marca.style.display = "none"; return; }
  H.marca.style.display = "block";
  _proj.set(objetivo.x, (objetivo.y || 0) + 3, objetivo.z).project(camara);
  const d = Math.hypot(objetivo.x - J.pos.x, objetivo.z - J.pos.z);
  let x = _proj.x, y = _proj.y; if (_proj.z > 1) { x = -x; y = -y; }
  if (_proj.z > 1 || Math.abs(x) > 0.92 || Math.abs(y) > 0.85) { const m = Math.max(Math.abs(x) / 0.92, Math.abs(y) / 0.85); x /= m; y /= m; }
  H.marca.style.left = ((x + 1) / 2 * innerWidth) + "px"; H.marca.style.top = ((1 - y) / 2 * innerHeight) + "px";
  H.marca.textContent = Math.round(d) + " m";
}

/* ============================================================ misiones */
const MISIONES = {
  ciudad: [
    {n: "Limpieza del mercado", d: "Hostiles tomaron el mercado del oeste. Eliminalos a todos."},
    {n: "Rescate en la bodega", d: "Hay un civil retenido en la bodega del sur. Sacalo vivo y traelo a la Base Lobo."},
    {n: "Extracción", d: "Llegá al helipuerto del noreste y resistí hasta que llegue el helicóptero."}],
  desierto: [
    {n: "Toma del pueblo", d: "El enemigo ocupó la plaza del pueblo. Limpiala."},
    {n: "Rescate en el fuerte", d: "Un civil está preso en el fuerte de adobe. Sacalo y traelo a la base."},
    {n: "Extracción en las dunas", d: "Llegá al helipuerto y aguantá hasta que llegue el helicóptero."}],
  selva: [
    {n: "Campamento en la selva", d: "Hay un campamento enemigo escondido entre los árboles. Acabalo."},
    {n: "Rescate en la empalizada", d: "Tienen a un civil en una empalizada de troncos. Rescatalo."},
    {n: "Extracción en el claro", d: "Llegá al claro y resistí hasta que llegue el helicóptero."}],
  base: [
    {n: "Patio de contenedores", d: "El enemigo se hizo fuerte entre los contenedores. Sacalos."},
    {n: "Rescate en la prisión", d: "Un civil está detrás de la malla de la prisión. Liberalo."},
    {n: "Extracción en la pista", d: "Llegá al helipuerto y aguantá hasta que llegue el helicóptero."}],
}[MAPA_ID];
let mision = null;       // {i, fase, ...}
let objetivo = null;     // {x,z}
let patrullas = [];      // grupos libres
function enemigosDeMision() { return ENEMIGOS.filter(e => e.mision !== null && e.estado !== "muerto"); }
function limpiarMision() {
  for (const e of [...ENEMIGOS]) if (e.mision !== null) e.quitar();
  if (REHEN) { REHEN.quitar(); REHEN = null; }
  if (HELI) { escena.remove(HELI); HELI = null; sonidoHeli(false); }
  H.tiempo.classList.add("oculto");
}
function empezarMision(i) {
  limpiarMision(); objetivo = null;
  if (i === null || i >= MISIONES.length) { mision = null; H.obj.textContent = "PASEO LIBRE"; H.objD.textContent = PROG[PK] >= 3 ? "Operación completada. El escenario es tuyo." : "Andá donde querás"; return; }
  mision = {i, fase: 0, t: 0};
  const z = ZONAS[i];
  H.obj.textContent = "MISIÓN " + (i + 1) + " · " + MISIONES[i].n;
  if (estadoJuego === "jugando" && !window.__sinIntro) iniciarIntro(i); else { aviso("MISIÓN " + (i + 1), MISIONES[i].n, 3.5); radio("r_m" + i, RADIOS[i]); }
  if (i === 0) {
    for (let k = 0; k < 8; k++) new Enemigo(z.x + raleaE(-13, 13), z.z + raleaE(-12, 12), {mision: 0, radio: 9, tipo: tipoAzar(true)});
    for (let k = 0; k < 2; k++) { const a = Ralea() * 6.28; const e = new Enemigo(z.x + Math.cos(a) * 34, z.z + Math.sin(a) * 34, {mision: 0, tipo: "franco"}); chocar(e.pos, 0.5); }
    objetivo = {x: z.x, z: z.z};
  } else if (i === 1) {
    const pts = [[-8, 10], [6, 12], [-10, -1], [10, 2], [0, -14], [-3, 5]];
    for (const [a, b] of pts) new Enemigo(z.x + a, z.z + b, {mision: 1, radio: 5, tipo: tipoAzar(true)});
    for (let k = 0; k < 3; k++) new Enemigo(z.x + raleaE(-25, 25), z.z + 26 + raleaE(0, 8), {mision: 1, radio: 15, tipo: tipoAzar()});
    REHEN = new Rehen(rehenPos.x, rehenPos.z); REHEN.yaw = Math.PI;
    objetivo = {x: rehenPos.x, z: rehenPos.z};
  } else if (i === 2) {
    objetivo = {x: z.x, z: z.z};
    for (let k = 0; k < 4; k++) new Enemigo(z.x + raleaE(-14, 14), z.z + raleaE(-14, 14), {mision: 2, radio: 10, tipo: tipoAzar()});
  }
}
function textoMision() {
  if (!mision) return;
  const i = mision.i;
  if (i === 0) H.objD.textContent = "Hostiles restantes: " + enemigosDeMision().length;
  else if (i === 1) H.objD.textContent = mision.fase === 0 ? "Llegá al rehén en la bodega" : "Llevá al rehén a la Base Lobo";
  else if (i === 2) H.objD.textContent = mision.fase === 0 ? "Llegá al helipuerto" : mision.fase === 1 ? "Resistí hasta que llegue el helicóptero" : "¡Subí al helicóptero!";
}
function alMorirEnemigo(e) {
  feed("☠ Hostil eliminado");
  if (mision && mision.i === 0 && e.mision === 0 && enemigosDeMision().length === 0) completarMision();
}
function completarMision() {
  const i = mision.i;
  sonido("mision"); vibrar(120); camaraLenta(1.6, 0.22); ganarXP(500, "Misión cumplida");
  aviso("MISIÓN CUMPLIDA", MISIONES[i].n + " · +500 XP", 4); setTimeout(() => radio("r_ok", "Buen trabajo, Lobo. Misión cumplida."), 900);
  if (PROG[PK] <= i) { PROG[PK] = i + 1; guardarPROG(); }
  for (const a of ARMAS) J.mun[a.id].r = Math.max(J.mun[a.id].r, a.res);
  pintarBalas();
  const sig = i + 1;
  mision = null; objetivo = null;
  if (sig >= MISIONES.length) { ganarXP(1500, "Operación completada"); setTimeout(() => finJuego(true), 2600); return; }
  setTimeout(() => { if (!mision && estadoJuego === "jugando") empezarMision(sig); }, 4500);
  H.obj.textContent = "BIEN HECHO"; H.objD.textContent = "Siguiente misión en camino…";
}
let accionActual = null, tAccion = 0;
function actualizarMision(dt) {
  accionActual = null;
  if (mision) {
    const i = mision.i, z = ZONAS[i];
    if (i === 1) {
      if (mision.fase === 0 && REHEN && Math.hypot(J.pos.x - REHEN.pos.x, J.pos.z - REHEN.pos.z) < 2.6) accionActual = {t: "LIBERAR REHÉN", dur: 1.6, f: () => {
        REHEN.sigue = true; mision.fase = 1; objetivo = {x: BASE.x, z: BASE.z}; aviso("REHÉN LIBERADO", "Llevalo a la Base Lobo"); sonido("mision"); radio("r_rehen", "Civil asegurado. Llevalo a la base.");
        // emboscada en el camino
        const mx = (ZONAS[1].x + BASE.x) / 2, mz = (ZONAS[1].z + BASE.z) / 2;
        for (let k = 0; k < 4; k++) new Enemigo(mx + raleaE(-15, 15), mz + raleaE(-15, 15), {mision: 1, radio: 10, tipo: tipoAzar(true)});
      }};
      if (mision.fase === 1 && REHEN && Math.hypot(REHEN.pos.x - BASE.x, REHEN.pos.z - BASE.z) < 10) completarMision();
      if (REHEN && REHEN.vida <= 0) fallarMision("El rehén no sobrevivió");
    } else if (i === 2) {
      const d = Math.hypot(J.pos.x - z.x, J.pos.z - z.z);
      if (mision.fase === 0 && d < 16) { mision.fase = 1; mision.t = 90; mision.ola = 0; mision.tOla = 3; aviso("¡AGUANTÁ!", "El helicóptero llega en 90 segundos"); H.tiempo.classList.remove("oculto"); }
      if (mision.fase === 1) {
        mision.t -= dt; H.tiempo.textContent = Math.ceil(Math.max(0, mision.t)) + " s";
        if ((mision.tOla -= dt) <= 0 && mision.ola < 5) {
          mision.ola++; mision.tOla = 18;
          const n = 3 + Math.min(mision.ola, 3);
          for (let k = 0; k < n; k++) { const a = Ralea() * 6.28, r = raleaE(45, 60); new Enemigo(clamp(z.x + Math.cos(a) * r, -230, 230), clamp(z.z + Math.sin(a) * r, -230, 230), {mision: 2, alerta: true, tipo: tipoAzar(true)}); }
          feed("⚠ Llegan más hostiles (" + n + ")");
        }
        if (mision.t <= 25 && !HELI) { HELI = crearHeli(); HELI.position.set(z.x - 150, 60, z.z - 150); escena.add(HELI); sonidoHeli(true, 0.05); }
        if (mision.t <= 0) { mision.fase = 2; H.tiempo.classList.add("oculto"); aviso("¡EL HELICÓPTERO ATERRIZÓ!", "Subí ya"); radio("r_heli", "El helicóptero aterrizó. ¡Subí ya!"); }
      }
      if (HELI) {
        const dest = _v1.set(z.x, 0.1, z.z), p = HELI.position;
        const llegada = mision.fase >= 2 ? 1 : clamp(1 - mision.t / 25, 0, 1);
        p.x = lerp(z.x - 150, dest.x, Math.min(1, llegada * 1.25)); p.z = lerp(z.z - 150, dest.z, Math.min(1, llegada * 1.25));
        p.y = llegada < 0.8 ? lerp(60, 14, llegada / 0.8) : lerp(14, 0.1, (llegada - 0.8) / 0.2);
        HELI.rotation.y = Math.PI * 0.25; HELI.rotation.x = llegada < 0.8 ? 0.12 : 0;
        HELI.userData.rotor.rotation.y += dt * 28; HELI.userData.cola.rotation.x += dt * 40;
        sonidoHeli(true, clamp(0.35 - p.distanceTo(J.pos) / 400, 0.04, 0.35));
        if (mision.fase === 2 && Math.hypot(J.pos.x - p.x, J.pos.z - p.z) < 6) accionActual = {t: "SUBIR AL HELICÓPTERO", dur: 0.8, f: () => { mision.fase = 3; completarMision(); }};
      }
    }
    textoMision();
  }
  // caja de munición de la base
  if (Math.hypot(J.pos.x - caja_municion.x, J.pos.z - caja_municion.z) < 2.4 && (J.vida < 100 || ARMAS.some(a => J.mun[a.id].r < a.res || J.mun[a.id].c < a.mag)) && !accionActual)
    accionActual = {t: "TOMAR MUNICIÓN", dur: 0.6, f: () => { llenarMunicion(); J.vida = 100; pintarVida(); pintarBalas(); sonido("recarga"); feed("+ Munición y vida"); }};
  // patrullas libres
  patrullas = patrullas.filter(g => g.vivos().length > 0 || (g.t -= dt) > -45);
  while (patrullas.length < 4) crearPatrulla();
  // botón de acción
  if (accionActual) {
    H.accion.classList.remove("oculto"); H.accionT.textContent = accionActual.t;
    if (accionPulsada) { tAccion += dt; H.accionP.style.width = Math.min(100, tAccion / accionActual.dur * 100) + "%"; if (tAccion >= accionActual.dur) { const f = accionActual.f; tAccion = 0; accionPulsada = false; f(); } }
    else { tAccion = 0; H.accionP.style.width = "0"; }
  } else { H.accion.classList.add("oculto"); tAccion = 0; }
}
function crearPatrulla() {
  let x, z, intentos = 0;
  do { x = centroManzana(Math.floor(Ralea() * 10)) + raleaE(-20, 20) * (Ralea() < 0.5 ? 0 : 1); z = centroManzana(Math.floor(Ralea() * 10)); intentos++; }
  while (intentos < 30 && (Math.hypot(x - BASE.x, z - BASE.z) < 70 || Math.hypot(x - J.pos.x, z - J.pos.z) < 80 || ZONAS.some(q => Math.hypot(x - q.x, z - q.z) < 40)));
  // en la calle más cercana para no quedar adentro de un edificio
  const cerca = v => Math.round((v + MAPA) / PASO) * PASO - MAPA;
  if (Ralea() < 0.5) x = cerca(x); else z = cerca(z);
  const g = {miembros: [], t: 0, vivos() { return this.miembros.filter(e => e.estado !== "muerto"); }};
  const n = 2 + Math.floor(Ralea() * 2);
  for (let k = 0; k < n; k++) { const e = new Enemigo(x + raleaE(-2, 2), z + raleaE(-2, 2), {radio: 22, tipo: tipoAzar(true)}); chocar(e.pos, 0.5); g.miembros.push(e); }
  patrullas.push(g);
}
function fallarMision(motivo) { const i = mision.i; aviso("MISIÓN FALLIDA", motivo, 3); mision = null; setTimeout(() => { if (estadoJuego === "jugando") empezarMision(i); }, 2500); }

/* ============================================================ disparo del jugador */
const rayo = new THREE.Vector3(), origen = new THREE.Vector3();
function bocaJugador(v) {
  if (J.cam === "3p" && !(armaAct().mira && vista.ads > 0.6)) return J.pj.bocaMundo(v);
  vista.arma.userData.boca.getWorldPosition(v); return v.applyMatrix4(camArma.matrixWorldInverse).applyMatrix4(camara.matrixWorld);
}
function dispararJugador() {
  const A = armaAct(), m = J.mun[A.id];
  if (J.recargando > 0 || J.muerto) return;
  if (m.c <= 0 && !SIN_RECARGA()) { sonido("click"); if (m.r > 0 || INFINITA()) recargar(); J.tDisparo = 0.25; return; }
  if (!SIN_RECARGA()) m.c--;
  J.disparos++; pintarBalas();
  if (A.son) sonido("disparo", 0, A.son);
  vibrar(A.proy ? 30 : A.id === "escopeta" || A.id === "francotirador" ? 45 : 18); alertar(J.pos, A.id === "subfusil" ? 22 : 38);
  const boca = bocaJugador(_v3);
  if (A.proy) { lanzarProyectil(A, boca); J.pitch += A.rec; return; }
  casquillo(A);
  // destello
  if (J.cam === "3p" && !(A.mira && vista.ads > 0.6)) { J.pj.destello.visible = true; J.pj.destello.material.rotation = Ralea() * 6; } else { vista.destello.visible = true; vista.destello.material.rotation = Ralea() * 6; }
  tDestello = 0.045; vista.luz.position.copy(boca); vista.luz.intensity = A.id === "subfusil" ? 1 : 3;
  const mov = clamp(J.vel / 5, 0, 1);
  const disp = (J.apuntando ? A.dispA : A.disp) + mov * (J.apuntando ? 0.01 : 0.03) + J.retroceso * 0.02 + (J.enSuelo ? 0 : 0.05);
  const MAX = A.rango || 220;
  let golpes = 0, murio = false, cabezaMuerte = false;
  for (let k = 0; k < (A.perd || 1); k++) {
    camara.getWorldDirection(rayo);
    rayo.x += raleaE(-disp, disp); rayo.y += raleaE(-disp, disp); rayo.z += raleaE(-disp, disp); rayo.normalize();
    origen.copy(camara.position);
    if (J.cam === "3p" && !(A.mira && vista.ads > 0.6)) { const t = _v1.subVectors(J.pos, origen).dot(rayo); if (t > 0) origen.addScaledVector(rayo, t); }
    const h = rayoMundo(origen, rayo, MAX);
    let mejor = h.t, quien = null, cabeza = false;
    for (const e of ENEMIGOS) {
      if (e.estado === "muerto") continue;
      const ox = origen.x - e.pos.x, oz = origen.z - e.pos.z;
      const a = rayo.x * rayo.x + rayo.z * rayo.z, b = 2 * (ox * rayo.x + oz * rayo.z), c = ox * ox + oz * oz - 0.33 * 0.33;
      const disc = b * b - 4 * a * c; if (disc < 0) continue;
      const t = (-b - Math.sqrt(disc)) / (2 * a); if (t < 0 || t > mejor) continue;
      const y = origen.y + rayo.y * t - e.pos.y; if (y < 0 || y > 1.85) continue;
      mejor = t; quien = e; cabeza = y > 1.52;
    }
    const fin = _v2.copy(origen).addScaledVector(rayo, Math.min(mejor, MAX));
    if (k < 3) traza(boca, fin);
    if (quien) {
      golpes++;
      const dmg = (cabeza ? A.cab : raleaE(A.dmg[0], A.dmg[1])) * (A.rango && A.id === "escopeta" ? clamp(1.3 - mejor / A.rango, 0.2, 1.3) : 1);
      if (quien.herir(dmg, cabeza, J.pos)) { murio = true; cabezaMuerte = cabezaMuerte || cabeza; }
    } else if (mejor < MAX) {
      const n = normalCaja(fin, h.caja); hoyo(fin, n); fin.addScaledVector(n, 0.05);
      if (k === 0) tocarEn(h.caja && h.caja !== "suelo" && h.caja.y1 < 2 && Ralea() < 0.5 ? "imp_metal" : "imp_concreto", fin, {vol: 0.5, alcance: 50});
      if (k < 4) chispa(fin, 3, h.caja && h.caja !== "suelo" && h.caja.y1 < 2 ? "chispa" : "polvo");
    }
  }
  if (golpes) { J.aciertos++; marcarGolpe(murio); sonido(murio ? "baja" : "impacto"); if (murio && cabezaMuerte) feed("🎯 ¡Tiro a la cabeza!"); }
  // retroceso
  J.retroceso = Math.min(1, J.retroceso + (A.auto ? 0.25 : 0.6));
  J.pitch += (J.apuntando ? A.rec * 0.55 : A.rec); J.yaw += raleaE(-0.004, 0.004) * (A.rec / 0.011);
}
/* ---------- granadas y lanzagranadas */
const PROY = [];
const geoProy = new THREE.SphereGeometry(0.06, 10, 8);
function lanzarProyectil(A, boca) {
  const m = new THREE.Mesh(geoProy, MAT_VERDE_ARMA); m.castShadow = true; m.position.copy(boca); escena.add(m);
  camara.getWorldDirection(_d);
  const v = _d.clone().multiplyScalar(A.proy === "lanza" ? 48 : 19); v.y += A.proy === "lanza" ? 1.2 : 4.5;
  PROY.push({m, v, t: A.proy === "lanza" ? 6 : 2.4, tipo: A.proy});
  if (A.proy === "granada") feed("💣 ¡Granada!");
}
function actualizarProyectiles(dt) {
  for (let i = PROY.length - 1; i >= 0; i--) {
    const q = PROY[i]; q.t -= dt; q.v.y -= 9.8 * dt;
    const paso = q.v.length() * dt;
    let explota = q.t <= 0;
    if (!explota && paso > 0) {
      _d.copy(q.v).normalize();
      const h = rayoMundo(q.m.position, _d, paso + 0.08);
      let golpeE = false;
      if (q.tipo === "lanza") for (const e of ENEMIGOS) if (e.estado !== "muerto" && Math.hypot(e.pos.x - q.m.position.x, e.pos.z - q.m.position.z) < 0.6 && q.m.position.y - e.pos.y < 1.9) golpeE = true;
      if (h.t <= paso + 0.08 || golpeE) {
        if (q.tipo === "lanza") explota = true;
        else { const n = normalCaja(_v1.copy(q.m.position).addScaledVector(_d, h.t), h.caja); const vn = q.v.dot(n); q.v.addScaledVector(n, -1.7 * vn).multiplyScalar(0.45); sonido("click"); }
      } else q.m.position.addScaledVector(q.v, dt);
    }
    if (explota) { explosion(q.m.position.clone(), q.enemigo); escena.remove(q.m); PROY.splice(i, 1); }
  }
}
const texExpl = texDestello;
const explosiones = [];
for (let i = 0; i < 4; i++) { const s = new THREE.Sprite(new THREE.SpriteMaterial({map: texExpl, blending: THREE.AdditiveBlending, depthWrite: false, transparent: true})); s.visible = false; escena.add(s); explosiones.push({s, t: 0}); }
const luzExpl = new THREE.PointLight(0xffa040, 0, 30); escena.add(luzExpl);
let iExpl = 0;
function explosion(p, enemiga = false) {
  const e = explosiones[iExpl++ % explosiones.length]; e.s.position.copy(p).y += 0.6; e.s.visible = true; e.t = 0.45;
  luzExpl.position.copy(p).y += 1.5; luzExpl.intensity = HORA === "noche" ? 140 : 70;
  chispa(p, 14, "chispa"); chispa(p, 8, "humo"); chispa(p, 8, "polvo");
  sonido("explosion", p.distanceTo(J.pos)); vibrar(120);
  explosionFX(p);
  const R0 = enemiga ? 6.5 : 7.5;
  if (!enemiga) for (const en of [...ENEMIGOS]) { if (en.estado === "muerto") continue; const d = en.pos.distanceTo(p); if (d < R0) { const murio = en.herir(170 * (1 - d / R0) + 20, false, p, true); if (murio) marcarGolpe(true); } }
  const dj = J.pos.distanceTo(p); if (dj < R0 * 0.8) herirJugador(60 * (1 - dj / (R0 * 0.8)), p);
  J.temblor = Math.max(J.temblor, clamp(1 - dj / 40, 0, 1) * 0.6);
  alertar(p, 45);
}
function actualizarExplosiones(dt) {
  for (const e of explosiones) if (e.s.visible) { e.t -= dt; const k = 1 - e.t / 0.45; e.s.scale.setScalar(2 + k * 8); e.s.material.opacity = Math.max(0, e.t / 0.45); if (e.t <= 0) e.s.visible = false; }
  if (luzExpl.intensity > 0) luzExpl.intensity = Math.max(0, luzExpl.intensity - dt * 200);
  J.temblor = Math.max(0, J.temblor - dt * 1.2);
}
let tDestello = 0;
function recargar() {
  const A = armaAct(), m = J.mun[A.id];
  if (SIN_RECARGA() || J.recargando > 0 || m.c >= A.mag || (m.r <= 0 && !INFINITA())) return;
  J.recargando = A.recT; sonido("recarga"); H.recarga.classList.remove("oculto");
}
function herirJugador(d, desde) {
  if (J.muerto) return;
  J.vida -= d / (J.agachado ? 1.15 : 1); J.tHerido = 0; pintarVida(); sonido("herido"); vibrar(40);
  if (J.vida <= 0) morirJugador();
}
function morirJugador() {
  J.muerto = true; J.vida = 0; pintarVida(); aviso("CAÍSTE EN COMBATE", "Volvés a la Base Lobo…", 3); RACHA.racha = 0; radio("r_caido", "Lobo caído. Te reagrupamos en la base.");
  const m = mision ? mision.i : null;
  setTimeout(() => {
    J.muerto = false; J.vida = 100; J.pos.set(BASE.x, 0, BASE.z + 3); llenarMunicion(); pintarVida(); pintarBalas();
    for (const e of ENEMIGOS) if (e.estado === "combate" && Math.hypot(e.pos.x - BASE.x, e.pos.z - BASE.z) < 60) { e.estado = "patrulla"; }
    if (m !== null) { window.__sinIntro = true; empezarMision(m); window.__sinIntro = false; }
  }, 3000);
}

/* ============================================================ controles */
const ent = {mx: 0, mz: 0, fuego: false, correr: false};
let accionPulsada = false;
const toques = new Map();   // pointerId -> {tipo, x, y, x0, y0}
const stick = $("#stick"), stickI = $("#stick i");
const ctl = $("#ctl");
function sens() { return Number(AJ.sens) * (J.apuntando ? 0.55 : 1); }
ctl.addEventListener("pointerdown", ev => {
  if (estadoJuego !== "jugando") return;
  iniciarAudio();
  const b = ev.target.closest(".bt");
  const t = {x: ev.clientX, y: ev.clientY, x0: ev.clientX, y0: ev.clientY, tipo: "mirar"};
  if (b) {
    b.classList.add("on");
    t.boton = b;
    if (b.id === "bFuego" || b.id === "bFuego2") { t.tipo = "fuego"; ent.fuego = true; }
    else if (b.id === "bMira") { J.apuntando = !J.apuntando; b.classList.toggle("on", J.apuntando); t.tipo = "boton"; }
    else if (b.id === "bRecargar") { recargar(); t.tipo = "boton"; }
    else if (b.id === "bSaltar") { if (J.enSuelo) { J.vy = 4.6; J.enSuelo = false; } t.tipo = "boton"; }
    else if (b.id === "bAgachar") { J.agachado = !J.agachado; b.classList.toggle("on", J.agachado); t.tipo = "boton"; }
    else if (b.id === "bCam") { cambiarCam(); t.tipo = "boton"; }
    else if (b.id === "bArma") { cambiarArma(1); t.tipo = "boton"; }
    else if (b.id === "bPausa") { pausar(); t.tipo = "boton"; }
    else if (b.id === "bAccion") { accionPulsada = true; t.tipo = "accion"; }
  } else if (ev.clientX < innerWidth * 0.42) {
    t.tipo = "stick"; stick.style.display = "block"; stick.style.left = ev.clientX + "px"; stick.style.top = ev.clientY + "px";
  }
  toques.set(ev.pointerId, t);
  try { ctl.setPointerCapture(ev.pointerId); } catch (e) {}
  ev.preventDefault();
});
ctl.addEventListener("pointermove", ev => {
  const t = toques.get(ev.pointerId); if (!t) return;
  const dx = ev.clientX - t.x, dy = ev.clientY - t.y; t.x = ev.clientX; t.y = ev.clientY;
  if (t.tipo === "stick") {
    let sx = ev.clientX - t.x0, sy = ev.clientY - t.y0; const L = Math.hypot(sx, sy), max = 55;
    if (L > max) { sx = sx / L * max; sy = sy / L * max; }
    stickI.style.transform = "translate(" + sx + "px," + sy + "px)";
    ent.mx = sx / max; ent.mz = sy / max; ent.correr = L > max * 1.25 && sy < -max * 0.6;
  } else if (t.tipo === "mirar" || t.tipo === "fuego") {
    J.yaw -= dx * 0.0055 * sens(); J.pitch = clamp(J.pitch - dy * 0.0045 * sens(), -1.25, 1.25);
  }
});
function soltar(ev) {
  const t = toques.get(ev.pointerId); if (!t) return;
  toques.delete(ev.pointerId);
  if (t.boton && !(t.boton.id === "bMira" || t.boton.id === "bAgachar")) t.boton.classList.remove("on");
  if (t.tipo === "stick") { stick.style.display = "none"; stickI.style.transform = ""; ent.mx = ent.mz = 0; ent.correr = false; }
  if (t.tipo === "fuego") ent.fuego = [...toques.values()].some(o => o.tipo === "fuego");
  if (t.tipo === "accion") accionPulsada = false;
}
ctl.addEventListener("pointerup", soltar); ctl.addEventListener("pointercancel", soltar);
// teclado y mouse (para probar en computadora)
const teclas = {};
addEventListener("keydown", e => {
  teclas[e.code] = true;
  if (estadoJuego !== "jugando") return;
  if (e.code === "KeyR") recargar(); if (e.code === "KeyQ") cambiarArma(1); if (/^Digit[1-8]$/.test(e.code)) cambiarArma(Number(e.code.slice(5)) - 1 - J.armaI); if (e.code === "KeyV") cambiarCam(); if (e.code === "KeyC") J.agachado = !J.agachado;
  if (e.code === "Space" && J.enSuelo) { J.vy = 4.6; J.enSuelo = false; } if (e.code === "KeyE") accionPulsada = true; if (e.code === "Escape") pausar();
});
addEventListener("keyup", e => { teclas[e.code] = false; if (e.code === "KeyE") accionPulsada = false; });
lienzo.addEventListener("mousedown", e => { if (estadoJuego !== "jugando") return; iniciarAudio(); if (document.pointerLockElement !== lienzo && !ESMOVIL) lienzo.requestPointerLock?.(); if (e.button === 0) ent.fuego = true; if (e.button === 2) J.apuntando = true; });
addEventListener("mouseup", e => { if (e.button === 0) ent.fuego = false; if (e.button === 2) J.apuntando = false; });
addEventListener("contextmenu", e => e.preventDefault());
addEventListener("mousemove", e => { if (document.pointerLockElement === lienzo) { J.yaw -= e.movementX * 0.0025 * sens(); J.pitch = clamp(J.pitch - e.movementY * 0.0022 * sens(), -1.25, 1.25); } });
// control Bluetooth: palanca izq. caminar, der. mirar, RT disparar, LT apuntar, A saltar, B agacharse, X recargar, Y cámara, RB acción, Start pausa
let padAntes = [];
function leerControl(dt) {
  const pads = navigator.getGamepads ? navigator.getGamepads() : []; let gp = null;
  for (const p of pads) if (p && p.connected) { gp = p; break; }
  if (!gp) return;
  const zona = v => Math.abs(v) < 0.15 ? 0 : (v - Math.sign(v) * 0.15) / 0.85;
  const lx = zona(gp.axes[0] || 0), ly = zona(gp.axes[1] || 0), rx = zona(gp.axes[2] || 0), ry = zona(gp.axes[3] || 0);
  const b = i => !!(gp.buttons[i] && (gp.buttons[i].pressed || gp.buttons[i].value > 0.5));
  const nuevo = i => b(i) && !padAntes[i];
  if (estadoJuego !== "jugando") { if (nuevo(9) && estadoJuego === "pausa") seguir(); padAntes = gp.buttons.map((_, i) => b(i)); return; }
  if (lx || ly) { ent.mx = lx; ent.mz = ly; ent.correr = b(10) || ly < -0.95; ent.pad = true; } else if (ent.pad) { ent.mx = ent.mz = 0; ent.correr = false; ent.pad = false; }
  J.yaw -= rx * 2.6 * dt * sens(); J.pitch = clamp(J.pitch - ry * 1.9 * dt * sens(), -1.25, 1.25);
  if (b(7) !== !!padAntes[7]) ent.fuego = b(7);
  J.apuntando = b(6) || (J.apuntando && !padAntes[6] && !b(6) && !ent.padMira ? J.apuntando : false); ent.padMira = b(6);
  if (nuevo(0) && J.enSuelo) { J.vy = 4.6; J.enSuelo = false; }
  if (nuevo(1)) J.agachado = !J.agachado;
  if (nuevo(2)) recargar();
  if (nuevo(3)) cambiarCam();
  if (nuevo(4)) cambiarArma(1);
  if (nuevo(9)) pausar();
  accionPulsada = b(5) || (accionPulsada && !padAntes[5] ? accionPulsada : false);
  padAntes = gp.buttons.map((_, i) => b(i));
}
addEventListener("gamepadconnected", () => feed("🎮 Control conectado"));
function cambiarCam() {
  J.cam = J.cam === "3p" ? "1p" : "3p"; AJ.cam = J.cam; guardarAJ();
  $("#bCam").textContent = J.cam === "3p" ? "3ª" : "1ª";
}

/* ============================================================ fuego de verdad (shader animado) */
const FUEGO_VS = `varying vec2 vUv; void main(){ vUv = uv; vec4 mv = modelViewMatrix * vec4(0.0, 0.0, 0.0, 1.0);
  vec2 esc = vec2(length(modelMatrix[0].xyz), length(modelMatrix[1].xyz)); mv.xy += position.xy * esc; gl_Position = projectionMatrix * mv; }`;
const FUEGO_FS = `uniform float t; uniform float semilla; uniform float intens; uniform float bola; varying vec2 vUv;
  float h(vec2 p){ return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
  float n(vec2 p){ vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f); return mix(mix(h(i), h(i + vec2(1.0, 0.0)), f.x), mix(h(i + vec2(0.0, 1.0)), h(i + vec2(1.0, 1.0)), f.x), f.y); }
  float fbm(vec2 p){ float v = 0.0, a = 0.5; for (int i = 0; i < 4; i++){ v += a * n(p); p *= 2.03; a *= 0.5; } return v; }
  void main(){
    vec2 uv = vUv; float x = (uv.x - 0.5) * 2.0, y = uv.y;
    float ruido = fbm(vec2(uv.x * 3.0 + semilla, uv.y * 2.6 - t * (2.4 - bola * 1.6)));
    float forma = mix((1.0 - y) * (1.0 - abs(x) * (1.1 + y * 1.6)), 1.0 - length(vec2(x, y * 2.0 - 1.0)), bola);
    float f = clamp(forma * 1.7 - ruido * 0.95 - y * 0.25 * (1.0 - bola), 0.0, 1.0);
    vec3 col = mix(vec3(0.75, 0.08, 0.0), vec3(1.0, 0.55, 0.08), smoothstep(0.12, 0.45, f));
    col = mix(col, vec3(1.0, 0.93, 0.7), smoothstep(0.5, 0.85, f));
    float a = smoothstep(0.04, 0.3, f) * intens;
    gl_FragColor = vec4(col * a * 1.6, a);
  }`;
const geoLlama = new THREE.PlaneGeometry(1, 1); geoLlama.translate(0, 0.5, 0);
function matFuego(bola = 0) { return new THREE.ShaderMaterial({uniforms: {t: {value: 0}, semilla: {value: Ralea() * 50}, intens: {value: 1}, bola: {value: bola}}, vertexShader: FUEGO_VS, fragmentShader: FUEGO_FS, transparent: true, depthWrite: false, blending: THREE.AdditiveBlending}); }
const LLAMAS = [];          // {g, p, luz}
function crearLlamas() {
  for (const f of fuegos) {
    if (CAJAS.some(c => c.y1 > 2 && f.p.x > c.x0 - 0.5 && f.p.x < c.x1 + 0.5 && f.p.z > c.z0 - 0.5 && f.p.z < c.z1 + 0.5 && f.p.y < c.y1 - 0.5)) { f.p.y = -50; continue; }
    const g = new THREE.Group(); g.position.copy(f.p); g.position.y = Math.max(0, f.p.y - 0.8);
    for (let k = 0; k < 3; k++) { const m = new THREE.Mesh(geoLlama, matFuego()); m.position.set(raleaE(-0.5, 0.5), 0, raleaE(-0.5, 0.5)); const sc = raleaE(1.4, 2.6); m.scale.set(sc * 0.8, sc, 1); m.frustumCulled = false; g.add(m); }
    escena.add(g); LLAMAS.push({g, p: g.position});
  }
  if (HORA === "noche") for (let k = 0; k < 3; k++) { const l = new THREE.PointLight(0xff7a2a, 0, 26, 1.6); escena.add(l); lucesFuego.push(l); }
}
const lucesFuego = [];
let tLucesF = 0;
function actualizarLlamas(dt, t) {
  for (const L of LLAMAS) { const cerca = L.p.distanceTo(camara.position) < 170; L.g.visible = cerca; if (cerca) for (const m of L.g.children) m.material.uniforms.t.value = t; }
  if (lucesFuego.length) {
    if ((tLucesF -= dt) <= 0) { tLucesF = 0.6; const orden = LLAMAS.filter(l => l.g.visible).sort((a, b) => a.p.distanceToSquared(J.pos) - b.p.distanceToSquared(J.pos)); lucesFuego.forEach((l, i) => { const L = orden[i]; if (L) { l.position.copy(L.p).y += 1.5; l.userData.on = 1; } else l.userData.on = 0; }); }
    for (const l of lucesFuego) l.intensity = l.userData.on ? 7 + Math.sin(t * 17 + l.id) * 1.5 + Math.sin(t * 7.3) * 1.2 : 0;
  }
}
/* ---------- explosiones de película: bola de fuego, onda, escombros, humo y marca en el suelo */
const BOLAS = [], ESCOMB = [], ONDAS = [], MARCAS = [];
for (let i = 0; i < 4; i++) { const g = new THREE.Group(); for (let k = 0; k < 4; k++) { const m = new THREE.Mesh(geoLlama, matFuego(1)); m.frustumCulled = false; g.add(m); } g.visible = false; escena.add(g); BOLAS.push({g, t: 0}); }
const geoEsc = new THREE.DodecahedronGeometry(0.12, 0);
for (let i = 0; i < 36; i++) { const m = new THREE.Mesh(geoEsc, M.escombro); m.visible = false; m.castShadow = true; escena.add(m); ESCOMB.push({m, v: new THREE.Vector3(), w: new THREE.Vector3(), t: 0}); }
const matOnda = new THREE.MeshBasicMaterial({color: 0xffe0b0, transparent: true, opacity: 0.5, depthWrite: false, side: THREE.DoubleSide});
for (let i = 0; i < 3; i++) { const m = new THREE.Mesh(new THREE.RingGeometry(0.85, 1, 40), matOnda.clone()); m.rotation.x = -Math.PI / 2; m.visible = false; escena.add(m); ONDAS.push({m, t: 0}); }
for (let i = 0; i < 16; i++) { const m = new THREE.Mesh(new THREE.CircleGeometry(1, 18), M.crater); m.rotation.x = -Math.PI / 2; m.visible = false; m.renderOrder = 1; escena.add(m); MARCAS.push(m); }
let iBola = 0, iEsc = 0, iOnda = 0, iMarca = 0;
function explosionFX(p) {
  const b = BOLAS[iBola++ % BOLAS.length]; b.g.position.copy(p); b.g.visible = true; b.t = 0;
  b.g.children.forEach(m => { m.position.set(raleaE(-0.8, 0.8), raleaE(-0.3, 0.6), raleaE(-0.8, 0.8)); m.userData.s = raleaE(4, 7); m.material.uniforms.semilla.value = Ralea() * 50; });
  for (let k = 0; k < 10; k++) { const e = ESCOMB[iEsc++ % ESCOMB.length]; e.m.position.copy(p).y += 0.3; e.m.visible = true; e.t = raleaE(2, 3.5); e.v.set(raleaE(-7, 7), raleaE(5, 12), raleaE(-7, 7)); e.w.set(raleaE(-9, 9), raleaE(-9, 9), raleaE(-9, 9)); e.m.scale.setScalar(raleaE(0.6, 1.8)); }
  const o = ONDAS[iOnda++ % ONDAS.length]; o.m.position.set(p.x, 0.15, p.z); o.m.visible = true; o.t = 0;
  if (p.y < 1.2) { const mk = MARCAS[iMarca++ % MARCAS.length]; mk.position.set(p.x, 0.04, p.z); mk.scale.setScalar(raleaE(1.6, 2.4)); mk.visible = true; }
  for (let k = 0; k < 3; k++) chispa(_v4.copy(p).add(_v5.set(raleaE(-1, 1), raleaE(0.5, 2), raleaE(-1, 1))), 3, "humo");
}
function actualizarFX(dt, t) {
  for (const b of BOLAS) if (b.g.visible) {
    b.t += dt; const k = b.t / 0.9;
    if (k >= 1) { b.g.visible = false; continue; }
    b.g.children.forEach(m => { const s = m.userData.s * (0.35 + Math.sqrt(k) * 0.9); m.scale.set(s, s, 1); m.position.y += dt * 1.6; m.material.uniforms.t.value = t; m.material.uniforms.intens.value = (1 - k) * (1 - k) * 1.4; });
  }
  for (const e of ESCOMB) if (e.m.visible) {
    e.t -= dt; e.v.y -= 18 * dt; e.m.position.addScaledVector(e.v, dt); e.m.rotation.x += e.w.x * dt; e.m.rotation.y += e.w.y * dt;
    if (e.m.position.y < 0.06) { e.m.position.y = 0.06; e.v.y *= -0.3; e.v.x *= 0.6; e.v.z *= 0.6; e.w.multiplyScalar(0.6); }
    if (e.t <= 0) e.m.visible = false;
  }
  for (const o of ONDAS) if (o.m.visible) { o.t += dt; const k = o.t / 0.45; o.m.scale.setScalar(1 + k * 11); o.m.material.opacity = 0.55 * (1 - k); if (k >= 1) o.m.visible = false; }
}
/* ---------- casquillos que salen volando */
const CASQ = [];
const matLaton = new THREE.MeshStandardMaterial({color: 0xc9a24a, metalness: 0.9, roughness: 0.3}), matCartucho = new THREE.MeshStandardMaterial({color: 0x9b1c1c, roughness: 0.6});
const geoCasq = new THREE.CylinderGeometry(0.006, 0.006, 0.028, 6);
for (let i = 0; i < 40; i++) { const m = new THREE.Mesh(geoCasq, matLaton); m.visible = false; escena.add(m); CASQ.push({m, v: new THREE.Vector3(), w: 0, t: 0, rebotes: 0}); }
let iCasq = 0;
function casquillo(A) {
  if (A.proy) return;
  const c = CASQ[iCasq++ % CASQ.length], esc = A.id === "escopeta" ? 1.8 : A.id === "pistola" ? 0.8 : 1;
  camara.getWorldDirection(_d); _rt.set(-_d.z, 0, _d.x).normalize();
  if (J.cam === "1p") c.m.position.copy(camara.position).addScaledVector(_d, 0.38).addScaledVector(_rt, 0.12).add(_v5.set(0, -0.1, 0));
  else J.pj.bocaMundo(c.m.position).addScaledVector(_d, -0.55);
  c.m.material = A.id === "escopeta" ? matCartucho : matLaton; c.m.scale.setScalar(esc);
  c.v.copy(_rt).multiplyScalar(raleaE(1.8, 2.8)).add(_v5.set(0, raleaE(1.6, 2.6), 0)).addScaledVector(_d, raleaE(-0.4, 0.2));
  c.w = raleaE(15, 30); c.t = 1.6; c.rebotes = 0; c.m.visible = true;
}
function actualizarCasquillos(dt) {
  for (const c of CASQ) if (c.m.visible) {
    c.t -= dt; c.v.y -= 9.8 * dt; c.m.position.addScaledVector(c.v, dt); c.m.rotation.x += c.w * dt; c.m.rotation.z += c.w * 0.6 * dt;
    if (c.m.position.y < 0.02) { c.m.position.y = 0.02; c.v.y *= -0.35; c.v.x *= 0.5; c.v.z *= 0.5; c.w *= 0.5; if (c.rebotes++ === 0 && c.m.position.distanceTo(J.pos) < 4) sonido("casquillo"); }
    if (c.t <= 0) c.m.visible = false;
  }
}
/* ---------- cámara lenta, rachas y números de daño */
let escalaT = 1, tLenta = 0;
function camaraLenta(seg = 1.4, k = 0.25) { tLenta = seg; escalaT = k; }
const RACHA = {multi: 0, tUlt: -9, racha: 0};
const TXT_MULTI = {2: "¡DOBLE BAJA!", 3: "¡TRIPLE BAJA!", 4: "¡MULTIBAJA!", 5: "¡IMPARABLE!"};
const TXT_RACHA = {5: "RACHA ×5 · ¡EN LLAMAS!", 10: "RACHA ×10 · ¡LOBO FEROZ!", 15: "RACHA ×15 · ¡LEYENDA!", 20: "RACHA ×20 · ¡LOBO ALFA!"};
let tRachaTxt = 0;
function anunciar(t, sub = "") { const r = $("#racha"); r.innerHTML = t + (sub ? "<small>" + sub + "</small>" : ""); r.classList.remove("pop"); void r.offsetWidth; r.classList.add("pop"); tRachaTxt = 2.2; sonido("racha"); }
function registrarBaja(e, cabeza, explosivo) {
  const ahora = performance.now() / 1000;
  RACHA.multi = ahora - RACHA.tUlt < 3.5 ? RACHA.multi + 1 : 1; RACHA.tUlt = ahora; RACHA.racha++;
  if (cabeza) J.cabezas = (J.cabezas || 0) + 1;
  ganarXP(100, "Baja"); if (cabeza) ganarXP(50, "Tiro a la cabeza"); if (explosivo) ganarXP(25, "Explosivo");
  if (RACHA.multi >= 2) { anunciar(TXT_MULTI[Math.min(RACHA.multi, 5)], "+" + 50 * RACHA.multi + " XP"); ganarXP(50 * RACHA.multi, ""); camaraLenta(0.5, 0.45); }
  else if (TXT_RACHA[RACHA.racha]) { anunciar(TXT_RACHA[RACHA.racha], "+" + 20 * RACHA.racha + " XP"); ganarXP(20 * RACHA.racha, ""); }
}
const NUMS = [];
for (let i = 0; i < 14; i++) { const d = document.createElement("div"); d.className = "num"; $("#nums").appendChild(d); NUMS.push({d, p: new THREE.Vector3(), t: 0}); }
let iNum = 0;
function numeroDanio(p, n, tipo) { const q = NUMS[iNum++ % NUMS.length]; q.p.copy(p); q.t = 0.75; q.d.textContent = Math.round(n); q.d.className = "num " + tipo; q.d.style.display = "block"; }
function actualizarNumeros(dt) {
  for (const q of NUMS) if (q.t > 0) {
    q.t -= dt; q.p.y += dt * 1.2; _proj.copy(q.p).project(camara);
    if (q.t <= 0 || _proj.z > 1) { q.d.style.display = "none"; continue; }
    q.d.style.transform = "translate(" + ((_proj.x + 1) / 2 * innerWidth) + "px," + ((1 - _proj.y) / 2 * innerHeight) + "px)"; q.d.style.opacity = Math.min(1, q.t * 3);
  }
  if (tRachaTxt > 0 && (tRachaTxt -= dt) <= 0) $("#racha").classList.remove("pop");
}
/* ---------- rangos, experiencia y camuflajes */
const RANGOS = [["Recluta", 0], ["Soldado", 500], ["Cabo", 1200], ["Sargento", 2200], ["Sargento Primero", 3500], ["Subteniente", 5200], ["Teniente", 7400], ["Capitán", 10000], ["Mayor", 13500], ["Teniente Coronel", 17500], ["Coronel", 22500], ["General de Brigada", 28500], ["General de División", 35500], ["General", 44000], ["Lobo Alfa", 55000]];
PROG.xp = PROG.xp || 0;
const rangoDe = xp => { let r = 0; RANGOS.forEach((q, i) => { if (xp >= q[1]) r = i; }); return r; };
const CAMOS = [
  {id: "estandar", n: "Estándar", r: 0, c: ["#2b2b29", "#3a372f"]},
  {id: "desierto", n: "Desierto", r: 2, c: ["#c8b08a", "#a88d62", "#7d6644"]},
  {id: "bosque", n: "Bosque", r: 3, c: ["#4a5a32", "#2e3a20", "#6b6a42", "#1f241a"]},
  {id: "urbano", n: "Urbano", r: 5, c: ["#8a8d90", "#55585c", "#2d2f31", "#b7b9bb"]},
  {id: "tigre", n: "Tigre", r: 7, c: ["#c77a22", "#151515"], rayas: true},
  {id: "rojo", n: "Rojo sangre", r: 9, c: ["#7a1010", "#2a0606", "#b02020"]},
  {id: "oro", n: "Oro", r: 11, oro: 0xd4a83a},
  {id: "diamante", n: "Diamante", r: 13, oro: 0xbfe6ff},
  {id: "lobo", n: "Lobo dorado", r: 14, c: ["#111111", "#c9a24a", "#e9c46a"], rayas: true, brillo: true},
];
const matCamo = {};
function materialCamo(id) {
  if (matCamo[id]) return matCamo[id];
  const C = CAMOS.find(q => q.id === id) || CAMOS[0]; let m;
  if (C.oro) m = new THREE.MeshStandardMaterial({color: C.oro, metalness: 1, roughness: C.id === "diamante" ? 0.08 : 0.22, envMapIntensity: 1.4});
  else {
    const cv = document.createElement("canvas"); cv.width = cv.height = 256; const g = cv.getContext("2d"), r2 = semilla(id.length * 97);
    g.fillStyle = C.c[0]; g.fillRect(0, 0, 256, 256);
    if (C.rayas) for (let k = 0; k < 18; k++) { g.fillStyle = C.c[1 + (k % (C.c.length - 1))]; g.beginPath(); const y = r2() * 256; g.moveTo(0, y); for (let x = 0; x <= 256; x += 32) g.lineTo(x, y + Math.sin(x / 30 + k) * 14 + r2() * 8); for (let x = 256; x >= 0; x -= 32) g.lineTo(x, y + 6 + r2() * 10); g.fill(); }
    else for (let k = 0; k < 60; k++) { g.fillStyle = C.c[1 + Math.floor(r2() * (C.c.length - 1))]; g.beginPath(); const x = r2() * 256, y = r2() * 256; for (let a = 0; a < 6.28; a += 0.8) g.lineTo(x + Math.cos(a) * (10 + r2() * 22), y + Math.sin(a) * (8 + r2() * 18)); g.fill(); }
    const t = new THREE.CanvasTexture(cv); t.colorSpace = THREE.SRGBColorSpace; t.wrapS = t.wrapT = THREE.RepeatWrapping; t.repeat.set(3, 3);
    m = new THREE.MeshStandardMaterial({map: t, roughness: C.brillo ? 0.35 : 0.7, metalness: C.brillo ? 0.6 : 0.15});
  }
  return (matCamo[id] = m);
}
PROG.camo = PROG.camo || "estandar";
function aplicarCamo(grupo) { if (!grupo || PROG.camo === "estandar") return; const m = materialCamo(PROG.camo); grupo.traverse(o => { if (o.isMesh && o.geometry !== geoProy) o.material = m; }); }
function aplicarCamoTodo() {
  if (J.pj) { J.pj.ponerArma(armaAct().id); aplicarCamo(J.pj.rifle); }
  if (vista.armas) for (const k in vista.armas) { const r = vista.armas[k]; if (PROG.camo === "estandar") { r.traverse(o => { if (o.isMesh && o.userData.matOrig) o.material = o.userData.matOrig; }); } else { r.traverse(o => { if (o.isMesh) { o.userData.matOrig = o.userData.matOrig || o.material; } }); aplicarCamo(r); } }
}
let tGuardarXP = 0;
function ganarXP(n, motivo) {
  if (!n) return;
  const r0 = rangoDe(PROG.xp); PROG.xp += n; J.xpSesion = (J.xpSesion || 0) + n;
  if (motivo) { const d = $("#xpMas"); d.textContent = "+" + n + " " + motivo; d.classList.remove("pop"); void d.offsetWidth; d.classList.add("pop"); }
  pintarXP(); tGuardarXP = 1;
  const r1 = rangoDe(PROG.xp);
  if (r1 > r0) ascenso(r1);
}
function pintarXP() {
  const r = rangoDe(PROG.xp), a = RANGOS[r][1], b = (RANGOS[r + 1] || [0, a + 1])[1];
  $("#xpI").style.width = (r >= RANGOS.length - 1 ? 100 : (PROG.xp - a) / (b - a) * 100) + "%";
  $("#xpR").textContent = RANGOS[r][0].toUpperCase() + " · " + PROG.xp + " XP";
}
function ascenso(r) {
  const nuevo = CAMOS.filter(c => c.r === r);
  const d = $("#ascenso"); $("#ascT").textContent = RANGOS[r][0]; $("#ascS").textContent = nuevo.length ? "Desbloqueaste el camuflaje " + nuevo.map(c => c.n).join(", ") + " · Elegilo en la Armería" : "Seguí así, soldado";
  $("#ascG").innerHTML = "▲".repeat(Math.min(5, 1 + Math.floor(r / 3))); d.classList.remove("oculto", "pop"); void d.offsetWidth; d.classList.add("pop");
  sonido("rango"); vibrar(200); setTimeout(() => d.classList.add("oculto"), 3600);
  guardarPROG();
}
/* ---------- noche: estrellas y linterna · lluvia y relámpagos */
let linterna = null, gotas = null, tRayo = raleaE(8, 18), destRayo = 0;
function crearClima() {
  if (HORA === "noche") {
    const g = new THREE.BufferGeometry(), n = 1400, p = new Float32Array(n * 3);
    for (let i = 0; i < n; i++) { const a = Ralea() * 6.28, e = Math.asin(Ralea() * 0.95 + 0.05), r = 900; p[i * 3] = Math.cos(a) * Math.cos(e) * r; p[i * 3 + 1] = Math.sin(e) * r; p[i * 3 + 2] = Math.sin(a) * Math.cos(e) * r; }
    g.setAttribute("position", new THREE.BufferAttribute(p, 3));
    const est = new THREE.Points(g, new THREE.PointsMaterial({color: 0xffffff, size: 1.6, sizeAttenuation: false, fog: false, transparent: true, opacity: LLUVIA ? 0 : 0.85}));
    est.frustumCulled = false; escena.add(est); window.__estrellas = est;
    linterna = new THREE.SpotLight(0xfff2d8, 40, 48, 0.42, 0.55, 1.3); escena.add(linterna, linterna.target);
  }
  if (LLUVIA) {
    const n = 2200, g = new THREE.BufferGeometry(), p = new Float32Array(n * 6);
    for (let i = 0; i < n; i++) { const x = raleaE(-30, 30), y = raleaE(0, 30), z = raleaE(-30, 30); p.set([x, y, z, x + 0.05, y - 0.7, z], i * 6); }
    g.setAttribute("position", new THREE.BufferAttribute(p, 3));
    gotas = new THREE.LineSegments(g, new THREE.LineBasicMaterial({color: 0xbfcad6, transparent: true, opacity: HORA === "noche" ? 0.35 : 0.45, depthWrite: false}));
    gotas.frustumCulled = false; escena.add(gotas);
    for (const k of ["suelo", "calle", "acera", "pasto", "arena", "techo", "conc"]) if (M[k]) { M[k].roughness = 0.35; M[k].envMapIntensity = 0.9; }
  }
}
function actualizarClima(dt) {
  if (linterna) {
    const base = J.cam === "1p" || estadoJuego !== "jugando" ? camara.position : _v1.set(J.pos.x, J.pos.y + 1.4, J.pos.z);
    camara.getWorldDirection(_d); linterna.position.copy(base).addScaledVector(_rt.set(-_d.z, 0, _d.x).normalize(), 0.25); linterna.target.position.copy(base).addScaledVector(_d, 10);
    linterna.intensity = estadoJuego === "jugando" ? 40 : 0;
  }
  if (gotas) {
    gotas.position.set(camara.position.x, 0, camara.position.z);
    const p = gotas.geometry.attributes.position, a = p.array;
    for (let i = 0; i < a.length; i += 6) { a[i + 1] -= 26 * dt; a[i + 4] -= 26 * dt; if (a[i + 4] < camara.position.y - 18 || a[i + 4] < -1) { const y = camara.position.y + raleaE(5, 20); a[i + 1] = y; a[i + 4] = y - 0.7; } }
    p.needsUpdate = true;
    if ((tRayo -= dt) <= 0) { tRayo = raleaE(9, 22); destRayo = 0.35; setTimeout(() => sonido("trueno"), raleaE(400, 1800)); }
    if (destRayo > 0) { destRayo -= dt; hemi.intensity = AMB.hemiI + (destRayo > 0.25 || (destRayo > 0.1 && destRayo < 0.16) ? 3.5 : 0); if (destRayo <= 0) hemi.intensity = AMB.hemiI; }
  }
}
/* ---------- intro de misión con cámara de cine */
let intro = null;
const RADIOS = ["Lobo, aquí Halcón. Hay hostiles en la zona marcada. Eliminalos a todos.", "Lobo, tienen a un civil retenido. Sacalo vivo y traelo a la base.", "Lobo, el helicóptero va en camino. Llegá al punto de extracción y resistí."];
function iniciarIntro(i) {
  const z = ZONAS[i]; intro = {t: 0, dur: 4.2, z, i};
  $("#intro").classList.remove("oculto"); $("#introN").textContent = "MISIÓN " + (i + 1) + " · " + MAPAS[MAPA_ID].toUpperCase();
  $("#introT").textContent = MISIONES[i].n; $("#introD").textContent = MISIONES[i].d;
  estadoJuego = "intro"; enJuego(false);
}
function actualizarIntro(dt) {
  intro.t += dt; const k = Math.min(1, intro.t / intro.dur), e = k * k * (3 - 2 * k);
  const z = intro.z, desde = _v1.set(z.x + Math.cos(k * 1.2) * 40, 55 - k * 10, z.z + Math.sin(k * 1.2) * 40);
  const hacia = _v2.set(J.pos.x - Math.sin(J.yaw) * 3, J.pos.y + 2.2, J.pos.z - Math.cos(J.yaw) * 3);
  camara.position.lerpVectors(desde, hacia, e * e);
  camara.lookAt(_v3.lerpVectors(_v4.set(z.x, 0, z.z), _v5.set(J.pos.x, 1.5, J.pos.z), e));
  camara.fov = 60; camara.updateProjectionMatrix();
  J.pj.raiz.visible = true; J.pj.raiz.position.copy(J.pos); J.pj.raiz.rotation.y = J.yaw; J.pj.animar(dt, 0);
  if (k >= 1) terminarIntro();
}
function terminarIntro() { if (!intro) return; const mi = intro.i; intro = null; radio("r_m" + mi, RADIOS[mi]); $("#intro").classList.add("oculto"); estadoJuego = "jugando"; enJuego(true); }

/* ============================================================ bucle principal */
const _fw = new THREE.Vector3(), _rt = new THREE.Vector3(), _cam = new THREE.Vector3(), _mira = new THREE.Vector3();
let camDist = 2.6;
function actualizarJugador(dt) {
  if (J.muerto) { J.pj.raiz.visible = J.cam === "3p"; if (!J.pj.rag) J.pj.iniciarRag(1.2); J.pj.actualizarRag(dt); return; }
  if (J.pj.rag) J.pj.revivir();
  let mx = ent.mx, mz = ent.mz, corre = ent.correr;
  if (teclas.KeyW) mz = -1; if (teclas.KeyS) mz = 1; if (teclas.KeyA) mx = -1; if (teclas.KeyD) mx = 1; if (teclas.ShiftLeft && mz < 0) corre = true;
  const L = Math.hypot(mx, mz); if (L > 1) { mx /= L; mz /= L; }
  if (J.apuntando || J.agachado) corre = false;
  const vmax = (corre ? 6.2 : J.apuntando ? 2.2 : J.agachado ? 1.8 : 3.4) * (armaAct().lento || 1) * (armaAct().id === "pistola" ? 1.08 : 1);
  _fw.set(Math.sin(J.yaw), 0, Math.cos(J.yaw)); _rt.set(-Math.cos(J.yaw), 0, Math.sin(J.yaw));
  const antes = _v1.copy(J.pos);
  J.pos.addScaledVector(_fw, -mz * vmax * dt).addScaledVector(_rt, mx * vmax * dt);
  // gravedad / salto
  J.vy -= 13 * dt; J.pos.y += J.vy * dt; if (J.pos.y <= 0) { J.pos.y = 0; J.vy = 0; J.enSuelo = true; }
  chocar(J.pos, 0.38);
  J.vel = lerp(J.vel, antes.distanceTo(J.pos) / Math.max(dt, 1e-4), Math.min(1, dt * 12));
  // disparo
  J.tDisparo -= dt;
  const A = armaAct();
  if (!ent.fuego) J.soltoGatillo = true;
  if (ent.fuego && J.tDisparo <= 0 && (A.auto || J.soltoGatillo)) { dispararJugador(); J.tDisparo = A.cad; J.soltoGatillo = false; }
  J.retroceso = Math.max(0, J.retroceso - dt * 2.5);
  if (J.recargando > 0) { J.recargando -= dt; if (J.recargando <= 0) { const A = armaAct(), m = J.mun[A.id], n = INFINITA() ? A.mag - m.c : Math.min(A.mag - m.c, m.r); m.c += n; if (!INFINITA()) m.r -= n; pintarBalas(); H.recarga.classList.add("oculto"); } }
  // vida se regenera
  J.tHerido += dt; if (J.tHerido > 4 && J.vida < 100) { J.vida = Math.min(100, J.vida + 14 * dt); pintarVida(); }
  // munición del piso
  for (let i = PICKS.length - 1; i >= 0; i--) { const p = PICKS[i]; p.m.rotation.y += dt; p.t -= dt; if (p.t <= 0 || Math.hypot(p.m.position.x - J.pos.x, p.m.position.z - J.pos.z) < 1.2) { if (p.t > 0) { for (const a of ARMAS) J.mun[a.id].r += Math.ceil(a.res / 8); pintarBalas(); feed("+ Munición"); sonido("click"); } escena.remove(p.m); PICKS.splice(i, 1); } }
  // personaje
  J.pj.raiz.position.copy(J.pos); J.pj.raiz.rotation.y = J.yaw; J.pj.apunte = -J.pitch * 0.9;
  J.pj.agacheObj = J.agachado ? 1 : 0; J.pj.recarga = J.recargando > 0 ? 1 - J.recargando / armaAct().recT : 0;
  const relJ = J.vel > 0.3 ? Math.atan2(-mx, -mz) : 0;
  J.pj.animar(dt, J.vel, relJ);
}
function actualizarCamara(dt) {
  const ads = J.apuntando ? 1 : 0; vista.ads = lerp(vista.ads, ads, Math.min(1, dt * 12));
  const A = armaAct(), mira = A.mira && vista.ads > 0.6;   // francotirador: vista por la mira telescópica
  camara.fov = mira ? A.zoom : lerp(70, J.cam === "1p" ? A.zoom : Math.max(A.zoom, 50), vista.ads); camara.updateProjectionMatrix();
  $("#telescopio").classList.toggle("oculto", !mira);
  const alto = J.agachado ? 1.05 : 1.62;
  const cabeza = _v1.set(J.pos.x, J.pos.y + alto, J.pos.z);
  _mira.set(Math.sin(J.yaw) * Math.cos(J.pitch), Math.sin(J.pitch), Math.cos(J.yaw) * Math.cos(J.pitch));
  if (J.cam === "1p" || mira) {
    J.pj.raiz.visible = false; vista.grupo.visible = !mira;
    vista.bob += dt * J.vel * 2.2;
    camara.position.copy(cabeza);
    camara.lookAt(_v2.copy(cabeza).add(_mira));
    // arma de 1ª persona
    const b = Math.sin(vista.bob) * 0.012 * (1 - vista.ads), b2 = Math.abs(Math.cos(vista.bob)) * 0.01 * (1 - vista.ads);
    const rec = J.recargando > 0 ? Math.sin(Math.min(1, (A.recT - J.recargando) / A.recT) * Math.PI) : 0;
    const zc = A.id === "pistola" ? -0.34 : A.id === "granada" ? -0.32 : A.id === "subfusil" ? -0.27 : -0.3;
    vista.grupo.position.set(lerp(0.15, 0, vista.ads) + b, lerp(-0.17, -A.ads, vista.ads) - b2 - rec * 0.25 - J.retroceso * 0.01, lerp(zc, zc + 0.1, vista.ads) + J.retroceso * 0.04);
    vista.grupo.rotation.set(rec * 0.6 + J.retroceso * 0.05, Math.PI + lerp(0.04, 0, vista.ads), rec * 0.4);
    camArma.fov = lerp(62, 50, vista.ads); camArma.updateProjectionMatrix();
  } else {
    J.pj.raiz.visible = true; vista.grupo.visible = false;
    // por encima del hombro derecho
    const lado = lerp(0.72, 0.5, vista.ads), dist = lerp(3.0, 1.5, vista.ads);
    const piv = _v2.copy(cabeza).addScaledVector(_rt.set(-Math.cos(J.yaw), 0, Math.sin(J.yaw)), lado); piv.y += 0.05;
    const atras = _v3.copy(_mira).multiplyScalar(-1);
    // evitar que la cámara atraviese paredes
    const h = rayoMundo(piv, atras, dist + 0.3);
    const dObj = Math.max(0.3, Math.min(dist, h.t - 0.3));
    camDist = dObj < camDist ? dObj : lerp(camDist, dObj, Math.min(1, dt * 4));
    camara.position.copy(piv).addScaledVector(atras, camDist);
    camara.lookAt(_v4.copy(piv).add(_mira));
  }
  if (J.temblor > 0) { camara.position.x += raleaE(-1, 1) * J.temblor * 0.15; camara.position.y += raleaE(-1, 1) * J.temblor * 0.15; }
  // destellos
  if (tDestello > 0) { tDestello -= dt; if (tDestello <= 0) { vista.destello.visible = false; J.pj.destello.visible = false; vista.luz.intensity = 0; } }
  // sombra sigue al jugador
  luzSol.target.position.set(J.pos.x, 0, J.pos.z); luzSol.position.copy(J.pos).addScaledVector(dirLuz, 120);
  // mira (se abre al moverse)
  const ab = 1 + clamp(J.vel / 5, 0, 1) * 1.2 + J.retroceso * 1.4 - vista.ads * 0.7;
  H.mira.style.transform = "scale(" + ab.toFixed(2) + ")"; H.mira.style.opacity = 1; H.mira.classList.toggle("punto", J.cam === "1p" && vista.ads > 0.6 && !A.mira); H.mira.style.display = mira ? "none" : "";
}
const PUNTO_MENU = new THREE.Vector3();
let estadoJuego = "menu", ultimo = performance.now(), tMini = 0, tBand = 0, rehenHerido = 0;
function bucle(ahora) {
  requestAnimationFrame(bucle);
  let dtReal = Math.min(0.05, (ahora - ultimo) / 1000); ultimo = ahora;
  if (tLenta > 0) { tLenta -= dtReal; if (tLenta <= 0) escalaT = 1; }
  const dt = dtReal * escalaT;
  leerControl(dtReal);
  actualizarLlamas(dtReal, ahora / 1000); actualizarFX(dt, ahora / 1000); actualizarClima(dt);
  if (tGuardarXP > 0 && (tGuardarXP -= dtReal) <= 0) guardarPROG();
  if (estadoJuego === "intro") { actualizarIntro(dtReal); for (const e of ENEMIGOS) e.actualizar(0); }
  if (estadoJuego === "jugando") {
    actualizarCasquillos(dt); actualizarNumeros(dtReal); sonidosJugador(dtReal);
    actualizarJugador(dt);
    for (const e of [...ENEMIGOS]) e.actualizar(dt);
    if (REHEN) REHEN.actualizar(dt);
    actualizarMision(dt);
    actualizarEfectos(dt); actualizarProyectiles(dt); actualizarExplosiones(dt);
    if ((tMini -= dt) <= 0) { tMini = 0.1; dibujarMini(); }
    if (tAviso > 0 && (tAviso -= dt) <= 0) H.aviso.style.opacity = 0;
    if (tGolpe > 0 && (tGolpe -= dt) <= 0) H.golpe.style.opacity = 0;
    polvo.position.set(Math.round(J.pos.x / 50) * 50, Math.sin(ahora / 4000) * 0.4, Math.round(J.pos.z / 50) * 50);
    actualizarColumnas(dt, ahora / 1000);
    // humo de incendios
    for (const f of fuegos) if ((f.t -= dt) <= 0) { f.t = 0.35; if (f.p.distanceTo(J.pos) < 150) chispa(f.p, 1, "humo"); }
  } else if (estadoJuego === "menu") {
    // menú de cine: tu soldado en la base con la cámara girando lento
    const P = PUNTO_MENU.set(BASE.x + 2, 0, BASE.z + 8), a = Math.sin(ahora / 7000) * 0.7 + 0.4;
    J.pj.raiz.visible = true; J.pj.raiz.position.copy(P); J.pj.raiz.rotation.y = 0.5; J.pj.apunte = Math.sin(ahora / 2500) * 0.08; J.pj.animar(dt, 0);
    camara.position.set(P.x + Math.sin(a + 0.5) * 3.6, 1.45 + Math.sin(ahora / 5000) * 0.2, P.z + Math.cos(a + 0.5) * 3.6);
    _d.set(P.x - camara.position.x, 0, P.z - camara.position.z).normalize(); _rt.set(-_d.z, 0, _d.x);
    camara.lookAt(P.x - _rt.x * 1.3, 1.2, P.z - _rt.z * 1.3); camara.fov = 45; camara.updateProjectionMatrix();
    luzSol.target.position.set(BASE.x, 0, BASE.z); luzSol.position.set(BASE.x, 0, BASE.z).addScaledVector(dirLuz, 120);
    for (const e of ENEMIGOS) e.pj.mixer.update(dt);
  }
  if (estadoJuego === "jugando") actualizarCamara(dt);
  if (window.__camLibre) { camara.position.copy(window.__camLibre.p); camara.lookAt(window.__camLibre.m); }
  // bandera ondeando
  if (bandera) { tBand += dt; const p = bandera.geometry.attributes.position, b = bandera.userData.base; for (let i = 0; i < p.count; i++) { const x = b[i * 3] + 1.2; p.setZ(i, Math.sin(x * 2.2 - tBand * 5) * 0.12 * x); } p.needsUpdate = true; }
  renderer.clear();
  renderer.render(escena, camara);
  if (estadoJuego === "jugando") {
    marcaObjetivo();
    if (J.cam === "1p" && !J.muerto) { renderer.clearDepth(); renderer.render(escenaArma, camArma); }
  }
}

/* ============================================================ menús */
const menus = ["#mPrincipal", "#mMisiones", "#mAjustes", "#mControles", "#mPausa", "#mFin", "#mArmeria"];
function mostrar(id) { for (const m of menus) $(m).classList.toggle("oculto", m !== id); }
function enJuego(on) { $("#hud").classList.toggle("oculto", !on); $("#ctl").classList.toggle("oculto", !on); }
function menuPrincipal() {
  estadoJuego = "menu"; enJuego(false); mostrar("#mPrincipal"); document.exitPointerLock?.();
  $("#mpProg").textContent = MAPAS[MAPA_ID] + " · " + (PROG[PK] >= 3 ? "operación completada · " + (PROG.bajas || 0) + " hostiles eliminados" : "misión " + (PROG[PK] + 1) + " de 3");
  $("#mpMapa").textContent = "ESCENARIO: " + MAPAS[MAPA_ID].toUpperCase();
  $("#mpHora").textContent = "HORA: " + HORAS[HORA].toUpperCase(); $("#mpClima").textContent = "CLIMA: " + (LLUVIA ? "LLUVIA" : "DESPEJADO");
  const r = rangoDe(PROG.xp); $("#mpRango").textContent = RANGOS[r][0].toUpperCase() + " · " + PROG.xp + " XP";
  $("#mpJugar").textContent = PROG[PK] > 0 && PROG[PK] < 3 ? "CONTINUAR" : "JUGAR";
}
let volverA = "#mPrincipal";
function jugar(mi) {
  iniciarAudio();
  mostrar(null); enJuego(true); estadoJuego = "jugando";
  J.pos.set(BASE.x, 0, BASE.z + 3); J.yaw = Math.PI * 0.75; J.pitch = 0; J.vida = 100; J.muerto = false; llenarMunicion();
  J.pj.ponerArma(armaAct().id); aplicarCamo(J.pj.rifle); mostrarVistaArma(); $("#armaN").textContent = armaAct().n;
  J.tInicio = performance.now(); J.xpSesion = 0; J.cabezas = 0; J.bajas = 0; J.disparos = 0; J.aciertos = 0; RACHA.racha = 0; pintarXP();
  pintarVida(); pintarBalas(); $("#bCam").textContent = J.cam === "3p" ? "3ª" : "1ª";
  empezarMision(mi);
}
window.pausar = () => { if (estadoJuego !== "jugando") return; estadoJuego = "pausa"; enJuego(false); mostrar("#mPausa"); ent.fuego = false; ent.mx = ent.mz = 0; toques.clear(); stick.style.display = "none"; document.exitPointerLock?.(); };
window.atras = () => {
  if (estadoJuego === "jugando") { pausar(); return ""; }
  if (estadoJuego === "pausa") { seguir(); return ""; }
  if (!$("#mPrincipal").classList.contains("oculto")) return "salir";
  menuPrincipal(); return "";
};
function seguir() { mostrar(null); enJuego(true); estadoJuego = "jugando"; ultimo = performance.now(); }
function finJuego(gano) {
  estadoJuego = "fin"; enJuego(false); mostrar("#mFin"); document.exitPointerLock?.();
  $("#finT").textContent = gano ? "OPERACIÓN COMPLETADA" : "FIN";
  const pres = J.disparos ? Math.round(J.aciertos / J.disparos * 100) : 0, min = Math.round((performance.now() - (J.tInicio || performance.now())) / 60000);
  const r = rangoDe(PROG.xp);
  $("#finS").innerHTML = '<div class="stats"><div><b>' + J.bajas + '</b>bajas</div><div><b>' + (J.cabezas || 0) + '</b>a la cabeza</div><div><b>' + pres + '%</b>precisión</div><div><b>' + min + ' min</b>tiempo</div><div><b>+' + (J.xpSesion || 0) + '</b>XP</div></div>'
    + '<div class="rangoFin">' + RANGOS[r][0].toUpperCase() + '</div><div class="barraFin"><i style="width:' + $("#xpI").style.width + '"></i></div>'
    + MAPAS[MAPA_ID] + ' quedó libre. Seguí en paseo libre, repetí misiones o probá otro escenario.';
  sonido("rango");
}
$("#mpJugar").onclick = () => jugar(PROG[PK] < 3 ? PROG[PK] : null);
$("#mpMisiones").onclick = () => {
  const L = $("#listaMis"); L.innerHTML = "";
  MISIONES.forEach((m, i) => { const b = document.createElement("button"); b.innerHTML = (i + 1) + ". " + m.n + (PROG[PK] > i ? " ✓" : ""); b.disabled = i > PROG[PK]; b.onclick = () => jugar(i); L.appendChild(b); });
  mostrar("#mMisiones");
};
$("#misLibre").onclick = () => jugar(null);
$("#mpMapa").onclick = () => { const ks = Object.keys(MAPAS); AJ.mapa = ks[(ks.indexOf(MAPA_ID) + 1) % ks.length]; guardarAJ(); $("#mpMapa").textContent = "Cargando " + MAPAS[AJ.mapa] + "…"; setTimeout(() => location.reload(), 60); };
$("#misVolver").onclick = menuPrincipal;
$("#mpHora").onclick = () => { const ks = Object.keys(HORAS); AJ.hora = ks[(ks.indexOf(HORA) + 1) % ks.length]; guardarAJ(); $("#mpHora").textContent = "Cargando…"; setTimeout(() => location.reload(), 60); };
$("#mpClima").onclick = () => { AJ.clima = LLUVIA ? "despejado" : "lluvia"; guardarAJ(); $("#mpClima").textContent = "Cargando…"; setTimeout(() => location.reload(), 60); };
$("#mpArmeria").onclick = () => {
  const L = $("#listaCamo"), r = rangoDe(PROG.xp); L.innerHTML = "";
  for (const C of CAMOS) {
    const b = document.createElement("button"), libre = r >= C.r;
    const mu = C.oro ? "#" + C.oro.toString(16).padStart(6, "0") : "linear-gradient(135deg," + C.c.join(",") + ")";
    b.className = "camo" + (PROG.camo === C.id ? " on" : ""); b.disabled = !libre;
    b.innerHTML = '<i style="background:' + mu + '"></i>' + C.n + '<small>' + (libre ? (PROG.camo === C.id ? "equipado" : "disponible") : "🔒 " + RANGOS[C.r][0]) + '</small>';
    b.onclick = () => { PROG.camo = C.id; guardarPROG(); aplicarCamoTodo(); $("#mpArmeria").onclick(); };
    L.appendChild(b);
  }
  $("#armRango").textContent = RANGOS[r][0] + " · " + PROG.xp + " XP"; mostrar("#mArmeria");
};
$("#armVolver").onclick = menuPrincipal;
$("#intro").onclick = terminarIntro;
function pintarAjustes() { document.querySelectorAll("#mAjustes .op").forEach(b => b.classList.toggle("on", String(AJ[b.dataset.k]) === b.dataset.v)); }
$("#mpAjustes").onclick = () => { volverA = "#mPrincipal"; pintarAjustes(); mostrar("#mAjustes"); };
$("#paAjustes").onclick = () => { volverA = "#mPausa"; pintarAjustes(); mostrar("#mAjustes"); };
document.querySelectorAll("#mAjustes .op").forEach(b => b.onclick = () => { AJ[b.dataset.k] = b.dataset.v; if (b.dataset.k === "cam") J.cam = b.dataset.v; guardarAJ(); pintarAjustes(); if (b.dataset.k === "sonido" && b.dataset.v === "1") iniciarAudio(); pintarBalas(); });
$("#ajVolver").onclick = () => mostrar(volverA);
$("#mpControles").onclick = () => mostrar("#mControles");
$("#ctVolver").onclick = menuPrincipal;
$("#paSeguir").onclick = seguir;
$("#paReiniciar").onclick = () => { const m = mision ? mision.i : null; seguir(); J.pos.set(BASE.x, 0, BASE.z + 3); empezarMision(m); };
$("#paSalir").onclick = () => { limpiarMision(); mision = null; menuPrincipal(); };
$("#finSeguir").onclick = () => jugar(null);
$("#finMenu").onclick = menuPrincipal;

/* ============================================================ arranque */
const cargaT = $("#cargaT");
function arrancar() {
  cargaT.textContent = "Construyendo la ciudad…";
  setTimeout(() => {
    sembrarHumo(); construirMundo(); crearColumnas(); crearLlamas(); crearClima();
    cargaT.textContent = "Preparando soldados…";
    new GLTFLoader().parse(soldadoGLB.buffer.slice(soldadoGLB.byteOffset, soldadoGLB.byteOffset + soldadoGLB.byteLength), "", g => {
      SOLDADO = g.scene; ANIMS = g.animations;
      J.pj = new Personaje(null); escena.add(J.pj.raiz);
      crearVista(); aplicarCamoTodo(); pintarXP();
      // unos soldados de guardia en la base (decoración)
      renderer.compile(escena, camara);
      $("#carga").remove();
      menuPrincipal();
      requestAnimationFrame(bucle);
      window.__listo = true;
    }, e => { cargaT.textContent = "Error al cargar: " + e; });
  }, 50);
}
window.THREE = THREE; window.__J = J; window.__ganarXP = ganarXP; window.__explosion = p => explosion(p); window.__ENEMIGOS = ENEMIGOS; window.__jugar = jugar; window.__camara = camara; window.__Enemigo = Enemigo; window.__dbg = {ent, teclas, empezarMision, get mision() { return mision; }};
arrancar();
