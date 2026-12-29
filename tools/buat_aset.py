import io, json, math, os, random, wave
import numpy as np, cairosvg
from PIL import Image, ImageDraw

ART='app/src/main/assets/art'; SFX='app/src/main/res/raw'
for d in (ART,SFX): os.makedirs(d,exist_ok=True)
INK='#3a2a40'; TAU=math.tau; manifest={}

def poly(p,f,w=3): return f'<polygon points="{" ".join(f"{x:.1f},{y:.1f}" for x,y in p)}" fill="{f}" stroke="{INK}" stroke-width="{w}" stroke-linejoin="round"/>'
def el(x,y,rx,ry,f,o=1,w=0,rot=0): return f'<ellipse cx="{x:.1f}" cy="{y:.1f}" rx="{rx:.1f}" ry="{ry:.1f}" fill="{f}" opacity="{o}" stroke="{INK}" stroke-width="{w}" transform="rotate({rot:.0f} {x:.1f} {y:.1f})"/>'
def ln(x1,y1,x2,y2,c,w): return f'<line x1="{x1:.1f}" y1="{y1:.1f}" x2="{x2:.1f}" y2="{y2:.1f}" stroke="{c}" stroke-width="{w}" stroke-linecap="round"/>'
ROT=0
def R(a,b):
    for _ in range(ROT): a,b=-b,a
    return a,b
def P(a,b,z=0):
    a,b=R(a,b); return (CX+(a-b)*64, CY+(a+b)*32-z)
def seen(a,b): return R(a,b) in ((1,0),(0,1))
def face(pts,f): return poly([P(*p) for p in pts],f)
def box(a0,b0,a1,b1,z0,z1,top,left,right):
    s=''
    for n,p,q in (((0,1),(a0,b1),(a1,b1)),((1,0),(a1,b1),(a1,b0)),((0,-1),(a1,b0),(a0,b0)),((-1,0),(a0,b0),(a0,b1))):
        if seen(*n):
            s+=face([(*p,z0),(*q,z0),(*q,z1),(*p,z1)],left if R(*n)==(0,1) else right)
            if z1-z0>40:
                for c in (p,q): s+=ln(*P(*c,z0),*P(*c,z1),'#8a5a44',8)
                for z in (z0+6,z1-10): s+=ln(*P(*p,z),*P(*q,z),'#8a5a44',6)
    return s+face([(a0,b0,z1),(a1,b0,z1),(a1,b1,z1),(a0,b1,z1)],top)
def roof(h,z,rise,l,r):
    c=[(-h,h),(h,h),(h,-h),(-h,-h)]
    fs=[((0,1),0,1),((1,0),1,2),((0,-1),2,3),((-1,0),3,0)]
    s=''
    for n,i,j in sorted(fs,key=lambda f:seen(*f[0])):
        s+=face([(*c[i],z),(*c[j],z),(0,0,z+rise)],l if R(*n)[0]==0 else r)
        if seen(*n):
            for q in range(1,6):
                a=c[i][0]+(c[j][0]-c[i][0])*q/6; b=c[i][1]+(c[j][1]-c[i][1])*q/6
                s+=ln(*P(a,b,z),*P(a*.12,b*.12,z+rise*.88),INK,4)
            s+=ln(*P(*c[i],z),*P(*c[j],z),'#e8dcc4',8)
    return s+el(*P(0,0,z+rise),9,7,'#f2c14e',1,4)
CX,CY=160,240
def shadow(rx,ry): return el(CX+12,CY+4,rx,ry,INK,.18)

def blob(x,y,r,f,rnd):
    p=[(x+math.cos(i/11*TAU)*r*rnd.uniform(.7,1.25), y+math.sin(i/11*TAU)*r*.72*rnd.uniform(.7,1.25)) for i in range(11)]
    mid=lambda a,b:((a[0]+b[0])/2,(a[1]+b[1])/2)
    d='M%.1f %.1f'%mid(p[-1],p[0])
    for i in range(11): d+=' Q%.1f %.1f %.1f %.1f'%(*p[i],*mid(p[i],p[(i+1)%11]))
    return f'<path d="{d}Z" fill="{f}"/>'
def sakura(t,C=('#c96b8c','#efa0b6','#fbd0da')):
    rnd=random.Random(3); br='#6e4a43'
    s=shadow(92,32)+f'<path d="M146 244 Q160 222 152 188 Q146 168 128 146 L140 140 Q154 158 162 170 Q164 140 156 108 L170 106 Q178 140 172 172 Q188 148 212 136 L218 148 Q188 166 176 196 Q170 222 184 244 Z" fill="{br}" stroke="{INK}" stroke-width="3"/>'
    for x1,y1,x2,y2 in ((134,146,98,128),(162,112,132,80),(166,110,194,74),(212,140,234,122),(150,160,112,162)): s+=ln(x1,y1,x2,y2,br,7)
    spots=[(92,128,27),(112,164,21),(126,106,30),(130,70,26),(162,54,27),(196,74,29),(174,112,25),(212,112,27),(236,132,22),(204,158,23),(100,100,18),(150,88,22),(148,142,16)]
    for n,(x,y,r) in enumerate(spots):
        x+=math.sin(TAU*t+n*.7)*(4 if y<120 else 2)
        s+=blob(x+3,y+7,r,C[0],rnd)+blob(x,y,r*.9,C[1],rnd)+blob(x-6,y-7,r*.48,C[2],rnd)
        for i in range(5): s+=el(x+rnd.uniform(-r,r)*1.15,y+rnd.uniform(-r,r)*.8,3.2,2.6,rnd.choice(C+('#fff4f6',)))
    for i in range(7):
        k=(t+i/7)%1
        s+=el(84+i*25+math.sin(TAU*k)*14,120+k*125,5,3,C[1],1-k*.6,0,k*360)
    return s
def pinus(t):
    s=shadow(64,24)+box(-.08,-.08,.08,.08,0,60,'#8a5a4a','#77493d','#5c3830')
    for i,(y,w) in enumerate([(206,66),(170,56),(134,44),(100,32)]):
        dx=math.sin(TAU*t+i*.8)*i*2
        s+=f'<path d="M{160+dx} {y-72} Q{160+w*.3} {y-30} {160+w} {y} Q160 {y+16} {160-w} {y} Q{160-w*.3} {y-30} {160+dx} {y-72}Z" fill="{["#2f6b57","#38785c","#438563","#54966b"][i]}" stroke="{INK}" stroke-width="3"/>'
    return s
