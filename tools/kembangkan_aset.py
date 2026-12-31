# Kembangkan aset AI: animasi, cermin, variasi warna. Jalankan sekali setelah pasang_aset_ai*.py
import json, math
import numpy as np
from PIL import Image, ImageDraw
ART='app/src/main/assets/art'; M=json.load(open(f'{ART}/manifest_ai.json'))
assert M['kincir']['frames']==1, 'sudah dikembangkan'
def rows(n):
    m=M[n]; W,H=m['frame']; s=Image.open(f'{ART}/ai_{n}.png').convert('RGBA')
    return [s.crop((0,i*H,W,(i+1)*H)) for i in range(m['dirs'])]
def simpan(n,grid,fps,anchor=None):
    W,H=grid[0][0].size; sh=Image.new('RGBA',(W*len(grid[0]),H*len(grid)))
    for r,row in enumerate(grid):
        for i,f in enumerate(row): sh.paste(f,(i*W,r*H))
    sh.save(f'{ART}/ai_{n}.png',optimize=True)
    M[n].update(frame=[W,H],frames=len(grid[0]),dirs=len(grid),fps=fps)
    if anchor: M[n]['anchor']=anchor
# kincir: menara bersih dari tampak belakang, satu bilah diputar jadi empat
v=rows('kincir'); W,H=v[0].size; P=16
def dekat(seg,r=10):
    yy,xx=np.mgrid[0:H,0:W]; (x1,y1),(x2,y2)=seg; dx,dy=x2-x1,y2-y1
    t=np.clip(((xx-x1)*dx+(yy-y1)*dy)/(dx*dx+dy*dy),0,1)
    return np.hypot(xx-x1-t*dx,yy-y1-t*dy)<=r
BILAH={2:[((47,3),(76,39)),((129,9),(100,40)),((103,68),(137,111))],3:[((51,14),(84,58)),((135,28),(103,58)),((102,85),(135,130))]}
def menara(i):
    a=np.array(v[i]); m=np.zeros((H,W),bool)
    for s in BILAH[i]: m|=dekat(s)
    a[m&(a[...,3]>60)]=0; return Image.fromarray(a)
a=np.array(v[2]); a[~dekat(BILAH[2][0])]=0; bilah=Image.fromarray(a); HUB=(89,54); A0=math.degrees(math.atan2(3-HUB[1],47-HUB[0]))
def rotor(hub,fase):
    c=Image.new('RGBA',(W+2*P,H+2*P))
    base=Image.new('RGBA',(400,400)); base.paste(bilah,(200-HUB[0],200-HUB[1]))
    for k in range(4):
        r=base.rotate(-(k*90+fase),resample=Image.NEAREST,center=(200,200))
        c.alpha_composite(r.crop((200-hub[0]-P,200-hub[1]-P,200-hub[0]-P+W+2*P,200-hub[1]-P+H+2*P)))
    return c
grid=[]
for tower,hub,depan in ((3,(56,72),True),(2,(84,70),True),(2,(89,54),False),(3,(92,69),False)):
    t=Image.new('RGBA',(W+2*P,H+2*P)); t.paste(menara(tower),(P,P)); out=[]
    for f in range(6):
        a_,b_=(t,rotor(hub,f*15)) if depan else (rotor(hub,f*15),t)
        c=a_.copy(); c.alpha_composite(b_); out.append(c)
    grid.append(out)
ax,ay=M['kincir']['anchor']; simpan('kincir',grid,8,[ax+P,ay+P])
# air berkilau, lampion berkedip, asap
AIR={'onsen','penggilingan','penginapan','kompleks_kuil','istana'}; ASAP={'toko_roti','onsen'}
def hidup(n,img,f):
    a=np.array(img).astype(int); r,g,b=a[...,0],a[...,1],a[...,2]; op=a[...,3]>200; out=a.copy()
    yy,xx=np.mgrid[0:a.shape[0],0:a.shape[1]]
    lampu=op&(r>232)&(g>160)&(g<236)&(b<165)
    out[lampu,:3]=np.clip(out[lampu,:3]*[1.0,0.88,1.07,0.95][f],0,255)
    if n in AIR:
        air=op&(b>r+30)&(g>r+25)&(g>105); kilau=air&((xx+2*yy+f*4)%16<3)
        out[kilau,:3]=np.clip(out[kilau,:3]+55,0,255)
    c=Image.fromarray(out.astype(np.uint8))
    if n in ASAP:
        pucat=op&(r>170)&(g>135)&(b>170)&(yy<a.shape[0]*.35)
        if pucat.sum()>3:
            x,y=int(xx[pucat].mean()),int(yy[pucat].min())+2; lap=Image.new('RGBA',c.size); d=ImageDraw.Draw(lap)
            for i in range(3):
                k=(f/4+i/3)%1; px,py,s=x+int(k*9),y-int(k*18),2+int(k*3)
                d.ellipse((px-s,py-s,px+s,py+s),fill=(240,236,240,int(200*(1-k))))
            c.alpha_composite(lap)
    return c,bool(lampu.sum()>8) or n in AIR|ASAP
