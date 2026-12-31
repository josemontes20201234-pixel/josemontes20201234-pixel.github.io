# Mide en un Chrome de verdad si algo se sale por la derecha, a varios anchos y con la letra del teléfono más grande. Números inventados.
import re,subprocess,http.server,threading,os
os.makedirs('/tmp/a',exist_ok=True);D='piloto/pruebas/ancho/';F=[]
for v,p in (('antes','meraki-piloto/index.html'),('nueva',D+'nueva.html')):
    h=open(p,encoding='utf8').read();css=''.join(re.findall(r'<style[^>]*>.*?</style>',h,re.S))
    for n in ('impuestos','impHoy','x-inicioImp'):
        open(f'/tmp/a/{v}-{n}.html','w',encoding='utf8').write('<!doctype html><html lang=es><meta charset=utf-8><meta name=viewport content="width=device-width">'+css+open(D+n+'.txt',encoding='utf8').read());F.append((v,n))
J="""<!doctype html><meta charset=utf-8><pre id=o></pre><script>(async()=>{const o=document.getElementById('o');for(const [v,n] of %s)for(const w of [320,360,393,412])for(const z of [1,1.15,1.3]){
const f=document.createElement('iframe');f.style.cssText=`width:${w}px;height:800px;border:0`;f.src=v+'-'+n+'.html';document.body.append(f);await new Promise(r=>f.onload=r);const d=f.contentDocument,W=f.contentWindow;await d.fonts.ready
if(z>1){const T=[...d.querySelectorAll('body *')].map(e=>[e,parseFloat(W.getComputedStyle(e).fontSize)]);T.forEach(([e,s])=>e.style.setProperty('font-size',s*z+'px','important'))}
const S=d.querySelector('main section')||d.querySelector('section'),m=[];for(const a of d.querySelectorAll('article')){const lim=a.getBoundingClientRect().right-parseFloat(W.getComputedStyle(a).paddingRight)+1;if(!a.offsetWidth)continue
const g=d.createTreeWalker(a,4);let t;while(t=g.nextNode()){if(!t.data.trim())continue;const r=d.createRange();r.selectNodeContents(t);for(const q of r.getClientRects())if(q.width&&q.right>lim){m.push(t.data.trim().slice(0,30)+' +'+Math.round(q.right-lim));break}}}
o.textContent+=`MEDIDA ${v} ${n} ${w}px letra x${z}: desborde ${S?S.scrollWidth-S.clientWidth:'?'} · ${m.length?m.slice(0,4).join(' | '):'bien'}\n`;f.remove()}o.textContent+='FIN'})()</script>"""%__import__('json').dumps(F)
open('/tmp/a/i.html','w').write(J);os.chdir('/tmp/a')
s=http.server.ThreadingHTTPServer(('127.0.0.1',8099),type('Q',(http.server.SimpleHTTPRequestHandler,),{'log_message':lambda *a:None}));threading.Thread(target=s.serve_forever,daemon=True).start()
r=subprocess.run(['google-chrome','--headless=new','--no-sandbox','--disable-gpu','--timeout=60000','--virtual-time-budget=60000','--dump-dom','http://127.0.0.1:8099/i.html'],capture_output=True,text=True,timeout=170)
print(re.sub(r'<script.*?</script>','',r.stdout,flags=re.S))
