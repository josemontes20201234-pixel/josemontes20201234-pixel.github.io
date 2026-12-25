/* Bitácora Trader · Máquina del tiempo (solo para practicar)
   Cuenta lo que pasó en el pasado con un stop y un objetivo a la misma distancia que los de la calculadora.
   No predice nada, no usa IA y no toca ninguna cuenta: solo baja velas públicas (Binance) o de Twelve Data. */
(function () {
  "use strict";
  const $ = id => document.getElementById(id);
  const esc = s => String(s ?? "").replace(/[&<>"]/g, ch => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[ch]));
  const f1 = x => Number(x).toLocaleString("es-SV", { maximumFractionDigits: 0 });
  const usd = x => Number(x).toLocaleString("es-SV", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  /* Minutos: velas de 1 min, hasta 2 horas. Horas: velas de 15 min, hasta 1 día. Días: velas de 4 horas, hasta 10 días. */
  const ESTILO = {
    scalping: { tf: "1m", H: 120, txt: "Operaciones de minutos: velas de 1 minuto, se espera hasta 2 horas.", ventana: "2 horas" },
    intradia: { tf: "15m", H: 96, txt: "Operaciones de horas: velas de 15 minutos, se espera hasta 1 día.", ventana: "1 día" },
    swing: { tf: "4h", H: 60, txt: "Operaciones de días: velas de 4 horas, se espera hasta 10 días.", ventana: "10 días" }
  };
  const MIN_TF = { "1m": 1, "15m": 15, "4h": 240 };
  let estilo = "intradia", corrida = 0;
  function pintarEstilo() {
    document.querySelectorAll("#m-estilo button").forEach(b => b.classList.toggle("on", b.dataset.v === estilo));
    $("m-estilo-txt").textContent = ESTILO[estilo].txt;
  }
  function barra(label, pct, color) {
    return '<div class="kv" style="display:block"><div style="display:flex;justify-content:space-between"><span>' + label + '</span><b>' + f1(pct) + ' %</b></div>' +
      '<div style="height:8px;border-radius:4px;background:var(--line);overflow:hidden;margin-top:4px"><div style="height:100%;width:' + Math.max(0, Math.min(100, pct)).toFixed(1) + '%;background:' + color + '"></div></div></div>';
  }
  const LECTURA = {
    moneda: "Es como tirar una moneda: con estas velas no se ve ventaja ni en contra.",
    favor: "En el pasado se inclinó un poco a tu favor. Puede ser suerte de esas semanas.",
    fuerte_favor: "En el pasado le fue bien a esta idea. Aun así, eso fue antes: el mercado cambia.",
    contra: "En el pasado se inclinó en tu contra: tocó el stop más seguido de lo que te conviene.",
    fuerte_contra: "En el pasado le fue mal a esta idea: tocó el stop mucho más seguido de lo que te conviene."
  };
  async function contar() {
    const B = window.Bitacora, E = window.BitacoraEquipo, out = $("m-out");
    const i = B.calcInfo(), mia = ++corrida;
    if (!(i.e > 0 && i.st > 0 && i.tp > 0)) { out.innerHTML = '<div class="alert warn">Poné arriba la entrada, el stop y el objetivo.</div>'; return; }
    if (i.largo ? !(i.st < i.e && i.tp > i.e) : !(i.st > i.e && i.tp < i.e)) { out.innerHTML = '<div class="alert bad">El stop o el objetivo están del lado equivocado. Revisalos en la calculadora.</div>'; return; }
    if (!window.SMC || !E) { out.innerHTML = '<div class="alert warn">Todavía está cargando. Probá en un momento.</div>'; return; }
    const es = ESTILO[estilo];
    $("m-go").disabled = true;
    out.innerHTML = '<p class="muted"><span class="girando"></span> Bajando velas de ' + esc(i.nombre) + '…</p>';
    try {
      const v = await E.velasLargas(i.fuente, i.sym, es.tf, 5000);
      if (mia !== corrida) return;
      const r = SMC.maquina(v, { largo: i.largo, distStop: Math.abs(i.e - i.st) / i.e, distObj: Math.abs(i.tp - i.e) / i.e, horizonte: es.H });
      if (r.error) throw new Error(r.error);
      const dias = Math.round(v.length * MIN_TF[es.tf] / 1440);
      let h = '';
      if (i.perdida > 0) h += '<div class="kv"><dt>Si toca el stop perdés</dt><dd class="big neg">−' + usd(i.perdida) + ' USD</dd></div>';
      h += '<p style="margin:6px 0 0">Entrando ' + (i.largo ? "en compra" : "en venta") + ' en cualquier momento de los últimos ' + f1(dias) + ' días de ' + esc(i.nombre) + ' (' + f1(r.real.n) + ' veces), con el stop y el objetivo a la misma distancia:</p>';
      h += barra("Tocó primero el stop", r.real.stop, "var(--bad)");
      h += barra("Llegó primero al objetivo", r.real.obj, "var(--good)");
      h += barra("No tocó ninguno en " + es.ventana, r.real.nada, "var(--muted)");
      h += '<div class="alert ' + (r.lectura === "moneda" ? "warn" : /favor/.test(r.lectura) ? "good" : "bad") + '"><b>' + esc(LECTURA[r.lectura]) + '</b><br>Con tu relación 1:' + r.R.toFixed(1) + ', para no perder plata tenés que llegar al objetivo en más de ' + f1(r.equilibrio) + ' % de las que se deciden. Aquí llegó en ' + f1(r.real.objDeDecididas) + ' %.</div>';
      h += '<p class="muted" style="margin:0">Para comparar: comprando o vendiendo a la suerte con las mismas distancias, llegó primero al objetivo ' + f1(r.alAzar.objDeDecididas) + ' % de las que se deciden. Mezclando esas velas en 10,000 repeticiones: ' + f1(r.repeticiones.objDeDecididas) + ' %.</p>';
      h += '<div class="alert warn">Esto cuenta lo que ya pasó, no adivina lo que va a pasar. Que algo haya salido bien antes no quiere decir que vuelva a salir bien.</div>';
      h += '<p class="muted" style="margin:0">Velas de ' + (i.fuente === "twelve" ? "Twelve Data" : "Binance") + '. Los precios de Capital.com pueden ser un poco distintos. Si una vela toca el stop y el objetivo a la vez, cuenta como stop.</p>';
      out.innerHTML = h;
    } catch (e) {
      if (mia === corrida) out.innerHTML = '<div class="alert bad">' + esc(e.message || e) + '</div>';
    } finally { if (mia === corrida) $("m-go").disabled = false; }
  }
  function iniciar() {
    if (!$("m-go")) return;
    document.querySelectorAll("#m-estilo button").forEach(b => b.addEventListener("click", () => { estilo = b.dataset.v; pintarEstilo(); }));
    $("m-go").addEventListener("click", contar);
    pintarEstilo();
    window.__maquina = { contar };
  }
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", iniciar); else iniciar();
})();
