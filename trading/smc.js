/* Bitácora Trader · motor de lectura del gráfico (Smart Money Concepts + indicadores).
   Todo se calcula aquí con números, sin inteligencia artificial: el analista de IA recibe
   este resumen y razona sobre él, así no inventa niveles. No predice el futuro. */
(function (g) {
  "use strict";

  function ema(c, n) {
    const k = 2 / (n + 1), out = [];
    let e = null;
    for (let i = 0; i < c.length; i++) {
      if (i < n - 1) { out.push(null); continue; }
      if (e === null) { let s = 0; for (let j = i - n + 1; j <= i; j++) s += c[j]; e = s / n; }
      else e = c[i] * k + e * (1 - k);
      out.push(e);
    }
    return out;
  }

  function rsi(c, n = 14) {
    if (c.length <= n) return null;
    let gn = 0, ls = 0;
    for (let i = 1; i <= n; i++) { const d = c[i] - c[i - 1]; if (d > 0) gn += d; else ls -= d; }
    gn /= n; ls /= n;
    for (let i = n + 1; i < c.length; i++) {
      const d = c[i] - c[i - 1];
      gn = (gn * (n - 1) + Math.max(d, 0)) / n;
      ls = (ls * (n - 1) + Math.max(-d, 0)) / n;
    }
    return ls === 0 ? 100 : 100 - 100 / (1 + gn / ls);
  }

  function atr(h, l, c, n = 14) {
    const tr = [];
    for (let i = 1; i < c.length; i++) tr.push(Math.max(h[i] - l[i], Math.abs(h[i] - c[i - 1]), Math.abs(l[i] - c[i - 1])));
    if (tr.length < n) return tr.length ? tr.reduce((a, b) => a + b, 0) / tr.length : 0;
    let a = 0; for (let i = 0; i < n; i++) a += tr[i]; a /= n;
    for (let i = n; i < tr.length; i++) a = (a * (n - 1) + tr[i]) / n;
    return a;
  }

  /* Puntos de giro (fractales): un máximo con n velas más bajas a cada lado. */
  function giros(h, l, n) {
    const sh = new Array(h.length).fill(false), sl = new Array(h.length).fill(false);
    for (let i = n; i < h.length - n; i++) {
      let esH = true, esL = true;
      for (let j = i - n; j <= i + n; j++) {
        if (j === i) continue;
        if (h[j] > h[i] || (j < i && h[j] === h[i])) esH = false;
        if (l[j] < l[i] || (j < i && l[j] === l[i])) esL = false;
      }
      sh[i] = esH; sl[i] = esL;
    }
    return { sh, sl };
  }

  function decimales(p) {
    const a = Math.abs(p);
    if (a >= 1000) return 2;
    if (a >= 10) return 3;
    if (a >= 1) return 4;
    if (a >= 0.01) return 5;
    return 8;
  }

  /* Lee una temporalidad. velas: [{t,o,h,l,c,v}] de la más vieja a la más nueva. */
  function leer(velas, opciones = {}) {
    const n = opciones.n || 3;
    const o = velas.map(x => x.o), h = velas.map(x => x.h), l = velas.map(x => x.l), c = velas.map(x => x.c), v = velas.map(x => x.v || 0);
    const N = c.length;
    if (N < 30) return { error: "Muy pocas velas para leer el gráfico" };
    const precio = c[N - 1];
    const d = decimales(precio);
    const r = x => (x === null || x === undefined || !isFinite(x)) ? null : +x.toFixed(d);
    const A = atr(h, l, c);
    const { sh, sl } = giros(h, l, n);

    /* Estructura: recorre las velas, confirma giros n velas después y marca quiebres por cierre. */
    let altoActivo = null, bajoActivo = null, tendencia = 0;
    const eventos = [], zonasOB = [];
    for (let k = 0; k < N; k++) {
      if (k - n >= 0 && sh[k - n]) altoActivo = { i: k - n, p: h[k - n], roto: false };
      if (k - n >= 0 && sl[k - n]) bajoActivo = { i: k - n, p: l[k - n], roto: false };
      if (altoActivo && !altoActivo.roto && c[k] > altoActivo.p) {
        altoActivo.roto = true;
        const tipo = tendencia === -1 ? "CHoCH alcista" : "BOS alcista";
        tendencia = 1;
        eventos.push({ tipo, nivel: altoActivo.p, vela: k });
        /* Order block alcista: la última vela bajista antes del impulso que rompió. */
        const desde = bajoActivo ? bajoActivo.i : Math.max(0, k - 15);
        for (let j = k - 1; j >= desde; j--) {
          if (c[j] < o[j]) { zonasOB.push({ lado: "demanda", arriba: h[j], abajo: l[j], vela: j, creada: k }); break; }
        }
      }
      if (bajoActivo && !bajoActivo.roto && c[k] < bajoActivo.p) {
        bajoActivo.roto = true;
        const tipo = tendencia === 1 ? "CHoCH bajista" : "BOS bajista";
        tendencia = -1;
        eventos.push({ tipo, nivel: bajoActivo.p, vela: k });
        const desde = altoActivo ? altoActivo.i : Math.max(0, k - 15);
        for (let j = k - 1; j >= desde; j--) {
          if (c[j] > o[j]) { zonasOB.push({ lado: "oferta", arriba: h[j], abajo: l[j], vela: j, creada: k }); break; }
        }
      }
    }

    /* Order blocks vigentes: ni rotos por cierre ni usados (tocados) después de crearse. */
    const obs = zonasOB.map(z => {
      let tocado = false, roto = false;
      for (let k = z.creada + 1; k < N; k++) {
        if (z.lado === "demanda") { if (c[k] < z.abajo) { roto = true; break; } if (l[k] <= z.arriba) tocado = true; }
        else { if (c[k] > z.arriba) { roto = true; break; } if (h[k] >= z.abajo) tocado = true; }
      }
      return Object.assign({}, z, { tocado, roto });
    }).filter(z => !z.roto);
    const ultimosOB = lado => obs.filter(z => z.lado === lado).slice(-2).reverse()
      .map(z => ({ arriba: r(z.arriba), abajo: r(z.abajo), hace_velas: N - 1 - z.vela, ya_tocado: z.tocado }));

    /* Fair Value Gaps sin llenar (huecos de 3 velas mayores a 0.2 ATR). */
    const fvg = [];
    for (let i = 2; i < N; i++) {
      if (l[i] > h[i - 2] && l[i] - h[i - 2] > 0.2 * A) fvg.push({ lado: "alcista", arriba: l[i], abajo: h[i - 2], vela: i });
      if (h[i] < l[i - 2] && l[i - 2] - h[i] > 0.2 * A) fvg.push({ lado: "bajista", arriba: l[i - 2], abajo: h[i], vela: i });
    }
    const fvgAbiertos = fvg.map(z => {
      let lleno = false, mitad = false;
      for (let k = z.vela + 1; k < N; k++) {
        if (z.lado === "alcista") { if (l[k] <= z.abajo) { lleno = true; break; } if (l[k] <= (z.arriba + z.abajo) / 2) mitad = true; }
        else { if (h[k] >= z.arriba) { lleno = true; break; } if (h[k] >= (z.arriba + z.abajo) / 2) mitad = true; }
      }
      return Object.assign({}, z, { lleno, mitad });
    }).filter(z => !z.lleno && N - 1 - z.vela <= 120);
    const ultimosFVG = lado => fvgAbiertos.filter(z => z.lado === lado).slice(-3).reverse()
      .map(z => ({ arriba: r(z.arriba), abajo: r(z.abajo), hace_velas: N - 1 - z.vela, medio_lleno: z.mitad }));

    /* Liquidez: máximos o mínimos iguales que nadie ha barrido, y barridas recientes. */
    const altos = [], bajos = [];
    for (let i = 0; i < N; i++) { if (sh[i]) altos.push({ i, p: h[i] }); if (sl[i]) bajos.push({ i, p: l[i] }); }
    const tol = 0.15 * A;
    const iguales = (lista, arriba) => {
      const out = [];
      for (let a = 0; a < lista.length; a++) for (let b = a + 1; b < lista.length; b++) {
        if (Math.abs(lista[a].p - lista[b].p) <= tol) {
          const nivel = arriba ? Math.max(lista[a].p, lista[b].p) : Math.min(lista[a].p, lista[b].p);
          let barrido = false;
          for (let k = lista[b].i + 1; k < N; k++) if (arriba ? h[k] > nivel : l[k] < nivel) { barrido = true; break; }
          if (!barrido) out.push(r(nivel));
        }
      }
      return [...new Set(out)].slice(-3);
    };
    const barridas = [];
    for (let k = Math.max(1, N - 8); k < N; k++) {
      const prevAltos = altos.filter(x => x.i < k - n), prevBajos = bajos.filter(x => x.i < k - n);
      const ua = prevAltos[prevAltos.length - 1], ub = prevBajos[prevBajos.length - 1];
      if (ua && h[k] > ua.p && c[k] < ua.p) barridas.push({ lado: "arriba", nivel: r(ua.p), hace_velas: N - 1 - k });
      if (ub && l[k] < ub.p && c[k] > ub.p) barridas.push({ lado: "abajo", nivel: r(ub.p), hace_velas: N - 1 - k });
    }

    /* Rango de negociación: del último giro bajo al último alto. Premium arriba del 50 %, descuento abajo. */
    const ua = altos[altos.length - 1], ub = bajos[bajos.length - 1];
    let rango = null;
    if (ua && ub) {
      const top = Math.max(ua.p, ...h.slice(Math.min(ua.i, ub.i))), bot = Math.min(ub.p, ...l.slice(Math.min(ua.i, ub.i)));
      const pos = top > bot ? (precio - bot) / (top - bot) : 0.5;
      rango = { alto: r(top), bajo: r(bot), equilibrio: r((top + bot) / 2), posicion_pct: Math.round(pos * 100), zona: pos > 0.55 ? "premium" : pos < 0.45 ? "descuento" : "equilibrio" };
    }

    /* Indicadores clásicos */
    const e20 = ema(c, 20), e50 = ema(c, 50), e200 = ema(c, 200);
    const volProm = v.slice(-21, -1).reduce((a, b) => a + b, 0) / 20;

    /* Velas de las últimas tres */
    const patrones = [];
    const cuerpo = i => Math.abs(c[i] - o[i]), rangoV = i => h[i] - l[i] || 1e-12;
    const i = N - 1, p = N - 2;
    if (cuerpo(i) / rangoV(i) < 0.1) patrones.push("Doji en la última vela");
    const mechaAbajo = Math.min(o[i], c[i]) - l[i], mechaArriba = h[i] - Math.max(o[i], c[i]);
    if (mechaAbajo > 2 * cuerpo(i) && mechaArriba < cuerpo(i)) patrones.push("Martillo o pin bar alcista (mecha larga abajo)");
    if (mechaArriba > 2 * cuerpo(i) && mechaAbajo < cuerpo(i)) patrones.push("Estrella fugaz o pin bar bajista (mecha larga arriba)");
    if (c[i] > o[i] && c[p] < o[p] && c[i] >= o[p] && o[i] <= c[p]) patrones.push("Envolvente alcista");
    if (c[i] < o[i] && c[p] > o[p] && c[i] <= o[p] && o[i] >= c[p]) patrones.push("Envolvente bajista");
    if (h[i] < h[p] && l[i] > l[p]) patrones.push("Inside bar (vela dentro de la anterior)");

    const ultimoEv = eventos[eventos.length - 1];
    return {
      precio: r(precio),
      velas_leidas: N,
      atr: r(A),
      atr_pct: +(A / precio * 100).toFixed(2),
      estructura: tendencia === 1 ? "alcista" : tendencia === -1 ? "bajista" : "sin definir",
      ultimos_quiebres: eventos.slice(-3).reverse().map(e => ({ tipo: e.tipo, nivel: r(e.nivel), hace_velas: N - 1 - e.vela })),
      ultimo_quiebre: ultimoEv ? ultimoEv.tipo : null,
      giro_alto_reciente: ua ? r(ua.p) : null,
      giro_bajo_reciente: ub ? r(ub.p) : null,
      order_blocks_demanda: ultimosOB("demanda"),
      order_blocks_oferta: ultimosOB("oferta"),
      fvg_alcistas_abiertos: ultimosFVG("alcista"),
      fvg_bajistas_abiertos: ultimosFVG("bajista"),
      liquidez_maximos_iguales: iguales(altos.slice(-8), true),
      liquidez_minimos_iguales: iguales(bajos.slice(-8), false),
      barridas_recientes: barridas.slice(-2),
      rango,
      ema20: r(e20[N - 1]), ema50: r(e50[N - 1]), ema200: r(e200[N - 1]),
      rsi14: (x => x === null ? null : Math.round(x))(rsi(c)),
      volumen_vs_promedio: volProm > 0 ? +(v[N - 1] / volProm).toFixed(2) : null,
      patrones_velas: patrones,
      ultimas_velas: velas.slice(-12).map(x => [r(x.o), r(x.h), r(x.l), r(x.c)])
    };
  }

  /* El guardián del riesgo: cuánto meter para no perder más de tu % si toca el stop. Puro cálculo. */
  function riesgo({ capital, riesgoPct, entrada, stop, tp1, tp2, maxLev, comisionPct, futuros, soloLargo, atrv }) {
    const out = { avisos: [], ok: true };
    if (!(entrada > 0) || !(stop > 0) || entrada === stop) { out.ok = false; out.avisos.push("Falta una entrada y un stop válidos."); return out; }
    const largo = entrada > stop;
    const distPct = Math.abs(entrada - stop) / entrada * 100;
    const arriesgar = capital * riesgoPct / 100;
    const fee = (comisionPct || 0) * 2;
    const tamano = arriesgar / ((distPct + fee) / 100);
    const cantidad = tamano / entrada;
    const lev = futuros ? Math.max(1, Math.ceil(tamano / capital)) : 1;
    const rr = tp => tp ? Math.abs(tp - entrada) / Math.abs(entrada - stop) : null;
    Object.assign(out, { largo, distPct, arriesgar, tamano, cantidad, lev, margen: futuros ? tamano / lev : tamano, rr1: rr(tp1), rr2: rr(tp2) });
    if (largo && tp1 && tp1 <= entrada) out.avisos.push("El objetivo está por debajo de la entrada en un long.");
    if (!largo && tp1 && tp1 >= entrada) out.avisos.push("El objetivo está por encima de la entrada en un short.");
    if (soloLargo && !largo) { out.ok = false; out.avisos.push("En Spot no podés vender en corto. Para un short necesitás Futuros."); }
    if (out.rr1 !== null && out.rr1 < 1.5) out.avisos.push("La ganancia esperada es menor a 1.5 veces lo que arriesgás. No vale la pena.");
    if (soloLargo && tamano > capital) { out.avisos.push("Para respetar tu riesgo necesitarías más capital del que tenés. Usá un stop más cerca o no entrés."); }
    if (futuros && lev > maxLev) { out.ok = false; out.avisos.push("Necesitarías " + lev + "x y tu máximo es " + maxLev + "x. Buscá un stop más cerca o no entrés."); }
    if (atrv && Math.abs(entrada - stop) < 0.5 * atrv) out.avisos.push("El stop está muy pegado: el precio se mueve más que eso en una vela normal y te puede sacar por ruido.");
    if (distPct < fee * 1.5) out.avisos.push("El stop es tan corto que las comisiones se comen buena parte.");
    return out;
  }


  /* Capital.com (CFD): tamaño en unidades para no perder más de tu riesgo.
     valorUnidad = cuántos USD gana o pierde 1 unidad cuando el precio se mueve 1.
     usdPorUnidad = cuánto vale 1 unidad en USD (para el margen). */
  function capitalCFD({ riesgoMax, entrada, stop, tp1, tp2, valorUnidad, usdPorUnidad, lev, monto, minimo, paso }) {
    const out = { avisos: [], ok: true };
    if (!(entrada > 0) || !(stop > 0) || entrada === stop) { out.ok = false; out.avisos.push("Falta una entrada y un stop válidos."); return out; }
    const largo = entrada > stop, dist = Math.abs(entrada - stop);
    const pasoU = paso > 0 ? paso : (minimo > 0 ? minimo : 0.01);
    const abajo = v => Math.floor(v / pasoU + 1e-9) * pasoU;
    let unidades = abajo(riesgoMax / (dist * valorUnidad));
    let recortado = false;
    if (monto > 0 && lev > 0 && unidades * usdPorUnidad / lev > monto) { unidades = abajo(monto * lev / usdPorUnidad); recortado = true; }
    const conMinimo = minimo > 0 ? minimo * dist * valorUnidad : null;
    if (minimo > 0 && unidades < minimo - 1e-12) {
      out.ok = false;
      out.avisos.push("El tamaño mínimo en Capital.com es " + minimo + " y con ese tamaño perderías " + conMinimo.toFixed(2) + " USD si toca el stop, más que tu " + riesgoMax.toFixed(2) + ". No te subo el riesgo: esperá una entrada con el stop más cerca o no entrés.");
      return Object.assign(out, { largo, unidades: 0, conMinimo });
    }
    if (!(unidades > 0)) { out.ok = false; out.avisos.push("Con tu riesgo no alcanza ni para la unidad más chica. Esperá una entrada con el stop más cerca."); return Object.assign(out, { largo, unidades: 0 }); }
    const dec = Math.max(0, Math.min(8, Math.round(-Math.log10(pasoU))));
    unidades = +unidades.toFixed(dec);
    const nocional = unidades * usdPorUnidad, margen = lev > 0 ? nocional / lev : nocional;
    const perdida = unidades * dist * valorUnidad;
    const gana = t => t ? unidades * Math.abs(t - entrada) * valorUnidad : null;
    if (recortado) out.avisos.push("Lo bajé para que el margen no pase de tus " + monto.toFixed(2) + " por operación; así perdés menos que tu máximo.");
    if (largo && tp1 && tp1 <= entrada) out.avisos.push("El objetivo está por debajo de la entrada en una compra.");
    if (!largo && tp1 && tp1 >= entrada) out.avisos.push("El objetivo está por encima de la entrada en una venta.");
    return Object.assign(out, { largo, unidades, nocional, margen, perdida, gana1: gana(tp1), gana2: gana(tp2), conMinimo });
  }


  /* ===== Máquina del tiempo: cuenta lo que pasó en el pasado, no predice =====
     velas: [{o,h,l,c}] de más vieja a más nueva. distStop y distObj en fracción del precio de entrada
     (0.01 = 1 %). Si una vela toca stop y objetivo, cuenta como stop. */
  function azar(semilla) { let a = semilla >>> 0; return () => { a = (a + 0x6D2B79F5) >>> 0; let t = a; t = Math.imul(t ^ (t >>> 15), t | 1); t ^= t + Math.imul(t ^ (t >>> 7), t | 61); return ((t ^ (t >>> 14)) >>> 0) / 4294967296; }; }
  function recorrer(largo, sd, td, pasos) {
    /* pasos(i) devuelve [h, l, c] relativos a la entrada (1 = precio de entrada) o null si se acaban */
    const stop = largo ? 1 - sd : 1 + sd, obj = largo ? 1 + td : 1 - td;
    let ult = 1;
    for (let i = 0; ; i++) {
      const b = pasos(i); if (!b) break;
      const [h, l, c] = b; ult = c;
      if (largo ? l <= stop : h >= stop) return { r: "stop", R: -1 };
      if (largo ? h >= obj : l <= obj) return { r: "obj", R: td / sd };
    }
    const mov = (largo ? ult - 1 : 1 - ult) / sd;
    return { r: "nada", R: Math.max(-1, Math.min(td / sd, mov)) };
  }
  function maquina(velas, { largo = true, distStop, distObj, horizonte = 96, repeticiones = 10000, semilla = 19 } = {}) {
    if (!(distStop > 0) || !(distObj > 0)) return { error: "Falta un stop y un objetivo válidos." };
    if (!Array.isArray(velas) || velas.length < horizonte + 30) return { error: "No hay suficientes velas para contar (" + (velas ? velas.length : 0) + ")." };
    const sd = distStop, td = distObj, R = td / sd, H = horizonte;
    const cuenta = () => ({ stop: 0, obj: 0, nada: 0, n: 0, sumaR: 0 });
    const sumar = (k, x) => { k[x.r]++; k.n++; k.sumaR += x.R; };
    /* 1) Lo que pasó de verdad: entrando al cierre de cada vela del pasado */
    const real = cuenta(), alAzar = cuenta(), contrario = cuenta();
    const rnd = azar(semilla);
    for (let s = 0; s + H < velas.length; s++) {
      const e = velas[s].c;
      const pasos = i => i < H ? [velas[s + 1 + i].h / e, velas[s + 1 + i].l / e, velas[s + 1 + i].c / e] : null;
      sumar(real, recorrer(largo, sd, td, pasos));
      sumar(contrario, recorrer(!largo, sd, td, pasos));
      sumar(alAzar, recorrer(rnd() < 0.5, sd, td, pasos));
    }
    /* 2) Repeticiones: caminos armados con velas del pasado escogidas al azar (misma forma, otro orden) */
    const rel = [];
    for (let k = 1; k < velas.length; k++) { const p = velas[k - 1].c; rel.push([velas[k].h / p, velas[k].l / p, velas[k].c / p]); }
    const rep = cuenta(), rnd2 = azar(semilla + 1);
    for (let j = 0; j < repeticiones; j++) {
      let base = 1;
      const pasos = i => { if (i >= H) return null; const b = rel[Math.floor(rnd2() * rel.length)]; const out = [base * b[0], base * b[1], base * b[2]]; base = out[2]; return out; };
      sumar(rep, recorrer(largo, sd, td, pasos));
    }
    const pct = (k, x) => k.n ? k[x] / k.n * 100 : 0;
    const resumen = k => ({ stop: pct(k, "stop"), obj: pct(k, "obj"), nada: pct(k, "nada"), n: k.n, Rprom: k.n ? k.sumaR / k.n : 0,
      objDeDecididas: (k.stop + k.obj) ? k.obj / (k.stop + k.obj) * 100 : 0 });
    const equilibrio = 100 / (1 + R);
    const r = resumen(real), d = r.objDeDecididas - equilibrio;
    /* las entradas se pisan entre sí (una vela sirve para muchas), así que cuento solo las ventanas que no se pisan */
    const independientes = Math.max(1, Math.floor((velas.length - 1) / H));
    const q = equilibrio / 100, margen = 196 * Math.sqrt(q * (1 - q) / independientes);
    const lectura = Math.abs(d) < Math.max(5, margen) ? "moneda" : d >= 15 ? "fuerte_favor" : d > 0 ? "favor" : d <= -15 ? "fuerte_contra" : "contra";
    return { real: r, repeticiones: resumen(rep), alAzar: resumen(alAzar), contrario: resumen(contrario), equilibrio, R, lectura, margen, independientes, velas: velas.length, horizonte: H };
  }

  const SMC = { leer, riesgo, capitalCFD, maquina, ema, rsi, atr, decimales };
  g.SMC = SMC;
  if (typeof module !== "undefined" && module.exports) module.exports = SMC;
})(typeof window !== "undefined" ? window : globalThis);
