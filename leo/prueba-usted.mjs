// Jose, 26 dic 2026: a los clientes no se les habla de vos. Revisa los textos fijos que Leo les manda.
import fs from "fs";
import assert from "assert/strict";
const s = fs.readFileSync(new URL("./src/index.js", import.meta.url), "utf8");
const VOS = /\b(tenés|querés|podés|venís|vení|decime|apartá|apartámela|sos|usás|querías|preguntaste|tomás|gustó tu|te pedimos|te pasa|te esperamos|te aparté|te recuerdo|te escribo|te busco|te aparto|te lo aparto|te ayudo|atenderte|te responde)\b/i;
const fijos = [];
for (const m of s.matchAll(/body: \{? ?text: \{ body: ("(?:[^"\\]|\\.)*")/g)) fijos.push(m[1]);
for (const m of s.matchAll(/body: \{ text: (cuerpo|"(?:[^"\\]|\\.)*") \}/g)) fijos.push(m[1]);
for (const k of ["MENSAJE_SIN_CEREBRO", "REGALO_NAVIDAD", "VENTA_EXTRA_TEXTO", "TEXTO_ANTICIPO", "const cuerpo", "const texto"]) {
  for (const m of s.matchAll(new RegExp(k.replace(" ", "\\s+") + "\\s*=\\s*([^;]+);", "g"))) fijos.push(m[1]);
}
const auto = s.match(/const TEXTO_AUTO = \{([\s\S]*?)\n\};/)[1];
fijos.push(auto);
let n = 0;
for (const t of fijos) { if (/Soy Leo, el asistente de Jose/.test(t)) continue; n++; assert.doesNotMatch(t, VOS, "texto con vos: " + t.slice(0, 120)); }
assert.ok(n >= 12, "revisé " + n + " textos");
assert.match(s, /A los clientes les hablás de USTED/);
assert.match(s, /«quien le atiende», «le esperamos»/);
assert.doesNotMatch(fijos.join(" "), /\b[Ll]o esperamos\b|no lo vemos/);
assert.match(s, /Aunque el cliente te escriba de vos o de tú, vos le seguís hablando de usted/);
console.log("✓ " + n + " textos fijos para clientes, todos sin vos");
// Jose, 27 dic 2026: anticipo de domicilio y Tarjeta Meraki en la décima visita a domicilio
assert.match(s, /se pide de adelanto la mitad del total por transferencia/);
assert.match(s, /la mitad del total en San Salvador, Santa Tecla y eventos/);
assert.match(s, /No puede mandar el adelanto de domicilio/);
assert.match(s, /en la décima visita \(el premio\) el cliente no paga el extra de ir a su casa, pero el corte sí se paga/);
console.log("✓ reglas de anticipo y décima visita a domicilio");
// Jose, 27 dic 2026: los 6 mensajes de Meta, de usted
const pu = s.match(/const PLANTILLAS_USTED = \{([\s\S]*?)\n\};/)[1];
assert.doesNotMatch(pu, VOS, "plantilla con vos");
assert.doesNotMatch(pu, /\b(te|tu|tus)\b/, "plantilla con tú");
assert.equal((pu.match(/^  meraki_\w+_u:/gm) || []).length, 6);
assert.match(pu, /"Sí, apártemelo"/);
assert.match(s, /"sí, apártemelo", "si, apartemelo"/);
console.log("✓ 6 plantillas de usted, sin vos ni tú");
