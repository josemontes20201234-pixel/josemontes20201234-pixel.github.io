# Texturas para desierto, selva y base militar
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
rng=np.random.default_rng(31); N=1024
def ruido(n,esc,seed):
    r=np.random.default_rng(seed); out=np.zeros((n,n)); tot=0
    for i,s in enumerate(esc):
        a=np.tile(r.random((s,s)),(3,3)); im=Image.fromarray((a*255).astype('uint8')).resize((3*n,3*n),Image.BICUBIC).crop((n,n,2*n,2*n))
        w=0.55**(len(esc)-1-i); out+=np.asarray(im)/255*w; tot+=w
    out/=tot; return (out-out.min())/(out.max()-out.min()+1e-9)
def normal(h,f=4.0):
    dx=np.roll(h,-1,1)-np.roll(h,1,1); dy=np.roll(h,-1,0)-np.roll(h,1,0)
    nx=-dx*f; ny=dy*f; nz=np.ones_like(h); L=np.sqrt(nx*nx+ny*ny+nz*nz)
    return np.stack([(nx/L+1)*127.5,(ny/L+1)*127.5,(nz/L+1)*127.5],-1)
def blur(a,r): return np.asarray(Image.fromarray(np.clip(a*255,0,255).astype('uint8')).filter(ImageFilter.GaussianBlur(r)))/255.0
def guardar(a,n,q=84,size=None):
    im=Image.fromarray(np.clip(a,0,255).astype('uint8'))
    if size: im=im.resize((size,size),Image.LANCZOS)
    im.save('recursos/'+n,quality=q)
g=rng.random((N,N))
# arena con ondas
n=ruido(N,(4,8,16,32,64),1); yy,xx=np.mgrid[0:N,0:N]
ondas=0.5+0.5*np.sin((xx*0.9+yy*0.35)/N*2*np.pi*18+n*6)
h=0.5*n+0.3*ondas+0.2*g*0.5
t=0.72+0.12*(n-0.5)+0.05*(ondas-0.5)+0.06*(g-0.5)
guardar(np.stack([t*232,t*198,t*150],-1),'arena.jpg'); guardar(normal(blur(h,1.5),3),'arena_n.jpg',size=512)
# adobe/repello con ventana pequeña y puerta (baldosa 4 m x 3.5 m)
n2=ruido(N,(4,8,16,32,64,128),2); s2=ruido(N,(2,4,8),3)
c=0.7+0.14*(n2-0.5)+0.05*(g-0.5)-0.12*np.clip(s2-0.6,0,1)*2
col=np.stack([c*222,c*188,c*146],-1); H=0.6+0.3*n2
# grietas
im=Image.fromarray(np.clip(col,0,255).astype('uint8')); d=ImageDraw.Draw(im); hi=Image.fromarray((H*255).astype('uint8')); dh=ImageDraw.Draw(hi)
for k in range(6):
    x,y=rng.integers(0,N,2); pts=[(int(x),int(y))]
    for j in range(8): x+=rng.integers(-30,31); y+=rng.integers(5,40); pts.append((int(x),int(y)))
    d.line(pts,fill=(120,98,72),width=2); dh.line(pts,fill=60,width=3)
col=np.asarray(im).astype(float); H=np.asarray(hi)/255.0
x0,x1,y0,y1=380,644,300,560
H[y0:y1,x0:x1]=0.05; col[y0:y1,x0:x1]=np.array([28,22,18])*(0.8+0.4*g[y0:y1,x0:x1,None])
# marco de madera
col[y0-18:y0,x0-20:x1+20]=np.array([92,66,42]); H[y0-18:y0,x0-20:x1+20]=0.95
col[y1:y1+16,x0-20:x1+20]=np.array([92,66,42]); H[y1:y1+16,x0-20:x1+20]=0.95
col[N-30:]*=0.8
guardar(col,'adobe.jpg'); guardar(normal(blur(H,1.5),7),'adobe_n.jpg',size=512)
# pasto/tierra de selva
n3=ruido(N,(8,16,32,64,128,256),5); m=ruido(N,(4,8,16),6)
verde=np.stack([70+40*n3,92+45*n3,40+25*n3],-1); tierra=np.stack([90+40*n3,72+30*n3,50+20*n3],-1)
mix=np.clip((m-0.45)*4,0,1)[...,None]; col=verde*(1-mix)+tierra*mix; col*= (0.85+0.3*g[...,None]*0.5)
guardar(col,'pasto.jpg'); guardar(normal(blur(0.6*n3+0.4*g,1),4),'pasto_n.jpg',size=512)
# lámina corrugada (para hangares y contenedores) - en gris para teñir
S=512; yy,xx=np.mgrid[0:S,0:S]; onda=0.5+0.5*np.sin(xx/S*2*np.pi*16)
n4=ruido(S,(4,8,16,32),7); oxi=np.clip(ruido(S,(4,8,16),8)-0.62,0,1)*2.5
v=0.62+0.18*(onda-0.5)+0.1*(n4-0.5)
col=np.stack([v*215,v*215,v*212],-1); col=col*(1-oxi[...,None])+np.stack([150*np.ones_like(v),90*np.ones_like(v),55*np.ones_like(v)],-1)*oxi[...,None]
Image.fromarray(np.clip(col,0,255).astype('uint8')).save('recursos/lamina.jpg',quality=84)
Image.fromarray(np.clip(normal(onda*0.8+0.2*n4,6),0,255).astype('uint8')).save('recursos/lamina_n.jpg',quality=84)
# malla ciclón (PNG con alfa)
S=256; im=Image.new('RGBA',(S,S),(0,0,0,0)); d=ImageDraw.Draw(im)
for k in range(-S,S*2,32): d.line([(k,0),(k+S,S)],fill=(150,150,150,255),width=3); d.line([(k,S),(k+S,0)],fill=(150,150,150,255),width=3)
im.save('recursos/malla.png')
# agua
n5=ruido(512,(8,16,32,64),9); Image.fromarray(np.clip(normal(n5,5),0,255).astype('uint8')).save('recursos/agua_n.jpg',quality=84)
