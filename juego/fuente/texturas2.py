# Texturas v2: 1024 px con mapas de relieve (normal) y sombras horneadas
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
rng=np.random.default_rng(11); N=1024
def ruido(n,escalas,seed):
    r=np.random.default_rng(seed); out=np.zeros((n,n)); tot=0
    for i,s in enumerate(escalas):
        a=np.tile(r.random((s,s)),(3,3)); im=Image.fromarray((a*255).astype('uint8')).resize((3*n,3*n),Image.BICUBIC).crop((n,n,2*n,2*n))
        w=1/(1.7**i) if False else (0.55**(len(escalas)-1-i)); out+=np.asarray(im)/255*w; tot+=w
    out/=tot; return (out-out.min())/(out.max()-out.min()+1e-9)
def normal(h,fuerza=4.0):
    dx=np.roll(h,-1,1)-np.roll(h,1,1); dy=np.roll(h,-1,0)-np.roll(h,1,0)
    nx=-dx*fuerza; ny=dy*fuerza; nz=np.ones_like(h); L=np.sqrt(nx*nx+ny*ny+nz*nz)
    return np.stack([(nx/L+1)*127.5,(ny/L+1)*127.5,(nz/L+1)*127.5],-1)
def guardar(a,n,q=84): Image.fromarray(np.clip(a,0,255).astype('uint8')).save('recursos/'+n,quality=q)
def blur(a,r): return np.asarray(Image.fromarray(np.clip(a*255,0,255).astype('uint8')).filter(ImageFilter.GaussianBlur(r)))/255.0
grano=rng.random((N,N))
# ---------- concreto/yeso
n1=ruido(N,(4,8,16,32,64,128,256),1); n2=ruido(N,(2,4,8),2)
hC=0.7*n1+0.3*grano*0.4
colC=0.62+0.18*(n1-0.5)+0.06*(grano-0.5)-0.16*np.clip(n2-0.55,0,1)*2.2
conc=np.stack([colC*208,colC*202,colC*192],-1)
guardar(conc,'concreto.jpg'); guardar(normal(blur(hC,1.2),3),'concreto_n.jpg')
# ---------- fachada con ventana hundida (1 baldosa = 4 m x 3.5 m)
def fachada(base,hbase,nombre,ladrillo=False):
    H=np.array(hbase,float)*0.25+0.6; col=np.array(base,float)
    x0,x1,y0,y1=300,724,250,780          # hueco de ventana
    fr=26
    yy,xx=np.mgrid[0:N,0:N]
    marco=((xx>=x0-fr)&(xx<=x1+fr)&(yy>=y0-fr)&(yy<=y1+fr))&~((xx>=x0)&(xx<=x1)&(yy>=y0)&(yy<=y1))
    hueco=(xx>=x0)&(xx<=x1)&(yy>=y0)&(yy<=y1)
    repisa=(xx>=x0-50)&(xx<=x1+50)&(yy>y1+fr)&(yy<=y1+fr+34)
    franja=(yy<40)|(yy>N-40)      # losa entre pisos
    H[marco]=0.95; H[repisa]=1.0; H[franja]=0.9; H[hueco]=0.0
    tono=lambda m,f: col.__setitem__(m, col[m]*f)
    tono(marco,0.86 if not ladrillo else 1.0)
    if ladrillo:
        cm=np.array([150,145,135])*(0.85+0.15*grano[...,None]); col[marco]=cm[marco]; col[repisa]=cm[repisa]*1.05
    col[repisa]*=1.08; col[franja]*=0.82
    # interior oscuro con gradiente, algunas ventanas con vidrio roto/cortina
    g=np.linspace(0.16,0.04,y1-y0+1)[:,None]
    col[y0:y1+1,x0:x1+1]=np.stack([g*255*0.9,g*255*0.85,g*255*0.8],-1)*(0.8+0.4*grano[y0:y1+1,x0:x1+1,None])
    # sombra horneada dentro del hueco (arriba y lado izquierdo)
    sh=np.clip(1-((yy-y0)/90.0),0,1)*hueco; col*= (1-0.7*sh)[...,None]
    # hollín sobre la ventana y chorreados de suciedad bajo la repisa
    soot=np.exp(-((xx-512)/260.0)**2)*np.clip((y0-fr-yy)/220.0,0,1)*(yy<y0-fr)*(1-np.clip((y0-fr-yy-200)/200,0,1))
    col*=(1-0.5*soot*ruido(N,(8,16,32),5))[...,None]
    streak=np.clip(ruido(N,(64,128),6)[:, :]*1.0,0,1)
    chorro=np.zeros((N,N)); 
    for k in range(6):
        cx=rng.integers(x0-40,x1+40); w=rng.integers(6,22); L=rng.integers(80,240)
        chorro[y1+fr+34:min(N,y1+fr+34+L),max(0,cx-w):cx+w]+=np.linspace(0.35,0,min(N,y1+fr+34+L)-(y1+fr+34))[:,None]
    col*=(1-np.clip(blur(chorro,6),0,0.4))[...,None]
    # AO alrededor del marco
    ao=blur((H>0.85).astype(float),18); col*=(0.92+0.08*(1-ao))[...,None]
    guardar(col,nombre+'.jpg'); guardar(normal(blur(H,1.5),9),nombre+'_n.jpg')