BESAR=('pasar','penginapan','kompleks_kuil','istana')
for n in ['toko_roti','penggilingan','kandang_ayam','kandang_sapi','pabrik_susu','lumbung','torii','onsen','kios','kantor_pos','rumah','kuil','pagoda','aula','gudang_pelabuhan',*BESAR]:
    views=rows(n); anchor=None
    if n in BESAR:
        ax,ay=M[n]['anchor']; w,h=views[0].size; half=max(ax,w-ax)
        c=Image.new('RGBA',(half*2,h)); c.paste(views[0],(half-ax,0))
        views=[c,c.transpose(Image.FLIP_LEFT_RIGHT)]; anchor=[half,ay]
    if n=='rumah':
        dasar=list(views)
        for tint in ((.8,.95,1.3),(1.35,.9,.8)):
            for im in dasar:
                a=np.array(im).astype(float); mx,mn=a[...,:3].max(2),a[...,:3].min(2); yy=np.mgrid[0:a.shape[0],0:a.shape[1]][0]
                atap=(mx-mn<50)&(mx>45)&(mx<150)&(yy<a.shape[0]*.66)
                a[atap,:3]=np.clip(a[atap,:3]*tint,0,255); views.append(Image.fromarray(a.astype(np.uint8)))
    grid=[[hidup(n,im,f) for f in range(4)] for im in views]
    gerak=any(x[1] for row in grid for x in row)
    simpan(n,[[x[0] for x in row] if gerak else [row[0][0]] for row in grid],5 if gerak else 1,anchor)
# tomat dari terong, jagung dari padi
def tahap(n):
    W,H=M[f'tanam_{n}']['frame']; s=Image.open(f'{ART}/ai_tanam_{n}.png').convert('RGBA'); return [s.crop((i*W,0,(i+1)*W,H)) for i in range(4)]
tomat=[]
for im in tahap('terong'):
    a=np.array(im).astype(int); r,g,b=a[...,0],a[...,1],a[...,2]
    ungu=(a[...,3]>100)&(b>g+18)&(r>g); v_=a[...,:3].max(2)
    muda=ungu&(v_>170); buah=ungu&~muda
    a[buah,:3]=np.clip(np.stack([v_*1.9,v_*.45,v_*.3],2)[buah],0,255); a[muda,:3]=(247,210,70)
    tomat.append(Image.fromarray(a.astype(np.uint8)))
t,p=tahap('terong'),tahap('padi'); cobs=p[2].copy(); d=ImageDraw.Draw(cobs)
for x,y in ((28,56),(40,48),(52,58),(36,66),(48,68)):
    d.ellipse((x-3,y-6,x+3,y+6),fill=(244,196,60),outline=(96,60,30)); d.line((x,y-4,x,y+4),fill=(255,226,120))
for n,frames in (('tomat',tomat),('jagung',[t[0],t[1],p[2],cobs])): simpan(f'tanam_{n}',[frames],1)
json.dump(M,open(f'{ART}/manifest_ai.json','w'))
# pratinjau bergerak
contoh=[('kincir',0),('kincir',2),('toko_roti',0),('onsen',0),('rumah',0),('rumah',4),('rumah',8),('penginapan',1)]
gif=[]
for f in range(12):
    B=Image.new('RGB',(4*200,2*230),(120,179,80))
    for i,(n,row) in enumerate(contoh):
        m=M[n]; w,h=m['frame']; im=Image.open(f'{ART}/ai_{n}.png').crop(((f%m['frames'])*w,row*h,(f%m['frames']+1)*w,(row+1)*h))
        k=min(1,190/w,220/h); im=im.resize((int(w*k),int(h*k)),Image.NEAREST)
        B.paste(im,(i%4*200+(200-im.width)//2,i//4*230+(230-im.height)//2),im)
    gif.append(B)
gif[0].save('docs/preview_animasi.gif',save_all=True,append_images=gif[1:],duration=140,loop=0); print('ok')