def bambu(t):
    s=shadow(56,20)
    for i,(x,h) in enumerate([(122,150),(142,200),(162,172),(182,190),(200,136)]):
        top=x+math.sin(TAU*t+i)*9
        s+=ln(x,242,top,242-h,INK,13)+ln(x,242,top,242-h,'#7fb069',8)
        for k in (.3,.55,.8):
            s+=ln(x+(top-x)*k-6,242-h*k,x+(top-x)*k+6,242-h*k,'#4d7c45',3)
        for side in (-1,1):
            s+=el(top+side*15,242-h+8,19,5,'#8cc05f',1,2,side*28+math.sin(TAU*t+i)*8)
    return s
def maple(t): return sakura(t,('#d9642f','#ee8b3c','#f9bd5a'))
def bunga(t):
    s=shadow(48,17)
    for i in range(16):
        x=116+(i*37)%90; y=224+(i*13)%28; d=math.sin(TAU*t+i)*3
        s+=ln(x,y+10,x+d,y-6,'#4d7c45',4)+el(x+d,y-8,8,7,['#f6b4c0','#f2c14e','#fffaf0','#b9a0e0'][i%4],1,2)+el(x+d,y-8,2.5,2.5,'#e59a45')
    return s
def batu(t): return shadow(52,18)+poly([(112,240),(122,206),(156,192),(194,208),(206,238),(162,254)],'#8b97a8')+poly([(122,206),(156,192),(194,208),(160,220)],'#b9c3cc',2)
def batu_besar(t):
    return shadow(108,38)+poly([(68,238),(78,170),(132,128),(198,146),(220,232),(150,264)],'#7d8a9c',4)+poly([(78,170),(132,128),(198,146),(140,182)],'#aab6c2')+poly([(184,246),(198,208),(236,206),(256,240),(222,262)],'#8b97a8')+el(108,162,24,9,'#7fa66a',.9,0,-30)
def torii(t):
    s=shadow(70,20)
    for a in (-.4,.4): s+=ln(*P(a,0,0),*P(a,0,140),INK,18)+ln(*P(a,0,0),*P(a,0,140),'#c9433c',13)
    s+=ln(*P(-.5,0,112),*P(.5,0,112),'#e0574a',11)+ln(*P(-.62,0,148),*P(.62,0,148),'#3f3550',18)
    for i,a in enumerate((-.2,0,.2)):
        x,y=P(a,0,108); d=math.sin(TAU*t+i)*8
        s+=poly([(x-5,y),(x+5,y),(x+d+8,y+26),(x+d,y+46),(x+d-6,y+24)],'#fffaf0',2)
    return s
def kuil(t):
    s=shadow(128,48)+box(-.9,-.9,.9,.9,0,18,'#c3c9cf','#9aa3ad','#7d8794')+box(-.65,-.65,.65,.65,18,86,'#fff6dd','#efe4cc','#cfc0b4')
    if seen(0,1):
        s+=face([(-.2,.65,18),(.2,.65,18),(.2,.65,66),(-.2,.65,66)],'#6f4745')
        for a in (-.65,.65): s+=ln(*P(a,.65,18),*P(a,.65,86),'#c9433c',9)
    s+=roof(1.0,82,82,'#5d6f8c','#46557a')+el(160,72,9,9,'#f2c14e',1,3)
    if seen(0,1):
        d=math.sin(TAU*t)*9; x,y=P(0,.95,80)
        s+=ln(x,y,x+d,y+24,INK,2)+el(x+d,y+28,7,8,'#f2c14e',1,2)
    return s
def rumah(t):
    s=shadow(128,48)+box(-.8,-.7,.8,.7,0,74,'#fff6dd','#efe4cc','#cfc0b4')
    if seen(0,1): s+=face([(-.5,.7,0),(-.15,.7,0),(-.15,.7,52),(-.5,.7,52)],'#6f4745')+face([(.1,.7,28),(.55,.7,28),(.55,.7,56),(.1,.7,56)],'#ffd98a')
    for n,a in ((1,.8),(-1,-.8)):
        if seen(n,0): s+=face([(a,-.3,30),(a,.2,30),(a,.2,54),(a,-.3,54)],'#ffd98a')
    if seen(0,-1): s+=face([(-.3,-.7,30),(.3,-.7,30),(.3,-.7,54),(-.3,-.7,54)],'#ffd98a')
    s+=box(.25,-.45,.45,-.25,90,158,'#8b97a8','#80564a','#5c3d45')+roof(1.0,70,66,'#c9584c','#a33f42')
    for i in range(3):
        k=(t+i/3)%1; x,y=P(.35,-.35,160)
        s+=el(x+k*24,y-k*55,8+k*12,7+k*10,'#f4f1ee',.85*(1-k))
    return s
def bangku(t):
    s=shadow(46,15)
    for a in (-.3,.3): s+=ln(*P(a,0,0),*P(a,0,18),'#5c3830',9)
    return s+box(-.38,-.14,.38,.14,18,25,'#c98f62','#a06e4c','#7d5240')+box(-.38,-.14,.38,-.08,32,48,'#c98f62','#a06e4c','#7d5240')
def sumur(t):
    s=shadow(56,20)+box(-.3,-.3,.3,.3,0,36,'#24667f','#9aa3ad','#7d8794')
    for a in (-.28,.28): s+=ln(*P(a,0,36),*P(a,0,92),'#6f4745',8)
    d=math.sin(TAU*t)*5
    return s+ln(160,150,160+d,178,INK,2)+el(160+d,184,9,9,'#c98f62',1,3)+roof(.45,90,32,'#8b97a8','#6f7b8c')
def kios(t):
    s=shadow(110,40)+box(-.65,-.5,.65,.5,0,40,'#c98f62','#a06e4c','#7d5240')
    for i,a in enumerate((-.4,-.15,.1,.35)): x,y=P(a,.25,48); s+=el(x,y,11,10,['#e0574a','#f2c14e','#8cc05f','#e59a45'][i],1,3)
    for a,b in ((-.62,-.47),(.62,-.47),(-.62,.47),(.62,.47)): s+=ln(*P(a,b,40),*P(a,b,108),'#5c3830',7)
    return s+roof(.85,106+math.sin(TAU*t)*2,42,'#e0574a','#fff6dd')
def lentera(t):
    g=.28+.14*math.sin(TAU*t*2)+.05*math.sin(TAU*t*5)
    return (shadow(46,16)+el(160,166,54,48,'#ffd36a',g)+box(-.2,-.2,.2,.2,0,14,'#c3c9cf','#9aa3ad','#7d8794')+box(-.07,-.07,.07,.07,14,60,'#c3c9cf','#9aa3ad','#7d8794')
            +box(-.16,-.16,.16,.16,60,92,'#c3c9cf','#ffd36a','#f2a94e')+roof(.3,90,34,'#8b97a8','#6f7b8c'))
