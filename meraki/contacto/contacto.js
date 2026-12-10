/* Página de contacto: el formulario no manda nada a ningún servidor.
   Solo arma el texto y abre WhatsApp con el mensaje listo para el 6061-8603. */
(function () {
  "use strict";
  var form = document.getElementById("mensaje-form");
  if (!form) return;
  var error = document.getElementById("mensaje-error");
  form.addEventListener("submit", function (e) {
    e.preventDefault();
    var nombre = form.nombre.value.trim();
    var motivo = form.motivo.value;
    var mensaje = form.mensaje.value.trim();
    if (!nombre || !mensaje) {
      error.hidden = false;
      (nombre ? form.mensaje : form.nombre).focus();
      return;
    }
    error.hidden = true;
    var texto = "Hola Meraki, soy " + nombre + ". " + motivo + ": " + mensaje;
    window.location.href = "https://wa.me/50360618603?text=" + encodeURIComponent(texto);
  });
})();
