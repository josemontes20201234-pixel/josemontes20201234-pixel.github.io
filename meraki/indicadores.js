(()=>{
if(location.hostname!=='merakibarbershop.com'||navigator.doNotTrack==='1'||navigator.globalPrivacyControl)return;
const contar=evento=>fetch('/api/indicadores?evento='+evento,{method:'POST',credentials:'omit',keepalive:true,referrerPolicy:'no-referrer'}).catch(()=>{});
const path=location.pathname.split('/')[1];
const inicial={citas:'agenda',empresas:'empresa',club:'club',tienda:'tienda',academia:'academia',visagismo:'estilos'};
if(inicial[path])contar(inicial[path]);
const params=new URLSearchParams(location.search);
try{
 const ahora=Date.now(),anterior=Number(sessionStorage.getItem('m-visita'));
 if(!anterior||ahora-anterior>1800000){
  contar('visita');
  const canal=(params.get('utm_source')||document.referrer).toLowerCase();
  contar(['tiktok','facebook','instagram','whatsapp'].find(x=>canal.includes(x))?.replace('whatsapp','viawhatsapp')||'otros');
 }
 sessionStorage.setItem('m-visita',String(ahora));
 if(/^[A-Z0-9]{8}$/.test(params.get('ref')||''))contar('referido');
}catch{}
document.addEventListener('click',e=>{
 const a=e.target.closest('a[href]');if(!a)return;
 if(a.hostname==='wa.me')contar('whatsapp');
 if(['maps.app.goo.gl','waze.com'].includes(a.hostname))contar('mapa');
},true);
document.addEventListener('submit',e=>{if(e.target.id==='solicitud')contar('presupuesto')},true);
document.addEventListener('meraki-cita',()=>contar('reserva'));
})();