def jembatan(t):
    s=''
    for i in range(3):
        k=(t+i/3)%1
        s+=f'<ellipse cx="160" cy="244" rx="{30+k*70:.0f}" ry="{12+k*28:.0f}" fill="none" stroke="#bdeee0" stroke-width="3" opacity="{1-k:.2f}"/>'
    def rail(b):
        r=ln(*P(-1,b,30),*P(1,b,30),'#c9433c',8)
        for a in (-.95,0,.95): r+=ln(*P(a,b,4),*P(a,b,38),'#94293f',9)
        return r
    front,back=sorted((-.5,.5),key=lambda b:-P(0,b)[1])
    s+=rail(back)+box(-1,-.5,1,.5,0,10,'#b07c5a','#7d5240','#5c3830')
    for i in range(1,10): s+=ln(*P(-1+i*.2,-.5,10),*P(-1+i*.2,.5,10),'#7d5240',2)
    return s+rail(front)

def diamond(fill,detail):
    return poly([(64,1),(127,32),(64,63),(1,32)],fill,1)+detail
random.seed(7)
def dots(c,n,r): return ''.join(el(64+u*60-v*60,32+u*29+v*29-29,r,r*.6,c) for u,v in [(random.random(),random.random()) for _ in range(n)])
roads={'setapak':''.join(el(x,y,16,9,'#aab6c2',1,2) for x,y in [(40,26),(70,40),(92,24)]),
       'jalan_tanah':diamond('#d3a873',dots('#a9786a',22,3)),
       'jalan_aspal':diamond('#4a4f63',dots('#656b80',18,2)+ln(40,20,60,30,'#f2dda0',5)+ln(72,36,92,46,'#f2dda0',5))}

def npc(kind,aksi,t,v):
    side=(1,-1,-1,1,0,0,1,-1)[v]; back=v in (2,3,5); fwd=(1,1,-1,-1,1,-1,0,0)[v]
    robe,shade,hair={'gadis':('#e8859f','#c9607f','#3f2b3a'),'petani':('#6a9a7e','#4e7a63','#4d3040'),'anak':('#6a9fe0','#4d7fc0','#2f2038'),
        'biksu':('#eaa24e','#c98232','#d9a98a'),'miko':('#f6f1ea','#d9483f','#2f2038'),'nelayan':('#4d7f9f','#38637f','#4d3040')}[kind]
    walk=aksi=='jalan'; ph=math.sin(TAU*t) if walk else 0
    bob=-abs(ph)*3 if walk else math.sin(TAU*t)*1.2
    small=.82 if kind=='anak' else 1
    s=el(48,117,26,8,INK,.2)+f'<g transform="translate(48 116) scale({small}) translate(-48 -116)">'
    for hip,p in ((-6,ph),(6,-ph)):
        x=48+hip+side*p*9; y=111+fwd*p*4-max(0,p*fwd)*2
        s+=ln(48+hip,92,x,y,'#4a4058',9)+el(x+side*3,y+3,7.5,4.5,INK)
    s+=f'<g transform="translate(0 {bob:.1f})">'
    def arm(x,p):
        ex=x+side*p*10; ey=89+fwd*p*3
        return ln(x,68,ex,ey,INK,11)+ln(x,68,ex,ey,robe,7)+el(ex,ey+4,4,4,'#f7cfae',1,2)
    s+=arm(48-(side*13 if side else 16),ph)
    s+=poly([(37,61),(59,61),(66,99),(30,99)],robe)+poly([(48+side*3,63),(48-side*11,63),(48-side*17,97),(48-side*4,97)],shade,0)
    if kind=='miko': s+=poly([(33,80),(63,80),(66,99),(30,99)],'#d9483f')
    s+=ln(34,79,62,79,'#f2dda0',8)
    if back: s+=poly([(38,73),(48,79),(58,73),(56,87),(48,81),(40,87)],'#f2c14e',2)
    else: s+=ln(48+side*7-9,62,48+side*7,76,INK,2.5)+ln(48+side*7+9,62,48+side*7,76,INK,2.5)
    if kind in ('petani','nelayan','gadis'): s+=el(48+(14 if v in (1,2) else -14),88,8,9,'#a9754f',1,3)
    s+=arm(48+(side*12 if side else 16),-ph)
    hx=48+side*2
    s+=el(hx,41,21,21,'#f7cfae',1,3)
    if not back:
        if v==4 and kind!='biksu': s+=f'<path d="M{hx-22} 48 Q{hx-27} 15 {hx} 17 Q{hx+27} 15 {hx+22} 48 Q{hx+12} 29 {hx} 31 Q{hx-12} 29 {hx-22} 48 Z" fill="{hair}" stroke="{INK}" stroke-width="3"/>'
        elif kind!='biksu': s+=f'<path d="M{hx-side*22} 52 Q{hx-side*28} 14 {hx} 17 Q{hx+side*24} 16 {hx+side*21} 38 Q{hx+side*6} 28 {hx-side*4} 31 Q{hx-side*14} 34 {hx-side*13} 56 Z" fill="{hair}" stroke="{INK}" stroke-width="3"/>'
        if side: s+=el(hx-side*11,45,4,5,'#f7cfae',1,2)
        blink=not walk and .5<t<.62
        for x in ((hx-8,hx+8) if v==4 else (hx+side*11,) if v>5 else (hx+side*2,hx+side*13)): s+=el(x,43,2.6,.8 if blink else 3.8,INK)
        s+=el(hx+side*20,47,3,2.5,'#eebb98')+el(hx+side*2,50,4,2.5,'#ee8f9c',.6)+ln(hx+side*8,53,hx+side*13,52,INK,2)
    else:
        s+=el(hx+side*20,45,3,3,'#f7cfae',1,2)+el(hx-side*1,39,22,21,hair,1,3)
        if side: s+=el(hx+side*16,46,4,5,'#f7cfae',1,2)
        if kind in ('gadis','miko'): s+=el(hx-side*6,60,8,10,hair,1,3)
    if kind in ('petani','nelayan'): s+=poly([(hx-34,28),(hx+side*2,4),(hx+34,28),(hx,35)],'#e3c185' if kind=='petani' else '#9aa7b8')
    if kind in ('gadis','miko'): s+=el(hx-side*15,24,7,7,'#f6b4c0' if kind=='gadis' else '#d9483f',1,2)
    return s+'</g></g>'
