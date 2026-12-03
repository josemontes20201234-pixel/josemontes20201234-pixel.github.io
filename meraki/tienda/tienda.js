/* Tienda Meraki: tarjetas de productos, filtros y el pedido (se guarda en el teléfono mientras se arma). */
(function () {
  var P = window.TIENDA || [];
  var WA = "50360618603";
  var lista = document.getElementById("productos");
  var pedido = [];
  try { pedido = JSON.parse(sessionStorage.getItem("meraki-pedido") || "[]") || []; } catch (e) {}
  var guardar = function () { try { sessionStorage.setItem("meraki-pedido", JSON.stringify(pedido)); } catch (e) {} };
  var dinero = function (n) { return "$" + n.toFixed(2); };
  var esc = function (t) { var d = document.createElement("div"); d.textContent = t; return d.innerHTML; };
  var buscar = function (id) { return P.filter(function (p) { return p.id === id; })[0]; };
  var nombreDe = function (it) { var p = buscar(it.id); return p ? p.n + (p.t[it.v][0] ? " " + p.t[it.v][0] : "") : ""; };
  var precioDe = function (it) { var p = buscar(it.id); return p ? p.t[it.v][1] : 0; };
  pedido = pedido.filter(function (it) { var p = buscar(it.id); return p && p.t[it.v] && it.c > 0; });

  lista.innerHTML = P.map(function (p) {
    var sel = p.t.length > 1
      ? '<label class="sr" for="v-' + p.id + '">Presentación de ' + esc(p.n) + '</label><select id="v-' + p.id + '" data-v>' +
        p.t.map(function (t, i) { return '<option value="' + i + '">' + esc(t[0]) + " · " + dinero(t[1]) + "</option>"; }).join("") + "</select>"
      : "";
    return '<li class="prod" data-cat="' + p.cat + '" data-id="' + p.id + '">' +
      '<div class="prod__foto"><img src="../img/tienda/' + p.id + '.jpg" alt="' + esc(p.n) + ' L3VEL3" width="640" height="640" loading="lazy"></div>' +
      '<div class="prod__cuerpo"><span class="prod__marca">L3VEL3</span><h3 class="prod__nombre">' + esc(p.n) + "</h3>" +
      '<p class="prod__desc">' + esc(p.d) + "</p>" +
      '<div class="prod__abajo">' + sel + '<span class="prod__precio" data-precio>' + dinero(p.t[0][1]) + "</span>" +
      '<button class="boton" type="button" data-agregar>Agregar al pedido</button></div></div></li>';
  }).join("");

  lista.addEventListener("change", function (e) {
    if (!e.target.matches("[data-v]")) return;
    var li = e.target.closest(".prod"), p = buscar(li.dataset.id);
    li.querySelector("[data-precio]").textContent = dinero(p.t[+e.target.value][1]);
    pintarBotones();
  });
  lista.addEventListener("click", function (e) {
    var b = e.target.closest("[data-agregar]"); if (!b) return;
    var li = b.closest(".prod"), s = li.querySelector("[data-v]"), v = s ? +s.value : 0;
    var it = pedido.filter(function (x) { return x.id === li.dataset.id && x.v === v; })[0];
    if (it) it.c++; else pedido.push({ id: li.dataset.id, v: v, c: 1 });
    guardar(); pintar();
  });

  // filtros
  var filtros = document.querySelectorAll(".filtro");
  Array.prototype.forEach.call(filtros, function (f) {
    f.addEventListener("click", function () {
      Array.prototype.forEach.call(filtros, function (g) { g.setAttribute("aria-pressed", g === f ? "true" : "false"); });
      Array.prototype.forEach.call(lista.children, function (li) { li.hidden = !!f.dataset.cat && li.dataset.cat !== f.dataset.cat; });
    });
  });

  var barra = document.getElementById("pedido-barra"), dlg = document.getElementById("pedido-dialogo");
  var texto = function () {
    return pedido.map(function (it) { return "• " + it.c + " × " + nombreDe(it) + " L3VEL3 (" + dinero(precioDe(it) * it.c) + ")"; }).join("\n");
  };
  var total = function () { return pedido.reduce(function (s, it) { return s + precioDe(it) * it.c; }, 0); };
  function pintarBotones() {
    Array.prototype.forEach.call(lista.children, function (li) {
      var s = li.querySelector("[data-v]"), v = s ? +s.value : 0, b = li.querySelector("[data-agregar]");
      var it = pedido.filter(function (x) { return x.id === li.dataset.id && x.v === v; })[0];
      if (it) { b.setAttribute("data-en-pedido", ""); b.textContent = "En tu pedido (" + it.c + ") · agregar otro"; }
      else { b.removeAttribute("data-en-pedido"); b.textContent = "Agregar al pedido"; }
    });
  }
  function pintar() {
    var n = pedido.reduce(function (s, it) { return s + it.c; }, 0);
    barra.hidden = n === 0;
    document.body.classList.toggle("con-pedido", n > 0);
    document.getElementById("pb-cuantos").textContent = n + (n === 1 ? " producto" : " productos");
    document.getElementById("pb-total").textContent = dinero(total());
    document.getElementById("pd-total").textContent = dinero(total());
    document.getElementById("pd-lista").innerHTML = pedido.map(function (it, i) {
      return '<li><span>' + esc(nombreDe(it)) + "<br><small>" + dinero(precioDe(it)) + " c/u</small></span>" +
        '<span><button type="button" data-menos="' + i + '" aria-label="Quitar uno">−</button> ' + it.c +
        ' <button type="button" data-mas="' + i + '" aria-label="Agregar uno">+</button></span></li>';
    }).join("");
    var msj = "Hola Meraki, quiero hacer este pedido de la tienda:\n" + texto() + "\nTotal: " + dinero(total()) + "\n¿Cómo lo pago?";
    document.getElementById("pd-wa").href = "https://wa.me/" + WA + "?text=" + encodeURIComponent(msj);
    document.getElementById("pd-leo").setAttribute("data-leo-texto", "Hola Leo, quiero pedir de la tienda:\n" + texto() + "\nTotal: " + dinero(total()));
    pintarBotones();
    if (n === 0 && dlg.open) dlg.close();
  }
  document.getElementById("pd-lista").addEventListener("click", function (e) {
    var m = e.target.closest("[data-menos]"), s = e.target.closest("[data-mas]");
    if (m) { var i = +m.dataset.menos; pedido[i].c--; if (pedido[i].c <= 0) pedido.splice(i, 1); }
    else if (s) pedido[+s.dataset.mas].c++;
    else return;
    guardar(); pintar();
  });
  document.getElementById("pb-ver").addEventListener("click", function () { if (dlg.showModal) dlg.showModal(); else dlg.setAttribute("open", ""); });
  document.getElementById("pd-cerrar").addEventListener("click", function () { dlg.close(); });
  document.getElementById("pd-leo").addEventListener("click", function () { dlg.close(); });
  pintar();
})();
