import numpy as np
from PIL import Image, ImageFilter, ImageDraw
rng=np.random.default_rng(7)
def noise(n,scales=(4,8,16,32,64,128),seed=0):
    r=np.random.default_rng(seed); out=np.zeros((n,n))
    for i,s in enumerate(scales):
        a=np.tile(r.random((s,s)),(3,3)); im=Image.fromarray((a*255).astype('uint8')).resize((3*n,3*n),Image.BICUBIC).crop((n,n,2*n,2*n))
        out+=np.asarray(im)/255.0/(1.6**i) if False else np.asarray(im)/255.0*(0.5**(len(scales)-1-i) if False else 1/(i+1))
    out=(out-out.min())/(out.max()-out.min()); return out
def tile(a): return a
def _old(a):
    n=a.shape[0]; x=np.linspace(0,1,n); w=np.minimum(x,1-x)*2; W=np.outer(w,w) if a.ndim==2 else np.outer(w,w)[...,None]
    b=np.roll(np.roll(a,n//2,0),n//2,1); return a*W+b*(1-W)
def save(a,name,q=82):
    Image.fromarray(np.clip(a,0,255).astype('uint8')).save('build/'+name,quality=q)
N=512
# concrete
n=tile(noise(N,seed=1)); fine=tile(rng.random((N,N)))
c=0.55+0.25*(n-0.5)+0.08*(fine-0.5)
stain=tile(noise(N,(2,4,8),seed=3)); c-=0.18*np.clip(stain-0.6,0,1)*2
conc=np.stack([c*205,c*200,c*190],-1); save(conc,'concreto.jpg')
# asphalt
n=tile(noise(N,seed=5)); g=tile(rng.random((N,N)))
a=0.22+0.1*(n-0.5)+0.12*(g-0.5)
asf=np.stack([a*255,a*255,a*258],-1)
im=Image.fromarray(np.clip(asf,0,255).astype('uint8')); d=ImageDraw.Draw(im)
for k in range(5):  # cracks
    x,y=rng.integers(0,N,2); pts=[(x,y)]
    for j in range(12): x+=rng.integers(-25,26); y+=rng.integers(-25,26); pts.append((x,y))
    d.line(pts,fill=(28,28,30),width=2)
im.save('build/asfalto.jpg',quality=82)
# road with center dashed line (texture covers 10m wide road, 10m length)
r=Image.open('build/asfalto.jpg').copy(); d=ImageDraw.Draw(r)
d.rectangle([N//2-5,0,N//2+5,N//2-40],fill=(205,180,90)); 
for x0 in (18,N-26): d.rectangle([x0,0,x0+7,N],fill=(185,185,180))
r=r.filter(ImageFilter.GaussianBlur(0.6)); r.save('build/calle.jpg',quality=82)
# dirt
n=tile(noise(N,seed=9)); g=tile(rng.random((N,N)))
t=0.5+0.25*(n-0.5)+0.15*(g-0.5)
save(np.stack([t*170,t*140,t*105],-1),'tierra.jpg')
# facade with window: 1 tile = 4m x 3.5m -> 512x448 stretched to 512x512
def facade(base,name,dark=False):
    im=Image.fromarray(np.clip(base,0,255).astype('uint8')).copy(); d=ImageDraw.Draw(im)
    wx0,wx1,wy0,wy1=150,362,120,380
    d.rectangle([wx0-14,wy0-14,wx1+14,wy1+22],fill=tuple(int(v*0.78) for v in im.getpixel((20,20))))
    d.rectangle([wx0,wy0,wx1,wy1],fill=(14,13,12))
    a=np.asarray(im).astype(float)
    # soot above window
    yy,xx=np.mgrid[0:N,0:N]; soot=np.exp(-((xx-256)/120)**2)*np.clip((wy0-yy)/110,0,1)*(yy<wy0)
    a*= (1-0.45*soot)[...,None]
    # interior gradient
    a[wy0:wy1,wx0:wx1]=np.linspace(30,8,wy1-wy0)[:,None,None]*np.array([1,0.95,0.9])
    # floor slab line
    a[0:10]*=0.7; a[N-12:N]*=0.75
    save(a,name)
facade(conc*0.95,'fachada.jpg')
b=np.asarray(Image.open('tex/brick_diffuse.jpg').resize((N,N),Image.LANCZOS)).astype(float)*0.85
facade(b,'fachada_ladrillo.jpg')
Image.open('tex/brick_bump.jpg').resize((N,N)).convert('L').save('build/ladrillo_relieve.jpg',quality=80)
# roof
save(conc*0.7,'techo.jpg')
# grass/ dirt mix
Image.open('tex/terrain/grasslight-big.jpg' if False else 'tex/grasslight-big.jpg').resize((N,N),Image.LANCZOS).save('build/pasto.jpg',quality=80)
Image.open('tex/hardwood2_diffuse.jpg').resize((N,256),Image.LANCZOS).save('build/madera.jpg',quality=80)
# sandbag fabric
n=tile(noise(256,(8,16,32,64),seed=11)); g=tile(rng.random((256,256)))
s=0.6+0.2*(n-0.5)+0.12*(g-0.5); save(np.stack([s*190,s*170,s*120],-1),'saco.jpg')
# camo for rifle / metal
n=tile(noise(256,(4,8,16),seed=13)); save(np.stack([n*60+20]*3,-1),'metal.jpg')
