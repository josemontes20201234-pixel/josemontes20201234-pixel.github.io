// Trabajador temporal: hace un retrato con FLUX.1 [schnell] en Workers AI (cuota gratis diaria de Cloudflare).
// Solo responde a quien trae la clave de un solo uso que el workflow genera; al terminar, el workflow lo borra.
export default {
  async fetch(req, env) {
    if (req.method !== "POST" || !env.CLAVE || req.headers.get("x-clave") !== env.CLAVE) return new Response("no", { status: 403 });
    let b;
    try { b = await req.json(); } catch { return new Response("json", { status: 400 }); }
    const prompt = String(b.prompt || "").slice(0, 2000);
    if (!prompt) return new Response("prompt", { status: 400 });
    const entrada = { prompt, steps: Math.min(8, Math.max(1, Number(b.steps) || 4)) };
    if (Number.isInteger(b.seed)) entrada.seed = b.seed;
    try {
      const r = await env.AI.run("@cf/black-forest-labs/flux-1-schnell", entrada);
      const bin = Uint8Array.from(atob(r.image), (c) => c.charCodeAt(0));
      return new Response(bin, { headers: { "content-type": "image/jpeg" } });
    } catch (e) {
      return new Response(String((e && e.message) || e).slice(0, 300), { status: 502 });
    }
  },
};
