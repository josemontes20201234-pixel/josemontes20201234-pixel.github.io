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
const AJ = leer("lobo_aj", {cam: "3p", calidad: "media", sens: "1", dif: "1", sonido: "1", vib: "1"});
const PROG = leer("lobo_prog", {mision: 0, bajas: 0});
const guardarAJ = () => { try { localStorage.setItem("lobo_aj", JSON.stringify(AJ)); } catch (e) {} };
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
renderer.toneMappingExposure = 1.0;
renderer.shadowMap.enabled = !!CAL.sombra;
renderer.shadowMap.type = THREE.PCFSoftShadowMap;
renderer.autoClear = false;

const escena = new THREE.Scene();
const COLOR_NIEBLA = new THREE.Color(0xb8ab94);
escena.fog = new THREE.FogExp2(COLOR_NIEBLA, 0.0095);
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
const sol = new THREE.Vector3();
{
  const cielo = new Sky(); cielo.scale.setScalar(4000);
  const u = cielo.material.uniforms;
  u.turbidity.value = 12; u.rayleigh.value = 2.2; u.mieCoefficient.value = 0.008; u.mieDirectionalG.value = 0.88;
  sol.setFromSphericalCoords(1, THREE.MathUtils.degToRad(90 - 19), THREE.MathUtils.degToRad(215));
  u.sunPosition.value.copy(sol);
  escena.add(cielo);
  const pm = new THREE.PMREMGenerator(renderer);
  const ec = new THREE.Scene(); const c2 = new Sky(); c2.scale.setScalar(100); c2.material.uniforms.sunPosition.value.copy(sol);
  Object.assign(c2.material.uniforms.turbidity, {value: 9}); ec.add(c2);
  escena.environment = pm.fromScene(ec, 0.04).texture;
  escena.environmentIntensity = 0.55;
  escenaArma.environment = null;
}
const hemi = new THREE.HemisphereLight(0xcfdbe6, 0x4f4234, 0.5); escena.add(hemi);
const luzSol = new THREE.DirectionalLight(0xffd6a8, 2.8);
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
      m.castShadow = ![M.suelo, M.calle, M.acera, M.hollin, M.charco].includes(mat); m.receiveShadow = mat !== M.hollin;
      m.matrixAutoUpdate = false; m.updateMatrix(); escena.add(m);
    }
  }
  LOTES.clear();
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
function muro(x0, z0, x1, z1, h = 2.6) {   // muro de concreto entre dos puntos
  const L = Math.hypot(x1 - x0, z1 - z0), ry = Math.atan2(x1 - x0, z1 - z0);
  poner(cajaUV(0.3, h, L, 2.5), M.conc, (x0 + x1) / 2, h / 2, (z0 + z1) / 2, ry);
  agregarCaja(Math.min(x0, x1) - 0.15, Math.max(x0, x1) + 0.15, Math.min(z0, z1) - 0.15, Math.max(z0, z1) + 0.15, h);
  MAPA2D.push([Math.min(x0, x1) - 0.15, Math.min(z0, z1) - 0.15, Math.max(x0, x1) + 0.15, Math.max(z0, z1) + 0.15, 1]);
}
function puesto(x, z, mat) {   // puesto de mercado con toldo
  for (const [a, b] of [[-1.2, -1], [1.2, -1], [-1.2, 1], [1.2, 1]]) poner(new THREE.CylinderGeometry(0.04, 0.04, 2.4, 5), M.poste, x + a, 1.2, z + b);
  poner(new THREE.PlaneGeometry(2.8, 2.4), mat, x, 2.45, z, 0, 1, 1, 1, -Math.PI / 2 + 0.12);
  poner(cajaUV(2.2, 0.85, 1.4, 1), M.madera, x, 0.43, z);
  agregarCaja(x - 1.1, x + 1.1, z - 0.7, z + 0.7, 0.85);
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
  for (let k = 0; k < 70; k++) {   // charcos que reflejan el cielo
    const v = -MAPA + Math.floor(R() * 11) * PASO, t = rr(-MAPA + 10, MAPA - 10), g = new THREE.CircleGeometry(1, 18);
    const [x, z] = R() < 0.5 ? [v + rr(-3.5, 3.5), t] : [t, v + rr(-3.5, 3.5)];
    poner(g, M.charco, x, 0.02, z, 0, rr(0.8, 2.2), rr(0.6, 1.4), 1, -Math.PI / 2, rr(0, 3));
  }
  construirBase(); construirMercado(); construirBodega(); construirHelipuerto();
  // borde del mapa: muro
  for (const s of [-1, 1]) { agregarCaja(-MAPA - 5, MAPA + 5, s * MAPA - 2 + (s > 0 ? 0 : -3), s * MAPA + 2 + (s > 0 ? 3 : 0), 30); agregarCaja(s * MAPA - 2 + (s > 0 ? 0 : -3), s * MAPA + 2 + (s > 0 ? 3 : 0), -MAPA - 5, MAPA + 5, 30); }
  terminarLotes();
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
  sacos(x + 2, z + 10, 0, 4, 3); sacos(x - 9, z + 6, Math.PI / 2, 3.5, 3);
  caja(x + 10, z + 5); caja(x + 11, z + 6.2, 0.8); barril(x - 12, z + 12); barril(x + 12, z + 12);
  carroQuemado(x + 8, z + 26, 1.2);
  rehenPos = {x: x + 4, z: z + 2};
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
function crearRifle() {   // mira hacia +Z, empuñadura en el origen
  const g = new THREE.Group();
  const p = (geo, mat, x, y, z, rx = 0) => { const m = new THREE.Mesh(geo, mat); m.position.set(x, y, z); m.rotation.x = rx; m.castShadow = true; g.add(m); return m; };
  p(new THREE.BoxGeometry(0.06, 0.09, 0.42), MAT_ARMA, 0, 0.04, 0.12);                 // cajón de mecanismos
  p(new THREE.BoxGeometry(0.07, 0.07, 0.3), MAT_ARMA2, 0, 0.045, 0.45);                // guardamanos
  p(new THREE.CylinderGeometry(0.012, 0.012, 0.32, 8), MAT_ARMA, 0, 0.05, 0.72, Math.PI / 2);  // cañón
  p(new THREE.CylinderGeometry(0.02, 0.02, 0.07, 8), MAT_ARMA, 0, 0.05, 0.89, Math.PI / 2);    // bocacha
  p(new THREE.BoxGeometry(0.045, 0.16, 0.08), MAT_ARMA, 0, -0.07, 0.22, -0.25);        // cargador
  p(new THREE.BoxGeometry(0.04, 0.12, 0.05), MAT_ARMA2, 0, -0.06, 0.0, 0.3);           // empuñadura
  p(new THREE.BoxGeometry(0.05, 0.1, 0.28), MAT_ARMA2, 0, 0.0, -0.2);                  // culata
  p(new THREE.BoxGeometry(0.025, 0.02, 0.36), MAT_ARMA, 0, 0.095, 0.2);                // riel
  g.userData.mira = p(new THREE.CylinderGeometry(0.022, 0.022, 0.13, 10), MAT_ARMA, 0, 0.125, 0.14, Math.PI / 2); // mira
  for (let k = 0; k < 6; k++) p(new THREE.BoxGeometry(0.075, 0.012, 0.025), MAT_ARMA, 0, 0.082, 0.33 + k * 0.045);   // ranuras del guardamanos
  p(new THREE.BoxGeometry(0.008, 0.04, 0.05), MAT_ARMA, 0.034, 0.04, 0.06);            // expulsión
  p(new THREE.BoxGeometry(0.03, 0.025, 0.04), MAT_ARMA, 0, 0.11, 0.58);               // mira delantera
  p(new THREE.CylinderGeometry(0.014, 0.014, 0.05, 8), MAT_ARMA2, 0, -0.035, 0.38, Math.PI / 2 - 0.4); // empuñadura delantera
  p(new THREE.BoxGeometry(0.052, 0.035, 0.1), MAT_ARMA2, 0, -0.045, -0.33);             // cantonera
  const boca = new THREE.Object3D(); boca.position.set(0, 0.05, 0.93); g.add(boca); g.userData.boca = boca;
  return g;
}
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
class Personaje {
  constructor(tinte = null, conArma = true) {
    this.raiz = new THREE.Group();
    this.modelo = SkeletonUtils.clone(SOLDADO);
    this.modelo.rotation.y = Math.PI;                 // el soldado viene mirando a -Z
    this.raiz.add(this.modelo);
    this.modelo.traverse(o => {
      if (o.isMesh) { o.castShadow = true; o.receiveShadow = false; o.frustumCulled = false; if (tinte) { o.material = o.material.clone(); o.material.color.multiply(new THREE.Color(tinte)); } }
    });
    this.h = {}; this.modelo.traverse(o => { if (huesoN.includes(o.name)) this.h[o.name] = o; });
    this.mixer = new THREE.AnimationMixer(this.modelo);
    this.acc = {quieto: this.mixer.clipAction(ANIMS[0]), caminar: this.mixer.clipAction(ANIMS[3]), correr: this.mixer.clipAction(ANIMS[1])};
    for (const a of Object.values(this.acc)) { a.play(); a.setEffectiveWeight(0); }
    this.acc.quieto.setEffectiveWeight(1);
    this.pesos = {quieto: 1, caminar: 0, correr: 0};
    this.conArma = conArma;
    if (conArma) { this.rifle = crearRifle(); this.raiz.add(this.rifle); this.destello = crearDestello(); this.rifle.userData.boca.add(this.destello); }
    this.apunte = 0;       // inclinación del arma (radianes)
    this.fase = Ralea() * 10;
  }
  // vel en m/s → mezcla de animaciones
  animar(dt, vel) {
    const obj = vel < 0.25 ? "quieto" : vel < 3.6 ? "caminar" : "correr";
    for (const k in this.pesos) { this.pesos[k] = lerp(this.pesos[k], k === obj ? 1 : 0, Math.min(1, dt * 8)); this.acc[k].setEffectiveWeight(this.pesos[k]); }
    this.acc.caminar.timeScale = clamp(vel / 1.6, 0.6, 1.8); this.acc.correr.timeScale = clamp(vel / 5, 0.8, 1.3);
    this.mixer.update(dt);
    this.raiz.updateMatrixWorld(true);
    if (this.conArma) this.poseArma();
  }
  // brazos sosteniendo el rifle (se sobreescribe la animación)
  poseArma() {
    const p = this.apunte, cp = Math.cos(p), sp = Math.sin(p);
    // puntos en el espacio local del personaje (+Z adelante, -X a la derecha), girados por la inclinación alrededor del hombro
    const piv = [0, 1.42, 0];
    const L = (x, y, z) => { const yy = y - piv[1], zz = z - piv[2]; return _v1.set(x, piv[1] + yy * cp + zz * sp, piv[2] - yy * sp + zz * cp); };
    this.rifle.position.copy(L(-0.12, 1.4, 0.2));
    this.rifle.rotation.set(-p, 0, 0);
    this.alinear("mixamorigRightArm", "mixamorigRightForeArm", L(-0.3, 1.15, 0.05));
    this.alinear("mixamorigRightForeArm", "mixamorigRightHand", L(-0.13, 1.32, 0.2));
    this.alinear("mixamorigLeftArm", "mixamorigLeftForeArm", L(0.08, 1.2, 0.28));
    this.alinear("mixamorigLeftForeArm", "mixamorigLeftHand", L(-0.1, 1.38, 0.55));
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
  bocaMundo(v) { return this.rifle.userData.boca.getWorldPosition(v); }
}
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
    const v = AC.createBufferSource(); v.buffer = ruidoB; v.loop = true; const f = AC.createBiquadFilter(); f.type = "lowpass"; f.frequency.value = 380;
    const g = AC.createGain(); g.gain.value = 0.05; v.connect(f).connect(g).connect(mezcla); v.start();
  } catch (e) { AC = null; }
}
function sonido(tipo, dist = 0) {
  if (!AC || AJ.sonido !== "1") return;
  const t = AC.currentTime, vol = clamp(1 - dist / 140, 0.04, 1);
  const g = AC.createGain(); g.connect(mezcla);
  if (tipo === "disparo") {
    const s = AC.createBufferSource(); s.buffer = ruidoB; const f = AC.createBiquadFilter(); f.type = "lowpass"; f.frequency.value = dist > 5 ? 1400 - Math.min(dist, 100) * 9 : 3200;
    s.connect(f).connect(g); g.gain.setValueAtTime(0.55 * vol, t); g.gain.exponentialRampToValueAtTime(0.001, t + (dist > 5 ? 0.35 : 0.22)); s.start(t, Math.random() * 0.5); s.stop(t + 0.4);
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
  } else if (tipo === "mision") {
    [523, 659, 784].forEach((fr, i) => { const o = AC.createOscillator(); o.type = "triangle"; o.frequency.value = fr; const gg = AC.createGain(); gg.gain.setValueAtTime(0.0001, t + i * 0.14); gg.gain.exponentialRampToValueAtTime(0.18, t + i * 0.14 + 0.02); gg.gain.exponentialRampToValueAtTime(0.001, t + i * 0.14 + 0.5); o.connect(gg).connect(mezcla); o.start(t + i * 0.14); o.stop(t + i * 0.14 + 0.55); });
  }
}
let heliSon = null;
function sonidoHeli(on, vol = 0.3) {
  if (!AC) return;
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
  retroceso: 0, cam: AJ.cam, pj: null, muerto: false, bajas: 0, disparos: 0, aciertos: 0,
};
const vista = {arma: null, brazos: null, bob: 0, ads: 0, destello: null, luz: null};
function crearVista() {
  const g = new THREE.Group();
  const r = crearRifle(); g.add(r); vista.arma = r; r.userData.mira.visible = false;
  r.traverse(o => { if (o.isMesh) { o.material = o.material.clone(); o.material.metalness = 0.1; o.material.roughness = 0.6; o.material.color.multiplyScalar(4.5); o.castShadow = false; } });
  const piel = new THREE.MeshStandardMaterial({color: 0x2b2a24, roughness: 0.9});
  const manga = new THREE.MeshStandardMaterial({color: 0x5a5440, roughness: 1});
  const mano = (x, y, z, rx, ry) => { const b = new THREE.Mesh(new THREE.CylinderGeometry(0.035, 0.045, 0.42, 8), manga); b.position.set(x, y, z); b.rotation.set(rx, ry, 0); g.add(b); const m = new THREE.Mesh(new THREE.SphereGeometry(0.045, 8, 6), piel); m.scale.set(1, 0.8, 1.4); g.add(m); return m; };
  const m1 = mano(0.05, -0.18, -0.12, 1.2, 0.3); m1.position.set(0, -0.04, 0.0);
  const m2 = mano(-0.08, -0.1, 0.25, 1.35, -0.5); m2.position.set(0, 0.0, 0.42);
  g.children[1].position.set(0.08, -0.15, -0.15); g.children[3].position.set(-0.1, -0.07, 0.24);
  vista.destello = crearDestello(); vista.destello.scale.setScalar(0.28); r.userData.boca.add(vista.destello);
  vista.luz = new THREE.PointLight(0xffb560, 0, 8); escena.add(vista.luz);
  g.rotation.y = Math.PI;   // el rifle apunta a +Z; la cámara mira a -Z
  vista.grupo = g; escenaArma.add(g); camArma.add(g); escenaArma.add(camArma);
}

