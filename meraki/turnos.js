// La misma colección pública de horas ocupadas que la agenda. Nunca consulta fichas de clientes.
import {initializeApp} from 'https://www.gstatic.com/firebasejs/10.12.2/firebase-app.js';
import {getFirestore,query,collection,where,Timestamp,getDocsFromServer} from 'https://www.gstatic.com/firebasejs/10.12.2/firebase-firestore.js';
import {firebaseConfig} from '/config.js';
const db=getFirestore(initializeApp(firebaseConfig,'portada')), link=document.querySelector('#proxima');
const normal='Consultar horas libres ↗';
function siguiente(now,ocupado,reglas){
 for(let i=0;i<=14;i++){
  const d=new Date(now-21600000+i*86400000),f=d.toISOString().slice(0,10);
  if(d.getUTCDay()===1)continue;
  const cambios=reglas.filter(e=>e.desde<=f&&f<=e.hasta);
  for(const h of [6,7,8,9,10,11,13,14,15,16]){
   const hh=String(h).padStart(2,'0');
   if(Date.parse(f+'T'+hh+':00:00-06:00')<=now+3600000||ocupado.has(f+'_'+hh))continue;
   if(cambios.some(e=>{
    if(e.tipo==='cerrado'||!/^\d\d:\d\d$/.test(e.hora))return true;
    const [a,b]=e.hora.split(':').map(Number),m=a*60+b;
    return e.tipo==='tarde'?h*60<m:e.tipo==='temprano'?(h+1)*60>m:true;
   }))continue;
   const fecha=i===0?'hoy':i===1?'mañana':d.toLocaleDateString('es-SV',{weekday:'short',day:'numeric',month:'short',timeZone:'UTC'});
   return {f,h,label:fecha+' · '+(h%12||12)+':00 '+(h<12?'a. m.':'p. m.')};
  }
 }
}
let last=0;
async function refrescar(){
 if(document.hidden||Date.now()-last<60000)return;
 last=Date.now();link.href='/citas/';link.textContent=normal;
 try{
 const [horario,docs]=await Promise.all([fetch('/api/horario',{cache:'no-store'}).then(r=>r.json()),getDocsFromServer(query(collection(db,'ocupado'),where('cuando','>=',Timestamp.fromMillis(Date.now()-3600000))))]);
 if(horario.sin_leo||!Array.isArray(horario.dias))return;
 const t=siguiente(Date.now(),new Set(docs.docs.map(x=>x.id)),horario.dias);
 if(!t)return;
 link.textContent='Próxima cita · '+t.label+' ↗';link.href='/citas/?dia='+t.f+'&hora='+t.h;
 }catch{link.textContent=normal}
}
refrescar();document.addEventListener('visibilitychange',refrescar);setInterval(refrescar,120000);