def kucing(aksi,t,v):
    side=1 if v in (0,3) else -1; back=v>1; fwd=-1 if back else 1
    p=math.sin(TAU*t) if aksi=='jalan' else 0; w=math.sin(TAU*t)*10
    tail=f'<path d="M{48-side*22} 96 Q{48-side*46} 92 {48-side*34+w:.0f} 66" fill="none" stroke="#e59a45" stroke-width="8" stroke-linecap="round"/>'
    s=el(48,116,28,8,INK,.2)+('' if back else tail)
    for x,d in ((-16,1),(-5,-1),(7,1),(17,-1)): s+=ln(48+x,100,48+x+side*p*d*7,113+fwd*p*d*3,'#c9772f',7)
    s+=el(48,97,23,15,'#e59a45',1,3)
    hx=48+side*15; hy=72 if back else 80
    head=poly([(hx-17,hy-8),(hx-14,hy-30),(hx-2,hy-15)],'#e59a45')+poly([(hx+2,hy-15),(hx+14,hy-30),(hx+17,hy-8)],'#e59a45')+el(hx,hy,19,17,'#f2b266',1,3)
    if back: return s+head+ln(hx-6,hy-12,hx-3,hy-4,'#c9772f',3)+ln(hx+6,hy-12,hx+3,hy-4,'#c9772f',3)+tail
    return s+head+el(hx+side*2-6,hy-2,2.4,3.4,INK)+el(hx+side*2+7,hy-2,2.4,3.4,INK)+el(hx+side*5,hy+5,3,2,'#c9433c')
def fx_pasang(t):
    return ''.join(el(64+math.cos(i*TAU/10)*(14+t*46),80+math.sin(i*TAU/10)*(6+t*22)-t*12,13*(1-t)+3,10*(1-t)+2,'#f4ead8',1-t) for i in range(10))
def fx_hapus(t):
    return ''.join(el(64+math.cos(i*2.4)*t*55,64+math.sin(i*2.4)*t*40+t*t*30,9,5,['#8cc05f','#f6b4c0','#e3c185'][i%3],1-t,0,t*400+i*40) for i in range(14))
def fx_riak(t):
    return ''.join(f'<ellipse cx="64" cy="64" rx="{8+k*52:.0f}" ry="{4+k*26:.0f}" fill="none" stroke="#e8fff8" stroke-width="4" opacity="{1-k:.2f}"/>' for k in (t,(t+.5)%1))

K=.25
BOOST={'sakura':1.35,'maple':1.35,'pinus':1.35,'tanam_padi':1.25,'tanam_wortel':1.25,'tanam_stroberi':1.25,'tanam_tomat':1.25,'tanam_jagung':1.25,'tanam_kubis':1.25,'tanam_labu':1.25}
def pixel(im):
    a=np.array(im); al=a[...,3].copy()
    solid=al>=120; soft=(al>=24)&~solid
    a[...,:3]=np.clip(a[...,:3].astype(int)//20*20+10,0,255)
    a[...,3]=np.where(solid,255,np.where(soft,70,0))
    p=np.pad(solid,1)
    a[(p[:-2,1:-1]|p[2:,1:-1]|p[1:-1,:-2]|p[1:-1,2:])&~solid]=(58,42,64,255)
    return Image.fromarray(a)
def render(body,w,h,k=K):
    x=f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}">{body}</svg>'
    W,H=int(w*k),int(h*k)
    big=Image.open(io.BytesIO(cairosvg.svg2png(bytestring=x.encode(),output_width=W*4,output_height=H*4))).convert('RGBA')
    return pixel(big.resize((W,H),Image.BOX))
thumbs=[]
def sheet(name,fn,w,h,n,fps,anchor,dirs=1):
    global ROT
    k=K*BOOST.get(name,1); W,H=int(w*k),int(h*k); img=Image.new('RGBA',(W*n,H*dirs))
    for d in range(dirs):
        ROT=d
        for i in range(n): img.paste(render(fn(i/n),w,h,k),(i*W,d*H))
    ROT=0
    img.save(f'{ART}/{name}.png',optimize=True); thumbs.append((name,img.crop((0,0,W,H))))
    manifest[name]={'frame':[W,H],'frames':n,'dirs':dirs,'fps':fps,'anchor':[int(anchor[0]*k),int(anchor[1]*k)]}
for f in (sakura,maple,pinus,bambu,bunga,lentera,sumur): sheet(f.__name__,f,320,320,8,8,[160,240])
for f in (torii,kuil,rumah,jembatan,bangku,kios): sheet(f.__name__,f,320,320,6,6,[160,240],4)
for f in (batu,batu_besar): sheet(f.__name__,f,320,320,1,1,[160,240])
for name,body in roads.items():
    sheet(name,lambda t,b=body:f'<g transform="translate(128 0) scale(-1 1)">{b}</g>' if ROT%2 else b,128,64,1,1,[64,32],2)
for k in ('gadis','petani','anak','biksu','miko','nelayan','kucing'):
    for a,f in (('diam',6),('jalan',10)):
        fn=lambda t,k=k,a=a:(kucing(a,t,ROT%4) if k=='kucing' else npc(k,a,t,ROT))
        sheet(f'npc_{k}_{a}',fn,96,128,8,f,[48,116],8)
for f in (fx_pasang,fx_hapus,fx_riak): sheet(f.__name__,f,128,128,8,16,[64,80])
json.dump(manifest,open(f'{ART}/manifest.json','w'))

SR=44100; rng=np.random.default_rng(1)
def tm(d): return np.arange(int(SR*d))/SR
def tone(f,d,decay=8,h=.3): t=tm(d); return (np.sin(TAU*f*t)+h*np.sin(TAU*f*2.01*t))*np.exp(-decay*t)*np.minimum(1,t*300)
def sweep(a,b,d,decay=5): t=tm(d); return np.sin(TAU*(a*t+(b-a)*t*t/(2*d)))*np.exp(-decay*t)*np.minimum(1,t*200)
def noise(d,k=8,decay=10): t=tm(d); return np.convolve(rng.uniform(-1,1,len(t)),np.ones(k)/k,'same')*np.exp(-decay*t)
def mix(*parts):
    n=max(int(o*SR)+len(x) for o,x in parts); out=np.zeros(n)
    for o,x in parts: out[int(o*SR):int(o*SR)+len(x)]+=x
    return out