fachada(conc*0.96,hC,'fachada')
lad=np.asarray(Image.open('/tmp/jg/tex/brick_diffuse.jpg').resize((N,N),Image.LANCZOS)).astype(float)*0.88
ladH=np.asarray(Image.open('/tmp/jg/tex/brick_bump.jpg').convert('L').resize((N,N),Image.LANCZOS))/255.0
suc=ruido(N,(4,8,16,32),9); lad*=(0.82+0.3*suc)[...,None]
fachada(lad,ladH,'fachada_ladrillo',True)
guardar(normal(blur(ladH,1),5),'ladrillo_n.jpg')
# ---------- techo
guardar(conc*0.66,'techo.jpg')
# ---------- asfalto y calle (10 m)
n3=ruido(N,(8,16,32,64,128),13); g2=rng.random((N,N))
hA=0.5*n3+0.5*g2
a=0.2+0.08*(n3-0.5)+0.1*(g2-0.5)
asf=np.stack([a*255,a*252,a*250],-1)
im=Image.fromarray(np.clip(asf,0,255).astype('uint8')); d=ImageDraw.Draw(im); hI=Image.fromarray((hA*255).astype('uint8')); dh=ImageDraw.Draw(hI)
for k in range(9):
    x,y=rng.integers(0,N,2); pts=[(int(x),int(y))]
    for j in range(16): x+=rng.integers(-40,41); y+=rng.integers(-40,41); pts.append((int(x),int(y)))
    d.line(pts,fill=(22,22,24),width=3); dh.line(pts,fill=0,width=4)
asf=np.asarray(im).astype(float); hA=np.asarray(hI)/255.0
# manchas de aceite / humedad
man=np.clip(ruido(N,(3,6,12),14)-0.62,0,1)*2.5; asf*=(1-0.35*man)[...,None]
guardar(asf,'asfalto.jpg')
calle=Image.fromarray(np.clip(asf,0,255).astype('uint8')); d=ImageDraw.Draw(calle)
for yy0 in range(0,N,256): d.rectangle([N//2-8,yy0+40,N//2+8,yy0+170],fill=(196,170,84))
for x0 in (34,N-46): d.rectangle([x0,0,x0+12,N],fill=(178,176,168))
ca=np.asarray(calle).astype(float); desg=ruido(N,(16,32,64),15); ca=ca*(desg[...,None]>0.3)+asf*(desg[...,None]<=0.3)
guardar(ca,'calle.jpg'); guardar(normal(blur(hA,0.8),5),'asfalto_n.jpg')
# ---------- acera: losas de 1 m (baldosa de textura = 2 m)
hS=np.ones((N,N))*0.8; col=conc.copy()*1.02
for k in (0,N//2):
    hS[:,max(0,k-5):k+5]=0.3; hS[max(0,k-5):k+5,:]=0.3; col[:,max(0,k-4):k+4]*=0.6; col[max(0,k-4):k+4,:]*=0.6
hS[:,N-5:]=0.3; hS[N-5:,:]=0.3
hS=hS+0.15*n1
guardar(col,'acera.jpg'); guardar(normal(blur(hS,1.5),5),'acera_n.jpg')
# ---------- tierra
n4=ruido(N,(8,16,32,64,128,256),21); t=0.45+0.25*(n4-0.5)+0.12*(rng.random((N,N))-0.5)
guardar(np.stack([t*165,t*138,t*104],-1),'tierra.jpg')
# ---------- hoyo de bala (decal con alfa en PNG)
S=128; yy,xx=np.mgrid[0:S,0:S]; r=np.hypot(xx-S/2,yy-S/2)
alfa=np.clip(1-(r-8)/40,0,1)**1.5*(0.4+0.6*rng.random((S,S))); centro=r<9
rgb=np.zeros((S,S,3)); rgb[...]=40; rgb[centro]=8
out=np.dstack([rgb,np.clip(alfa*255+centro*255,0,255)]).astype('uint8'); Image.fromarray(out,'RGBA').save('recursos/hoyo.png')