/* ============================================================ enemigos */
const ENEMIGOS = [];
const TINTE_ENEMIGO = 0xa46f5a, TINTE_REHEN = 0x7d9cc0;
class Enemigo {
  constructor(x, z, opc = {}) {
    this.pj = new Personaje(TINTE_ENEMIGO); escena.add(this.pj.raiz);
    this.pos = this.pj.raiz.position.set(x, 0, z); this.yaw = Ralea() * 6.28;
    this.vida = 100; this.estado = opc.estado || "patrulla"; this.casa = {x, z}; this.radio = opc.radio || 14;
    this.mision = opc.mision ?? null; this.grupo = opc.grupo ?? null;
    this.meta = null; this.tEspera = raleaE(0, 3); this.tVista = Ralea() * 0.3; this.veo = false; this.ultimo = null; this.tPerdido = 0;
    this.tDisparo = raleaE(0.5, 1.5); this.rafaga = 0; this.tMov = 0; this.dirLat = Ralea() < 0.5 ? -1 : 1; this.vel = 0;
    this.tMuerto = 0; this.atascado = 0; this.prev = new THREE.Vector3(x, 0, z);
    if (opc.alerta) { this.estado = "combate"; this.ultimo = J.pos.clone(); }
    ENEMIGOS.push(this);
  }
  cabeza(v) { return v.set(this.pos.x, this.pos.y + 1.6, this.pos.z); }
  herir(d, cabeza) {
    if (this.estado === "muerto") return false;
    this.vida -= d; chispa(_v5.set(this.pos.x, this.pos.y + (cabeza ? 1.65 : 1.2), this.pos.z), 4, "sangre");
    if (this.estado !== "combate") { this.estado = "combate"; this.ultimo = J.pos.clone(); alertar(this.pos, 28); }
    if (this.vida <= 0) { this.morir(); return true; }
    return false;
  }
  morir() {
    this.estado = "muerto"; this.tMuerto = 0; this.pj.rifle.visible = false;
    J.bajas++; PROG.bajas = (PROG.bajas || 0) + 1;
    if (Ralea() < 0.6) soltarMunicion(this.pos.x, this.pos.z);
    alMorirEnemigo(this);
  }
  actualizar(dt) {
    const pj = this.pj;
    if (this.estado === "muerto") {
      this.tMuerto += dt;
      const k = Math.min(1, this.tMuerto / 0.55);
      pj.modelo.rotation.x = -k * k * Math.PI / 2; pj.modelo.position.y = 0.15 * k;
      if (this.tMuerto < 0.6) pj.animar(dt * 0.3, 0);
      if (this.tMuerto > 25) { this.quitar(); }
      return;
    }
    const dJ = Math.hypot(J.pos.x - this.pos.x, J.pos.z - this.pos.z);
    const lejos = dJ > 130;
    pj.raiz.visible = dJ < 160;
    // vista (cada 0.3 s)
    if ((this.tVista -= dt) <= 0) {
      this.tVista = 0.3;
      this.veo = false;
      if (!J.muerto && dJ < 70) {
        const ang = Math.abs(angDif(this.yaw, Math.atan2(J.pos.x - this.pos.x, J.pos.z - this.pos.z)));
        const alcance = this.estado === "combate" ? 70 : J.agachado ? 26 : 45;
        if (dJ < alcance && (ang < 1.15 || dJ < 9 || this.estado === "combate") && hayVista(this.cabeza(_v1), _v2.set(J.pos.x, J.pos.y + (J.agachado ? 1.0 : 1.5), J.pos.z))) {
          this.veo = true; this.ultimo = J.pos.clone(); this.tPerdido = 0;
          if (this.estado !== "combate") { this.estado = "combate"; this.tDisparo = raleaE(0.6, 1.2); alertar(this.pos, 25); }
        }
      }
    }
    let mx = 0, mz = 0, rapidez = 0;
    if (this.estado === "patrulla") {
      if (!this.meta) {
        if ((this.tEspera -= dt) <= 0) { const a = Ralea() * 6.28, r = Ralea() * this.radio; this.meta = {x: this.casa.x + Math.cos(a) * r, z: this.casa.z + Math.sin(a) * r}; }
      } else {
        const dx = this.meta.x - this.pos.x, dz = this.meta.z - this.pos.z, d = Math.hypot(dx, dz);
        if (d < 0.6 || this.atascado > 1.5) { this.meta = null; this.tEspera = raleaE(2, 6); this.atascado = 0; }
        else { mx = dx / d; mz = dz / d; rapidez = 1.4; }
      }
    } else if (this.estado === "combate") {
      if (!this.veo) { this.tPerdido += dt; if (this.tPerdido > 12) { this.estado = "patrulla"; this.casa = {x: this.pos.x, z: this.pos.z}; } }
      const obj = this.ultimo || J.pos;
      const dx = obj.x - this.pos.x, dz = obj.z - this.pos.z, d = Math.hypot(dx, dz) || 1;
      if (this.veo) {
        if ((this.tMov -= dt) <= 0) { this.tMov = raleaE(1, 2.5); this.dirLat = Ralea() < 0.5 ? -1 : 1; this.quieto = Ralea() < 0.45; }
        if (d > 32) { mx = dx / d; mz = dz / d; rapidez = 3.2; }
        else if (d < 7) { mx = -dx / d; mz = -dz / d; rapidez = 2; }
        else if (!this.quieto) { mx = -dz / d * this.dirLat; mz = dx / d * this.dirLat; rapidez = 1.8; }
      } else if (d > 2) { mx = dx / d; mz = dz / d; rapidez = 3.4; }
      // mirar al jugador (o al último lugar visto)
      const yObj = Math.atan2(dx, dz);
      this.yaw += angDif(this.yaw, yObj) * Math.min(1, dt * 6);
      // apuntar arma (inclinación)
      pj.apunte = lerp(pj.apunte, Math.atan2((J.pos.y + 1.3) - (this.pos.y + 1.4), d), dt * 5);
      // disparar
      if (this.veo && !J.muerto) {
        this.tDisparo -= dt;
        if (this.tDisparo <= 0) {
          if (this.rafaga <= 0) this.rafaga = 2 + Math.floor(Ralea() * 4);
          this.disparar(dJ);
          this.rafaga--; this.tDisparo = this.rafaga > 0 ? 0.11 : raleaE(0.9, 2.0) / Number(AJ.dif);
        }
      }
    }
    if (this.estado === "patrulla" && (mx || mz)) this.yaw += angDif(this.yaw, Math.atan2(mx, mz)) * Math.min(1, dt * 4);
    // separarse de otros enemigos
    if (!lejos) for (const o of ENEMIGOS) if (o !== this && o.estado !== "muerto") {
      const dx = this.pos.x - o.pos.x, dz = this.pos.z - o.pos.z, d2 = dx * dx + dz * dz;
      if (d2 < 1.5 && d2 > 0.0001) { const d = Math.sqrt(d2); mx += dx / d * 0.8; mz += dz / d * 0.8; rapidez = Math.max(rapidez, 1); }
    }
    this.prev.copy(this.pos);
    const ml = Math.hypot(mx, mz);
    if (ml > 0.01) { this.pos.x += mx / ml * rapidez * dt; this.pos.z += mz / ml * rapidez * dt; }
    chocar(this.pos, 0.4);
    const real = this.prev.distanceTo(this.pos) / Math.max(dt, 1e-4);
    if (rapidez > 0.5 && real < rapidez * 0.3) { this.atascado += dt; if (this.estado === "combate" && this.atascado > 0.6) { this.dirLat *= -1; this.tMov = 1; this.atascado = 0; } }
    this.vel = lerp(this.vel, real, Math.min(1, dt * 10));
    pj.raiz.rotation.y = this.yaw;
    if (!lejos) pj.animar(dt, this.vel); else pj.mixer.update(0);
    if (pj.destello.visible && (this.tDest -= dt) <= 0) pj.destello.visible = false;
  }
  disparar(dJ) {
    const boca = this.pj.bocaMundo(_v1);
    this.pj.destello.visible = true; this.pj.destello.material.rotation = Ralea() * 6; this.tDest = 0.05;
    sonido("disparo", dJ);
    let prob = (0.3 - dJ * 0.005 - (J.vel > 2 ? 0.1 : 0) - (J.agachado ? 0.08 : 0)) * Number(AJ.dif);
    prob = clamp(prob, 0.04, 0.45);
    const pech = _v2.set(J.pos.x, J.pos.y + (J.agachado ? 0.9 : 1.3), J.pos.z);
    if (Ralea() < prob && hayVista(boca, pech)) { traza(boca, pech); herirJugador(raleaE(6, 10), this.pos); }
    else { pech.x += raleaE(-1.5, 1.5); pech.y += raleaE(-0.6, 1.2); pech.z += raleaE(-1.5, 1.5); _d.subVectors(pech, boca).normalize(); const h = rayoMundo(boca, _d, 90); const fin = _v3.copy(boca).addScaledVector(_d, Math.min(h.t, 90)); traza(boca, fin); if (h.t < 90) chispa(fin, 2, "polvo"); }
  }
  quitar() { escena.remove(this.pj.raiz); const i = ENEMIGOS.indexOf(this); if (i >= 0) ENEMIGOS.splice(i, 1); }
}
function alertar(p, r) {
  for (const e of ENEMIGOS) if (e.estado === "patrulla" && Math.hypot(e.pos.x - p.x, e.pos.z - p.z) < r) { e.estado = "combate"; e.ultimo = J.pos.clone(); e.tDisparo = raleaE(0.8, 1.6); }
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
function pintarBalas() { H.balas.innerHTML = J.cargador + " <small>/ " + J.reserva + "</small>"; H.balas.style.color = J.cargador <= 5 ? "#ff6b5a" : "#fff"; }
function pintarVida() { H.vida.style.width = Math.max(0, J.vida) + "%"; H.sangre.style.opacity = clamp((70 - J.vida) / 60, 0, 0.85); }
function dibujarMini() {
  const c = H.mini, W = 264, esc = 1.7, cx = W / 2;
  c.clearRect(0, 0, W, W); c.save(); c.beginPath(); c.arc(cx, cx, cx, 0, 7); c.clip();
  c.fillStyle = "rgba(60,54,44,.75)"; c.fillRect(0, 0, W, W);
  c.translate(cx, cx); c.rotate(J.yaw + Math.PI); c.scale(esc, esc); c.translate(-J.pos.x, -J.pos.z);
  // calles
  c.fillStyle = "rgba(25,25,25,.9)";
  for (let k = 0; k <= 10; k++) { const v = -MAPA + k * PASO; c.fillRect(v - 5, -MAPA, 10, MAPA * 2); c.fillRect(-MAPA, v - 5, MAPA * 2, 10); }
  for (const [x0, z0, x1, z1, t] of MAPA2D) { if (Math.abs(x0 - J.pos.x) > 90 || Math.abs(z0 - J.pos.z) > 90) continue; c.fillStyle = t === 1 ? "#9a917f" : t === 2 ? "#5b4636" : "#6d6a45"; c.fillRect(x0, z0, x1 - x0, z1 - z0); }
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
const MISIONES = [
  {n: "Limpieza del mercado", d: "Hostiles tomaron el mercado del oeste. Eliminalos a todos."},
  {n: "Rescate en la bodega", d: "Hay un civil retenido en la bodega del sur. Sacalo vivo y traelo a la Base Lobo."},
  {n: "Extracción", d: "Llegá al helipuerto del noreste y resistí hasta que llegue el helicóptero."},
];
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
  if (i === null || i >= MISIONES.length) { mision = null; H.obj.textContent = "PASEO LIBRE"; H.objD.textContent = PROG.mision >= 3 ? "Operación completada. La ciudad es tuya." : "Andá donde querás"; return; }
  mision = {i, fase: 0, t: 0};
  const z = ZONAS[i];
  H.obj.textContent = "MISIÓN " + (i + 1) + " · " + MISIONES[i].n;
  aviso("MISIÓN " + (i + 1), MISIONES[i].n, 3.5);
  if (i === 0) {
    for (let k = 0; k < 8; k++) new Enemigo(z.x + raleaE(-13, 13), z.z + raleaE(-12, 12), {mision: 0, radio: 9});
    objetivo = {x: z.x, z: z.z};
  } else if (i === 1) {
    const pts = [[-8, 10], [6, 12], [-10, -1], [10, 2], [0, -14], [-3, 5]];
    for (const [a, b] of pts) new Enemigo(z.x + a, z.z + b, {mision: 1, radio: 5});
    for (let k = 0; k < 3; k++) new Enemigo(z.x + raleaE(-25, 25), z.z + 26 + raleaE(0, 8), {mision: 1, radio: 15});
    REHEN = new Rehen(rehenPos.x, rehenPos.z); REHEN.yaw = Math.PI;
    objetivo = {x: rehenPos.x, z: rehenPos.z};
  } else if (i === 2) {
    objetivo = {x: z.x, z: z.z};
    for (let k = 0; k < 4; k++) new Enemigo(z.x + raleaE(-14, 14), z.z + raleaE(-14, 14), {mision: 2, radio: 10});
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
  sonido("mision"); vibrar(120);
  aviso("MISIÓN CUMPLIDA", MISIONES[i].n, 4);
  if (PROG.mision <= i) { PROG.mision = i + 1; guardarPROG(); }
  J.reserva = Math.max(J.reserva, 210);
  pintarBalas();
  const sig = i + 1;
  mision = null; objetivo = null;
  if (sig >= MISIONES.length) { setTimeout(() => finJuego(true), 1800); return; }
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
        REHEN.sigue = true; mision.fase = 1; objetivo = {x: BASE.x, z: BASE.z}; aviso("REHÉN LIBERADO", "Llevalo a la Base Lobo"); sonido("mision");
        // emboscada en el camino
        const mx = (ZONAS[1].x + BASE.x) / 2, mz = (ZONAS[1].z + BASE.z) / 2;
        for (let k = 0; k < 4; k++) new Enemigo(mx + raleaE(-15, 15), mz + raleaE(-15, 15), {mision: 1, radio: 10});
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
          for (let k = 0; k < n; k++) { const a = Ralea() * 6.28, r = raleaE(45, 60); new Enemigo(clamp(z.x + Math.cos(a) * r, -230, 230), clamp(z.z + Math.sin(a) * r, -230, 230), {mision: 2, alerta: true}); }
          feed("⚠ Llegan más hostiles (" + n + ")");
        }
        if (mision.t <= 25 && !HELI) { HELI = crearHeli(); HELI.position.set(z.x - 150, 60, z.z - 150); escena.add(HELI); sonidoHeli(true, 0.05); }
        if (mision.t <= 0) { mision.fase = 2; H.tiempo.classList.add("oculto"); aviso("¡EL HELICÓPTERO ATERRIZÓ!", "Subí ya"); }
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
  if (Math.hypot(J.pos.x - caja_municion.x, J.pos.z - caja_municion.z) < 2.4 && (J.reserva < 210 || J.cargador < 30) && !accionActual)
    accionActual = {t: "TOMAR MUNICIÓN", dur: 0.6, f: () => { J.reserva = 240; J.vida = 100; pintarVida(); pintarBalas(); sonido("recarga"); feed("+ Munición y vida"); }};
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
  for (let k = 0; k < n; k++) { const e = new Enemigo(x + raleaE(-2, 2), z + raleaE(-2, 2), {radio: 22}); chocar(e.pos, 0.5); g.miembros.push(e); }
  patrullas.push(g);
}
function fallarMision(motivo) { const i = mision.i; aviso("MISIÓN FALLIDA", motivo, 3); mision = null; setTimeout(() => { if (estadoJuego === "jugando") empezarMision(i); }, 2500); }

/* ============================================================ disparo del jugador */
const rayo = new THREE.Vector3(), origen = new THREE.Vector3();
function dispararJugador() {
  if (J.recargando > 0 || J.muerto) return;
  if (J.cargador <= 0) { sonido("click"); if (J.reserva > 0) recargar(); J.tDisparo = 0.25; return; }
  J.cargador--; J.disparos++; pintarBalas();
  sonido("disparo"); vibrar(18); alertar(J.pos, 38);
  // dispersión
  const mov = clamp(J.vel / 5, 0, 1);
  const disp = (J.apuntando ? 0.004 : 0.022) + mov * (J.apuntando ? 0.01 : 0.03) + J.retroceso * 0.02 + (J.enSuelo ? 0 : 0.05);
  camara.getWorldDirection(rayo);
  rayo.x += raleaE(-disp, disp); rayo.y += raleaE(-disp, disp); rayo.z += raleaE(-disp, disp); rayo.normalize();
  origen.copy(camara.position);
  if (J.cam === "3p") { // empezar el rayo a la altura del jugador para no pegarle a cosas detrás de él
    const t = _v1.subVectors(J.pos, origen).dot(rayo); if (t > 0) origen.addScaledVector(rayo, t);
  }
  const MAX = 220;
  const h = rayoMundo(origen, rayo, MAX);
  let mejor = h.t, quien = null, cabeza = false;
  for (const e of ENEMIGOS) {
    if (e.estado === "muerto") continue;
    // cilindro vertical del enemigo
    const ox = origen.x - e.pos.x, oz = origen.z - e.pos.z;
    const a = rayo.x * rayo.x + rayo.z * rayo.z, b = 2 * (ox * rayo.x + oz * rayo.z), c = ox * ox + oz * oz - 0.33 * 0.33;
    const disc = b * b - 4 * a * c; if (disc < 0) continue;
    const t = (-b - Math.sqrt(disc)) / (2 * a); if (t < 0 || t > mejor) continue;
    const y = origen.y + rayo.y * t - e.pos.y; if (y < 0 || y > 1.85) continue;
    mejor = t; quien = e; cabeza = y > 1.52;
  }
  const fin = _v2.copy(origen).addScaledVector(rayo, Math.min(mejor, MAX));
  // destello y traza desde la boca del arma
  const boca = _v3;
  if (J.cam === "3p") { J.pj.bocaMundo(boca); J.pj.destello.visible = true; J.pj.destello.material.rotation = Ralea() * 6; }
  else { vista.arma.userData.boca.getWorldPosition(boca); boca.applyMatrix4(camArma.matrixWorldInverse).applyMatrix4(camara.matrixWorld); vista.destello.visible = true; vista.destello.material.rotation = Ralea() * 6; }
  tDestello = 0.045; vista.luz.position.copy(boca); vista.luz.intensity = 3;
  traza(boca, fin);
  if (quien) {
    J.aciertos++;
    const murio = quien.herir(cabeza ? 100 : raleaE(28, 36), cabeza);
    marcarGolpe(murio); sonido("impacto"); if (murio && cabeza) feed("🎯 ¡Tiro a la cabeza!");
  } else if (mejor < MAX) {
    const n = normalCaja(fin, h.caja); hoyo(fin, n); fin.addScaledVector(n, 0.05);
    chispa(fin, 3, h.caja && h.caja !== "suelo" && h.caja.y1 < 2 ? "chispa" : "polvo");
  }
  // retroceso
  J.retroceso = Math.min(1, J.retroceso + 0.25);
  J.pitch += (J.apuntando ? 0.006 : 0.011); J.yaw += raleaE(-0.004, 0.004);
  if (REHEN && REHEN.sigue) { /* no le pega al rehén: el rayo usa sólo enemigos */ }
}
let tDestello = 0;
function recargar() {
  if (J.recargando > 0 || J.cargador >= 30 || J.reserva <= 0) return;
  J.recargando = 2.1; sonido("recarga"); H.recarga.classList.remove("oculto");
}
function herirJugador(d, desde) {
  if (J.muerto) return;
  J.vida -= d / (J.agachado ? 1.15 : 1); J.tHerido = 0; pintarVida(); sonido("herido"); vibrar(40);
  if (J.vida <= 0) morirJugador();
}
function morirJugador() {
  J.muerto = true; J.vida = 0; pintarVida(); aviso("CAÍSTE EN COMBATE", "Volvés a la Base Lobo…", 3);
  const m = mision ? mision.i : null;
  setTimeout(() => {
    J.muerto = false; J.vida = 100; J.pos.set(BASE.x, 0, BASE.z + 3); J.cargador = 30; J.reserva = Math.max(J.reserva, 150); pintarVida(); pintarBalas();
    for (const e of ENEMIGOS) if (e.estado === "combate" && Math.hypot(e.pos.x - BASE.x, e.pos.z - BASE.z) < 60) { e.estado = "patrulla"; }
    if (m !== null) empezarMision(m);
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
  if (e.code === "KeyR") recargar(); if (e.code === "KeyV") cambiarCam(); if (e.code === "KeyC") J.agachado = !J.agachado;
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
  if (nuevo(9)) pausar();
  accionPulsada = b(5) || (accionPulsada && !padAntes[5] ? accionPulsada : false);
  padAntes = gp.buttons.map((_, i) => b(i));
}
addEventListener("gamepadconnected", () => feed("🎮 Control conectado"));
function cambiarCam() {
  J.cam = J.cam === "3p" ? "1p" : "3p"; AJ.cam = J.cam; guardarAJ();
  $("#bCam").textContent = J.cam === "3p" ? "3ª" : "1ª";
}

/* ============================================================ bucle principal */
const _fw = new THREE.Vector3(), _rt = new THREE.Vector3(), _cam = new THREE.Vector3(), _mira = new THREE.Vector3();
let camDist = 2.6;
function actualizarJugador(dt) {
  if (J.muerto) { J.pj.raiz.visible = J.cam === "3p"; J.pj.modelo.rotation.x = lerp(J.pj.modelo.rotation.x, -Math.PI / 2, dt * 4); return; }
  J.pj.modelo.rotation.x = 0;
  let mx = ent.mx, mz = ent.mz, corre = ent.correr;
  if (teclas.KeyW) mz = -1; if (teclas.KeyS) mz = 1; if (teclas.KeyA) mx = -1; if (teclas.KeyD) mx = 1; if (teclas.ShiftLeft && mz < 0) corre = true;
  const L = Math.hypot(mx, mz); if (L > 1) { mx /= L; mz /= L; }
  if (J.apuntando || J.agachado) corre = false;
  const vmax = corre ? 6.2 : J.apuntando ? 2.2 : J.agachado ? 1.8 : 3.4;
  _fw.set(Math.sin(J.yaw), 0, Math.cos(J.yaw)); _rt.set(-Math.cos(J.yaw), 0, Math.sin(J.yaw));
  const antes = _v1.copy(J.pos);
  J.pos.addScaledVector(_fw, -mz * vmax * dt).addScaledVector(_rt, mx * vmax * dt);
  // gravedad / salto
  J.vy -= 13 * dt; J.pos.y += J.vy * dt; if (J.pos.y <= 0) { J.pos.y = 0; J.vy = 0; J.enSuelo = true; }
  chocar(J.pos, 0.38);
  J.vel = lerp(J.vel, antes.distanceTo(J.pos) / Math.max(dt, 1e-4), Math.min(1, dt * 12));
  // disparo
  J.tDisparo -= dt;
  if ((ent.fuego || corre && false) && J.tDisparo <= 0) { dispararJugador(); J.tDisparo = 0.1; }
  J.retroceso = Math.max(0, J.retroceso - dt * 2.5);
  if (J.recargando > 0) { J.recargando -= dt; if (J.recargando <= 0) { const n = Math.min(30 - J.cargador, J.reserva); J.cargador += n; J.reserva -= n; pintarBalas(); H.recarga.classList.add("oculto"); } }
  // vida se regenera
  J.tHerido += dt; if (J.tHerido > 4 && J.vida < 100) { J.vida = Math.min(100, J.vida + 14 * dt); pintarVida(); }
  // munición del piso
  for (let i = PICKS.length - 1; i >= 0; i--) { const p = PICKS[i]; p.m.rotation.y += dt; p.t -= dt; if (p.t <= 0 || Math.hypot(p.m.position.x - J.pos.x, p.m.position.z - J.pos.z) < 1.2) { if (p.t > 0) { J.reserva += 30; pintarBalas(); feed("+30 balas"); sonido("click"); } escena.remove(p.m); PICKS.splice(i, 1); } }
  // personaje
  J.pj.raiz.position.copy(J.pos); J.pj.raiz.rotation.y = J.yaw; J.pj.apunte = -J.pitch * 0.9;
  J.pj.raiz.position.y = J.pos.y - (J.agachado ? 0.35 : 0);
  J.pj.animar(dt, J.vel * (J.agachado ? 0.6 : 1));
}
function actualizarCamara(dt) {
  const ads = J.apuntando ? 1 : 0; vista.ads = lerp(vista.ads, ads, Math.min(1, dt * 12));
  camara.fov = lerp(70, J.cam === "1p" ? 42 : 50, vista.ads); camara.updateProjectionMatrix();
  const alto = J.agachado ? 1.05 : 1.62;
  const cabeza = _v1.set(J.pos.x, J.pos.y + alto, J.pos.z);
  _mira.set(Math.sin(J.yaw) * Math.cos(J.pitch), Math.sin(J.pitch), Math.cos(J.yaw) * Math.cos(J.pitch));
  if (J.cam === "1p" || J.muerto && false) {
    J.pj.raiz.visible = false; vista.grupo.visible = true;
    vista.bob += dt * J.vel * 2.2;
    camara.position.copy(cabeza);
    camara.lookAt(_v2.copy(cabeza).add(_mira));
    // arma de 1ª persona
    const b = Math.sin(vista.bob) * 0.012 * (1 - vista.ads), b2 = Math.abs(Math.cos(vista.bob)) * 0.01 * (1 - vista.ads);
    const rec = J.recargando > 0 ? Math.sin(Math.min(1, (2.1 - J.recargando) / 2.1) * Math.PI) : 0;
    vista.grupo.position.set(lerp(0.15, 0, vista.ads) + b, lerp(-0.17, -0.128, vista.ads) - b2 - rec * 0.25 - J.retroceso * 0.01, lerp(-0.3, -0.2, vista.ads) + J.retroceso * 0.04);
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
  // destellos
  if (tDestello > 0) { tDestello -= dt; if (tDestello <= 0) { vista.destello.visible = false; J.pj.destello.visible = false; vista.luz.intensity = 0; } }
  // sombra sigue al jugador
  luzSol.target.position.set(J.pos.x, 0, J.pos.z); luzSol.position.copy(J.pos).addScaledVector(sol, 120);
  // mira (se abre al moverse)
  const ab = 1 + clamp(J.vel / 5, 0, 1) * 1.2 + J.retroceso * 1.4 - vista.ads * 0.7;
  H.mira.style.transform = "scale(" + ab.toFixed(2) + ")"; H.mira.style.opacity = 1; H.mira.classList.toggle("punto", J.cam === "1p" && vista.ads > 0.6);
}
let estadoJuego = "menu", ultimo = performance.now(), tMini = 0, tBand = 0, rehenHerido = 0;
function bucle(ahora) {
  requestAnimationFrame(bucle);
  let dt = Math.min(0.05, (ahora - ultimo) / 1000); ultimo = ahora;
  leerControl(dt);
  if (estadoJuego === "jugando") {
    actualizarJugador(dt);
    for (const e of [...ENEMIGOS]) e.actualizar(dt);
    if (REHEN) REHEN.actualizar(dt);
    actualizarMision(dt);
    actualizarEfectos(dt);
    if ((tMini -= dt) <= 0) { tMini = 0.1; dibujarMini(); }
    if (tAviso > 0 && (tAviso -= dt) <= 0) H.aviso.style.opacity = 0;
    if (tGolpe > 0 && (tGolpe -= dt) <= 0) H.golpe.style.opacity = 0;
    polvo.position.set(Math.round(J.pos.x / 50) * 50, Math.sin(ahora / 4000) * 0.4, Math.round(J.pos.z / 50) * 50);
    actualizarColumnas(dt, ahora / 1000);
    // humo de incendios
    for (const f of fuegos) if ((f.t -= dt) <= 0) { f.t = 0.35; if (f.p.distanceTo(J.pos) < 150) chispa(f.p, 1, "humo"); }
  } else if (estadoJuego === "menu") {
    // cámara que da vueltas en el menú
    const a = ahora / 12000; camara.position.set(BASE.x + Math.cos(a) * 60, 34, BASE.z + Math.sin(a) * 60); camara.lookAt(BASE.x, 2, BASE.z);
    luzSol.target.position.set(BASE.x, 0, BASE.z); luzSol.position.set(BASE.x, 0, BASE.z).addScaledVector(sol, 120);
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
const menus = ["#mPrincipal", "#mMisiones", "#mAjustes", "#mControles", "#mPausa", "#mFin"];
function mostrar(id) { for (const m of menus) $(m).classList.toggle("oculto", m !== id); }
function enJuego(on) { $("#hud").classList.toggle("oculto", !on); $("#ctl").classList.toggle("oculto", !on); }
function menuPrincipal() {
  estadoJuego = "menu"; enJuego(false); mostrar("#mPrincipal"); document.exitPointerLock?.();
  $("#mpProg").textContent = PROG.mision >= 3 ? "Operación completada · " + (PROG.bajas || 0) + " hostiles eliminados" : "Progreso: misión " + (PROG.mision + 1) + " de 3";
  $("#mpJugar").textContent = PROG.mision > 0 && PROG.mision < 3 ? "CONTINUAR" : "JUGAR";
}
let volverA = "#mPrincipal";
function jugar(mi) {
  iniciarAudio();
  mostrar(null); enJuego(true); estadoJuego = "jugando";
  J.pos.set(BASE.x, 0, BASE.z + 3); J.yaw = Math.PI * 0.75; J.pitch = 0; J.vida = 100; J.muerto = false; J.cargador = 30; J.reserva = Math.max(J.reserva, 210);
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
  $("#finT").textContent = gano ? "OPERACIÓN LOBO COMPLETADA" : "FIN";
  const pres = J.disparos ? Math.round(J.aciertos / J.disparos * 100) : 0;
  $("#finS").innerHTML = "Hostiles eliminados: <b>" + J.bajas + "</b> · Precisión: <b>" + pres + "%</b><br>La ciudad quedó libre. Podés seguir en paseo libre o repetir misiones.";
}
$("#mpJugar").onclick = () => jugar(PROG.mision < 3 ? PROG.mision : null);
$("#mpMisiones").onclick = () => {
  const L = $("#listaMis"); L.innerHTML = "";
  MISIONES.forEach((m, i) => { const b = document.createElement("button"); b.innerHTML = (i + 1) + ". " + m.n + (PROG.mision > i ? " ✓" : ""); b.disabled = i > PROG.mision; b.onclick = () => jugar(i); L.appendChild(b); });
  mostrar("#mMisiones");
};
$("#misLibre").onclick = () => jugar(null);
$("#misVolver").onclick = menuPrincipal;
function pintarAjustes() { document.querySelectorAll("#mAjustes .op").forEach(b => b.classList.toggle("on", String(AJ[b.dataset.k]) === b.dataset.v)); }
$("#mpAjustes").onclick = () => { volverA = "#mPrincipal"; pintarAjustes(); mostrar("#mAjustes"); };
$("#paAjustes").onclick = () => { volverA = "#mPausa"; pintarAjustes(); mostrar("#mAjustes"); };
document.querySelectorAll("#mAjustes .op").forEach(b => b.onclick = () => { AJ[b.dataset.k] = b.dataset.v; if (b.dataset.k === "cam") J.cam = b.dataset.v; guardarAJ(); pintarAjustes(); if (b.dataset.k === "sonido" && b.dataset.v === "1") iniciarAudio(); });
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
    construirCiudad(); sembrarHumo(); crearColumnas();
    cargaT.textContent = "Preparando soldados…";
    new GLTFLoader().parse(soldadoGLB.buffer.slice(soldadoGLB.byteOffset, soldadoGLB.byteOffset + soldadoGLB.byteLength), "", g => {
      SOLDADO = g.scene; ANIMS = g.animations;
      J.pj = new Personaje(null); escena.add(J.pj.raiz);
      crearVista();
      // unos soldados de guardia en la base (decoración)
      renderer.compile(escena, camara);
      $("#carga").remove();
      menuPrincipal();
      requestAnimationFrame(bucle);
      window.__listo = true;
    }, e => { cargaT.textContent = "Error al cargar: " + e; });
  }, 50);
}
window.THREE = THREE; window.__J = J; window.__ENEMIGOS = ENEMIGOS; window.__jugar = jugar; window.__camara = camara; window.__dbg = {ent, teclas, empezarMision, get mision() { return mision; }};
arrancar();