def save(name,x,peak=.7):
    x=x/np.abs(x).max()*peak
    with wave.open(f'{SFX}/{name}.wav','wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((x*32767).astype('<i2').tobytes())
def knock(f): return mix((0,tone(f,.12,35)),(0,.4*noise(.04,4,80)))
S={
 'pasang_pohon':mix((0,noise(.35,3,12)),(.12,tone(660,.3,10))),
 'pasang_bangunan':mix((0,knock(180)),(.14,knock(230)),(.3,tone(880,.6,6)),(.36,tone(1320,.5,7))),
 'pasang_batu':mix((0,sweep(130,50,.3,12)),(0,noise(.18,20,25))),
 'pasang_jalan':noise(.16,6,22),
 'pasang_jembatan':mix((0,knock(320)),(.09,knock(270)),(.18,knock(360))),
 'hapus':mix((0,sweep(700,120,.3,7)),(0,.5*noise(.3,10,9))),
 'undo':mix((0,sweep(300,520,.12,4)),(.1,sweep(420,760,.14,8))),
 'putar':mix(*[(i*.05,knock(700+i*120)) for i in range(4)]),
 'ui_tap':tone(1200,.06,60),
 'ui_kategori':mix((0,tone(740,.08,30)),(.05,tone(990,.1,28))),
 'ui_gagal':mix((0,tone(160,.14,10,.9)),(.14,tone(130,.2,9,.9))),
 'reset':mix(*[(i*.07,tone(f,.4,8)) for i,f in enumerate((1047,880,784,659,523))]),
 'mulai':mix(*[(i*.18,tone(f,.9,4,.6)) for i,f in enumerate((440,494,659,740,880))]),
 'npc_sapa':mix((0,sweep(420,560,.13,3)),(.15,sweep(540,460,.18,6))),
 'kucing':mix((0,sweep(620,940,.18,1.5)),(.17,sweep(940,480,.3,5))),
 'burung':mix(*[(o,sweep(2400,3600,.08,12)) for o in (0,.13,.42,.53,.64)]),
}
for n,x in S.items(): save(n,x)
t=tm(4); air=noise(4,40,0)*(1+.4*np.sin(TAU*.5*t)); f=SR//4
air[:f]=air[:f]*np.linspace(0,1,f)+air[-f:]*np.linspace(1,0,f); save('ambien_air',air[:-f],.25)

cols=6; rows=math.ceil(len(thumbs)/cols)
board=Image.new('RGB',(cols*240,rows*260),'#a9cf86'); dr=ImageDraw.Draw(board)
for i,(name,im) in enumerate(thumbs):
    im=im.copy(); im.thumbnail((230,220)); x=i%cols*240; y=i//cols*260
    board.paste(im,(x+(240-im.width)//2,y+10+(220-im.height)//2),im); dr.text((x+10,y+240),name,fill=INK)
board.save('docs/preview_aset.png')
print(len(manifest),'sheet',len(S)+1,'suara')

os.makedirs('store',exist_ok=True)
def scene(w,h,z,x,y):
    ROT_=0
    art=(f'<rect width="{w}" height="{h}" fill="#7fd0d8"/>'+el(w*x,h*y+40*z,150*z,56*z,'#f2dda0')+el(w*x,h*y+30*z,132*z,46*z,'#8cc05f')
         +f'<g transform="translate({w*x-215*z} {h*y-215*z}) scale({z*.95})">{sakura(.2)}</g>'+f'<g transform="translate({w*x-140*z} {h*y-205*z}) scale({z})">{torii(.1)}</g>')
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}">{art}</svg>'
cairosvg.svg2png(bytestring=scene(512,512,1.5,.52,.62).encode(),write_to='store/icon_512.png')
cairosvg.svg2png(bytestring=scene(1024,500,1.5,.7,.68).replace('</svg>',f'<text x="60" y="270" font-size="86" font-weight="bold" fill="{INK}">Shimaniwa</text></svg>').encode(),write_to='store/feature_1024x500.png')

def ladang(t):
    f=''.join(ln(1+63*k+4,32-31*k+2,64+63*k-4,63-31*k-2,'#7d5240',5) for k in (.2,.4,.6,.8))
    return diamond('#b98259',f)
def tanaman(n,st):
    s=''
    for i,(x,y) in enumerate([(64,50),(40,63),(64,64),(88,63),(64,78)]):
        h=(8,17,24)[st]
        if n=='padi':
            c=('#8cc05f','#6fae4a','#d9a93a')[st]
            for d in (-7,0,7):
                s+=ln(x,y,x+d,y-h,c,3.5)
                if st==2: s+=el(x+d,y-h,3.5,6,'#f2c14e',1,1,d*3)
        elif n=='wortel':
            for d in (-8,0,8): s+=ln(x,y,x+d,y-h,'#4f9a4a',4)+el(x+d,y-h,4,5,'#6fbf5f')
            if st==2: s+=el(x,y,6,5,'#ee8b3c',1,2)
        else:
            s+=el(x-6,y-h*.4,5+st*2,4+st,'#4f9a4a',1,1.5)+el(x+6,y-h*.4,5+st*2,4+st,'#5fae55',1,1.5)
            if st==1: s+=el(x,y-h*.6,3,3,'#fffaf0',1,1)
            if st==2: s+=el(x-3,y-4,4.5,5.5,'#e0433c',1,1.5)+el(x+7,y-9,4,5,'#e0433c',1,1.5)
    return s
sheet('ladang',ladang,128,64,1,0,[64,32])
for n in ('padi','wortel','stroberi'): sheet(f'tanam_{n}',lambda t,n=n:tanaman(n,round(t*3)),128,96,3,1,[64,64])
json.dump(manifest,open(f'{ART}/manifest.json','w'))
for n,x in {'tanam':mix((0,noise(.12,12,30)),(.05,sweep(300,520,.1,14))),
        'panen':mix((0,noise(.1,3,30)),(.04,tone(988,.18,18)),(.11,tone(1318,.22,16))),
        'koin':mix((0,tone(1568,.12,20)),(.08,tone(2093,.35,10))),
        'naik_level':mix(*[(i*.1,tone(f,.5,6,.5)) for i,f in enumerate((523,659,784,1047,1319))])}.items(): save(n,x)

def pagoda(t):
    s=shadow(170,66)+box(-1.3,-1.3,1.3,1.3,0,20,'#c3c9cf','#9aa3ad','#7d8794')
    for i in range(5):
        w=1.05-i*.14; z=20+i*52
        s+=box(-w*.55,-w*.55,w*.55,w*.55,z,z+34,'#fff6dd','#efe4cc','#cfc0b4')
        for a in (-w*.55,0,w*.55): s+=ln(*P(a,w*.55,z),*P(a,w*.55,z+34),'#c9433c',7)
        s+=roof(w,z+30,34,'#5d6f8c','#46557a')
    x,y=P(0,0,300)
    s+=ln(x,y+12,x,y-42,'#c9902f',6)
    for i in range(3): s+=el(x,y-8-i*12,11-i*2,5,'#f2c14e',1,2)
    return s+el(x,y-44,5+math.sin(TAU*t),5+math.sin(TAU*t),'#ffe28a',1,2)
def aula(t):
    s=shadow(200,74)+box(-1.4,-1.3,1.4,1.3,0,26,'#c3c9cf','#9aa3ad','#7d8794')+box(-1.15,-.95,1.15,.95,26,118,'#fff6dd','#efe4cc','#cfc0b4')
    if seen(0,1):
        s+=face([(-.3,.95,26),(.3,.95,26),(.3,.95,96),(-.3,.95,96)],'#6f4745')
        for a in (-1.15,-.6,.6,1.15): s+=ln(*P(a,.95,26),*P(a,.95,118),'#c9433c',11)
        for i in range(3): s+=box(-.45,1.3+i*.1,.45,1.4+i*.1,0,22-i*8,'#d6dbe0','#aab2bb','#8b95a0')
    s+=roof(1.6,108,120,'#4f8a78','#3d6f60')
    x,y=P(0,0,228)
    s+=el(x,y,12,12,'#f2c14e',1,3)
    if seen(0,1):
        for a in (-.85,.85):
            x,y=P(a,1.2,104); d=math.sin(TAU*t+a)*5
            s+=ln(x,y,x+d,y+14,INK,2)+el(x+d,y+28,11,15,'#e0574a',1,3)+el(x+d,y+28,5,9,'#ffd98a',.8)
    return s
def lumbung(t):
    s=shadow(130,50)+box(-.85,-.7,.85,.7,0,92,'#d9a46c','#b5764c','#94593a')
    if seen(0,1):
        s+=face([(-.35,.7,0),(.35,.7,0),(.35,.7,70),(-.35,.7,70)],'#6f4745')+ln(*P(-.35,.7,0),*P(.35,.7,70),'#efe4cc',5)+ln(*P(.35,.7,0),*P(-.35,.7,70),'#efe4cc',5)
    s+=roof(1.05,86,76,'#8a5a4a','#6f4340')
    x,y=P(.6,1.0,0)
    return s+el(x,y-10,20,15,'#f2c14e',1,3)+el(x+22,y-20,16,12,'#e3a93a',1,3)
def kincir(t):
    s=shadow(110,42)+box(-.5,-.5,.5,.5,0,150,'#fff6dd','#efe4cc','#cfc0b4')+face([(-.15,.5,0),(.15,.5,0),(.15,.5,44),(-.15,.5,44)],'#6f4745')+roof(.66,146,62,'#c9584c','#a33f42')
    x,y=P(0,.62,132)
    for i in range(4):
        g=t*TAU/4+i*TAU/4; c,n=math.cos(g),math.sin(g)
        s+=ln(x,y,x+c*96,y+n*96,'#6f4745',6)+poly([(x+c*30,y+n*30),(x+c*96,y+n*96),(x+c*90-n*26,y+n*90+c*26),(x+c*30-n*22,y+n*30+c*22)],'#f4ead8',2)
    return s+el(x,y,9,9,'#c9902f',1,3)
def orangan(t):
    d=math.sin(TAU*t)*5
    return (shadow(34,12)+ln(160,242,160,176,'#8a5a4a',8)+ln(128+d,186,192+d,186,'#8a5a4a',7)+poly([(138+d,180),(182+d,180),(172,222),(148,222)],'#5d8fd6')
            +el(160+d,162,19,18,'#f2dda0',1,3)+poly([(128+d,154),(160+d,128),(192+d,154)],'#c98f42')+el(153+d,162,2.5,3,INK)+el(167+d,162,2.5,3,INK))
def dermaga(t):
    s=''
    for x,y in ((20,50),(64,72),(108,50)): s+=ln(x,y,x,y+20,'#5c3830',8)
    s+=poly([(1,40),(64,71),(127,40),(127,48),(64,79),(1,48)],'#7d5240',2)+poly([(64,9),(127,40),(64,71),(1,40)],'#c08a62',2)
    for k in (.2,.4,.6,.8): s+=ln(64-63*k,9+31*k,127-63*k,40+31*k,'#8a5a44',2.5)
    return s
def perahu(t):
    d=math.sin(TAU*t)*3
    return (el(80,92,66,18,'#2f7f95',.45)+f'<g transform="translate(0 {d:.1f})">'+poly([(14,58),(60,88),(140,66),(146,52),(96,40),(30,44)],'#a0603f')
            +poly([(30,50),(94,46),(130,55),(62,76)],'#d9a46c',2)+ln(62,58,96,70,'#7d5240',5)+ln(84,54,84,14,'#6f4745',4)+poly([(86,16),(122,44),(86,46)],'#fff6dd',2)+'</g>')
def bebek(t):
    d=math.sin(TAU*t)*1.5
    return (f'<ellipse cx="32" cy="36" rx="{20+d*2:.0f}" ry="7" fill="none" stroke="#c8f4ea" stroke-width="2"/>'+el(30,29+d,15,9,'#fffaf0',1,2)+el(42,19+d,8,8,'#fffaf0',1,2)
            +poly([(48,19+d),(57,22+d),(48,24+d)],'#f2a33e',1.5)+el(44,17+d,1.5,2,INK))
def kupu(t):
    w=9 if t<.5 else 4
    return el(16-w*.7,14,w,7,'#f2c14e',1,1.5)+el(16+w*.7,14,w,7,'#f6b4c0',1,1.5)+ln(16,9,16,22,INK,2.5)
def burung(t):
    w=math.sin(TAU*t)*13
    return f'<path d="M6 {24-w:.0f} Q20 14 32 26 Q44 14 58 {24-w:.0f}" fill="none" stroke="#4a4058" stroke-width="5" stroke-linecap="round"/>'+el(32,27,7,5,'#4a4058')

CX,CY=240,360
sheet('pagoda',pagoda,480,480,4,6,[240,360])
sheet('aula',aula,480,480,4,6,[240,360],4)
CX,CY=160,240
sheet('lumbung',lumbung,320,320,1,1,[160,240],4)
sheet('kincir',kincir,320,320,8,8,[160,240])
sheet('orangan',orangan,320,320,6,6,[160,240])
sheet('dermaga',dermaga,128,96,1,1,[64,40])
sheet('perahu',perahu,160,120,6,5,[80,72])
sheet('bebek',bebek,64,48,4,5,[32,32])
sheet('kupu',kupu,32,32,2,8,[16,16])
sheet('burung',burung,64,48,6,9,[32,24])
def tani2(n,st):
    s=''
    for x,y in [(64,50),(40,63),(64,64),(88,63),(64,78)]:
        h=(9,20,28)[st]
        if n=='jagung':
            s+=ln(x,y,x,y-h-6,'#4f9a4a',4)+el(x-6,y-h*.5,8,3,'#6fbf5f',1,1,-30)+el(x+6,y-h*.7,8,3,'#6fbf5f',1,1,30)
            if st==2: s+=el(x+3,y-h*.55,4,8,'#f2c14e',1,1.5,15)
        elif n=='tomat':
            s+=ln(x,y,x,y-h,'#4d7c45',3)+el(x,y-h*.6,5+st*2,5+st*2,'#5fae55',1,1.5)
            if st==2: s+=el(x-5,y-h*.4,4,4,'#e0433c',1,1.2)+el(x+5,y-h*.75,4,4,'#e0433c',1,1.2)
        elif n=='kubis':
            r=4+st*3.5
            s+=el(x,y-r*.6,r*1.2,r,'#6fae6a',1,1.5)+el(x,y-r*.8,r*.7,r*.7,'#b7e09a',1,1.2)
        else:
            s+=el(x-7,y-4,6+st*2,3+st,'#4f9a4a',1,1.2)
            if st==1: s+=el(x+3,y-5,4,4,'#c9d96a',1,1.2)
            if st==2: s+=el(x+2,y-8,10,8,'#ee8b3c',1,1.5)+ln(x+2,y-16,x+4,y-20,'#4d7c45',3)
    return s
for n in ('tomat','jagung','kubis','labu'): sheet(f'tanam_{n}',lambda t,n=n:tani2(n,round(t*3)),128,96,3,1,[64,64])
json.dump(manifest,open(f'{ART}/manifest.json','w'))

def pagar(h):
    s=''
    for p,q in (((-.95,.95),(.95,.95)),((.95,.95),(.95,-.95))):
        s+=ln(*P(*p,h),*P(*q,h),'#8a5a44',6)
        for i in range(5):
            a=p[0]+(q[0]-p[0])*i/4; b=p[1]+(q[1]-p[1])*i/4; s+=ln(*P(a,b,0),*P(a,b,h+8),'#6f4745',7)
    return s
def tanah(c): return face([(-1,-1,0),(1,-1,0),(1,1,0),(-1,1,0)],c)
def kandang_ayam(t):
    s=tanah('#d9b383')+box(-.85,-.85,.05,-.05,0,52,'#d9a46c','#b5764c','#94593a')+roof_at(-.4,-.45,.6,52,36,'#c9584c','#a33f42')
    for i,(a,b) in enumerate(((.4,.3),(-.3,.5),(.55,-.35))):
        x,y=P(a,b,10); d=max(0,math.sin(TAU*t+i*2))*6
        s+=el(x,y,13,10,'#fffaf0',1,2)+el(x+11,y-9+d,7,7,'#fffaf0',1,2)+poly([(x+17,y-10+d),(x+24,y-7+d),(x+17,y-5+d)],'#f2a33e',1)+el(x+10,y-16+d,4,3,'#e0433c')
    return s+pagar(22)
def roof_at(ca,cb,h,z,rise,l,r):
    top=(ca,cb,z+rise)
    return face([(ca-h,cb+h,z),(ca+h,cb+h,z),top],l)+face([(ca+h,cb+h,z),(ca+h,cb-h,z),top],r)
def sapi(a,b,t,i):
    x,y=P(a,b,28); d=max(0,math.sin(TAU*t+i*3))*8
    s=''.join(ln(x+k,y+8,x+k,y+28,'#4a4058',8) for k in (-20,-6,8,20))
    s+=el(x,y,34,21,'#fffaf0',1,3)+el(x-8,y-5,12,9,'#4a4058')+el(x+14,y+6,8,6,'#4a4058')
    return s+el(x+34,y-10+d,15,13,'#fffaf0',1,3)+el(x+40,y-4+d,9,7,'#f2b8a8',1,2)+el(x+31,y-14+d,2,3,INK)+ln(x+26,y-22+d,x+20,y-30+d,'#c9b08a',4)
def kandang_sapi(t):
    return tanah('#c9a06a')+box(-.9,-.9,.9,-.55,0,44,'#d9a46c','#b5764c','#94593a')+sapi(-.3,0,t,0)+sapi(.35,.4,t,1)+pagar(30)
def penggilingan(t):
    s=shadow(120,46)+box(-.75,-.7,.75,.7,0,90,'#fff6dd','#efe4cc','#cfc0b4')+roof(.95,86,66,'#c98f42','#a8742f')
    x,y=P(0,.75,48)
    for i in range(6):
        g=t*TAU/6+i*TAU/6; s+=ln(x,y,x+math.cos(g)*48,y+math.sin(g)*48,'#6f4745',8)
    return s+el(x,y,10,10,'#c3c9cf',1,3)+el(*P(.85,.5,12),18,16,'#f4ead8',1,3)
def toko_roti(t):
    s=shadow(120,46)+box(-.8,-.7,.8,.7,0,82,'#fbe3c0','#f6d4a6','#d9b080')+face([(-.6,.7,12),(.2,.7,12),(.2,.7,56),(-.6,.7,56)],'#ffd98a')+face([(.35,.7,0),(.65,.7,0),(.65,.7,54),(.35,.7,54)],'#6f4745')
    s+=box(.2,-.45,.45,-.2,96,150,'#8b97a8','#a9634c','#854a3a')+roof(1.0,78,60,'#b5613f','#94482f')
    x,y=P(-.2,.78,68); s+=el(x,y,26,13,'#f2b266',1,3)
    for i in range(3):
        k=(t+i/3)%1; x,y=P(.32,-.32,152); s+=el(x+k*20,y-k*48,8+k*10,7+k*8,'#f4f1ee',.85*(1-k))
    return s
def pabrik_susu(t):
    s=shadow(130,48)+box(-.9,-.6,.35,.6,0,86,'#dbe7ee','#c3d5e0','#9fb6c6')+roof_at(-.27,0,.68,86,46,'#4d7f9f','#38637f')
    x,y=P(.65,.1,0)
    s+=f'<path d="M{x-30} {y-10}V{y-110}Q{x} {y-134} {x+30} {y-110}V{y-10}Q{x} {y+8} {x-30} {y-10}Z" fill="#f4f7f8" stroke="{INK}" stroke-width="3"/>'
    return s+el(x,y-70,18,14,'#6fc0d8',1,3)+el(x,y-70,6+math.sin(TAU*t)*2,6,'#fffaf0')
def dermaga(t):
    s=poly([(1,40),(64,71),(127,40),(127,58),(64,89),(1,58)],'#7d8794',2)+poly([(64,9),(127,40),(64,71),(1,40)],'#c3c9cf',1.5)
    return s+ln(32,25,95,56,'#9aa3ad',2)+ln(95,25,32,56,'#9aa3ad',2)
def gudang_pelabuhan(t):
    s=shadow(130,48)+box(-.95,-.75,.95,.75,0,92,'#c9584c','#b84a42','#94383a')+face([(-.4,.75,0),(.4,.75,0),(.4,.75,66),(-.4,.75,66)],'#6d8fa8')+roof(1.15,88,62,'#5d6f8c','#46557a')
    for a,b,z in ((1.2,.5,0),(1.2,.9,0),(1.2,.7,26)): s+=box(a-.18,b-.18,a+.18,b+.18,z,z+26,'#e3b070','#c98f52','#a06e3c')
    return s
def derek(t):
    d=math.sin(TAU*t)*7
    s=shadow(46,18)+box(-.3,-.3,.3,.3,0,24,'#c3c9cf','#9aa3ad','#7d8794')+ln(160,220,160,70,'#e59a45',16)+ln(160,76,262,100,'#e59a45',12)+ln(160,76,116,96,'#e59a45',12)
    return s+ln(252,100,252+d,156,INK,3)+poly([(236+d,156),(268+d,156),(268+d,184),(236+d,184)],'#c98f52')+el(110,100,14,14,'#4a4058',1,3)
def kapal(t):
    d=math.sin(TAU*t)*4
    s=el(160,268,140,34,'#2f7f95',.4)+f'<g transform="translate(0 {d:.1f})">'
    s+=poly([(22,176),(212,280),(300,232),(300,206),(212,252),(22,150)],'#94383a')+poly([(22,150),(212,252),(300,206),(108,104)],'#e8dcc4')
    for i,c in enumerate(('#e0574a','#f2c14e','#5d8fd6','#8cc05f')):
        x=92+i*38; y=128+i*20
        s+=poly([(x,y),(x+30,y+16),(x+30,y-14),(x,y-30)],c)+poly([(x+30,y+16),(x+52,y+4),(x+52,y-26),(x+30,y-14)],c)+poly([(x,y-30),(x+30,y-14),(x+52,y-26),(x+22,y-42)],'#fffaf0',2)
    s+=poly([(236,222),(284,196),(284,140),(236,166)],'#fffaf0')+poly([(246,180),(274,165),(274,152),(246,167)],'#6fc0d8',2)+ln(264,148,264,108,'#4a4058',10)
    return s+'</g>'
CX,CY=160,240
for f in (kandang_ayam,kandang_sapi,penggilingan,toko_roti,pabrik_susu,derek,kapal): sheet(f.__name__,f,320,320,6,6,[160,240])
sheet('gudang_pelabuhan',gudang_pelabuhan,320,320,1,1,[160,240])
sheet('dermaga',dermaga,128,96,1,1,[64,40])
json.dump(manifest,open(f'{ART}/manifest.json','w'))

def kapal(t):
    d=math.sin(TAU*t)*5; w=math.sin(TAU*t+1)*8
    s=el(168,262,140,30,'#2f7f95',.4)
    for i in range(3): s+=el(46-i*12+w,254+i*7,26-i*5,4,'#c8f4ea',.9)
    s+=f'<g transform="translate(0 {d:.1f})">'
    s+=f'<path d="M22 204 Q52 214 92 202 L250 130 Q282 112 304 92 Q308 150 270 186 Q190 254 108 266 Q48 266 22 204 Z" fill="#8a4f36" stroke="{INK}" stroke-width="6"/>'
    s+=f'<path d="M22 204 Q60 190 92 180 L246 110 Q280 96 304 92 Q282 114 250 130 L92 202 Q52 216 22 204 Z" fill="#d9a46c" stroke="{INK}" stroke-width="5"/>'
    for k in (20,40): s+=f'<path d="M34 {214+k*.7:.0f} Q130 {250+k*.4:.0f} 288 {128+k}" fill="none" stroke="#5c3326" stroke-width="5"/>'
    for x,y in ((70,192),(104,178),(214,128),(246,112)): s+=ln(x,y,x,y-18,'#6f4745',7)
    s+=ln(70,176,104,162,'#6f4745',6)+ln(214,112,246,96,'#6f4745',6)
    s+=poly([(216,142),(260,122),(260,86),(216,106)],'#efe4cc')+poly([(206,108),(240,72),(272,82),(264,90)],'#c9584c')+poly([(232,120),(246,114),(246,134),(232,140)],'#6f4745')
    for x,y in ((64,200),(92,194)): s+=poly([(x,y),(x+24,y-10),(x+24,y-32),(x,y-22)],'#c98f52')
    s+=ln(160,176,160,14,INK,16)+ln(160,176,160,14,'#6f4745',10)
    s+=f'<path d="M96 46 L226 30 Q{254+w:.0f} 92 226 134 L96 156 Q{124+w:.0f} 104 96 46 Z" fill="#fff6dd" stroke="{INK}" stroke-width="6"/>'
    for x in (128,162,196): s+=f'<path d="M{x} {42-(x-128)*.12:.0f} Q{x+26+w:.0f} 96 {x} {150-(x-128)*.17:.0f}" fill="none" stroke="#d9483f" stroke-width="11"/>'
    s+=ln(90,44,232,27,'#6f4745',9)+ln(90,158,232,136,'#6f4745',9)+poly([(160,14),(206,8+w*.6),(160,32)],'#d9483f')
    return s+'</g>'
sheet('kapal',kapal,320,320,6,6,[160,240])
json.dump(manifest,open(f'{ART}/manifest.json','w'))
cols=8; board=Image.new('RGB',(cols*200,math.ceil(len(thumbs)/cols)*200),'#93c562')
for i,(name,im) in enumerate(thumbs):
    f=min(3,190//max(im.size)) or 1; im=im.resize((im.width*f,im.height*f),Image.NEAREST); im.thumbnail((190,190),Image.NEAREST)
    board.paste(im,(i%cols*200+(200-im.width)//2,i//cols*200+(200-im.height)//2),im)
board.save('docs/preview_aset.png')
