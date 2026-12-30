(()=>{
const maps='https://maps.app.goo.gl/ztvWChtwbf371wTP6';
const code=new URL(location.href).searchParams.get('ref');
try{if(/^[A-Z0-9]{8}$/.test(code||''))sessionStorage.setItem('m-ref',code)}catch{}
const share=document.querySelector('#compartir-mapa');
if(share)share.href='https://wa.me/?text='+encodeURIComponent('Meraki Barbershop · Av. Quirino Chávez 91, Mercado Municipal de Apopa, atrás de ex ANTEL. '+maps);
const inv=document.querySelector('#invitar');
if(inv){
 let id=crypto.randomUUID().replaceAll('-','').slice(0,8).toUpperCase();
 try{id=localStorage.getItem('m-invita')||id;localStorage.setItem('m-invita',id)}catch{}
 document.querySelector('#codigo').textContent=id;
 inv.href='https://wa.me/?text='+encodeURIComponent('Te recomiendo a José de Meraki Barbershop, en el Mercado Municipal de Apopa. Conocé sus cortes y horarios en https://merakibarbershop.com/?ref='+id);
}
const boton=document.querySelector('#wa-fijo');
if(boton){
 const pintar=()=>boton.hidden=window.scrollY<320||document.documentElement.classList.contains('leo-abierto');
 addEventListener('scroll',pintar,{passive:true});new MutationObserver(pintar).observe(document.documentElement,{attributeFilter:['class']});pintar()
}
})();
