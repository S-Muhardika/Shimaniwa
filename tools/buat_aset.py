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
    a,b=R(a,b); return (160+(a-b)*64, 240+(a+b)*32-z)
def seen(a,b): return R(a,b) in ((1,0),(0,1))
def face(pts,f): return poly([P(*p) for p in pts],f)
def box(a0,b0,a1,b1,z0,z1,top,left,right):
    s=''
    for n,p,q in (((0,1),(a0,b1),(a1,b1)),((1,0),(a1,b1),(a1,b0)),((0,-1),(a1,b0),(a0,b0)),((-1,0),(a0,b0),(a0,b1))):
        if seen(*n): s+=face([(*p,z0),(*q,z0),(*q,z1),(*p,z1)],left if R(*n)==(0,1) else right)
    return s+face([(a0,b0,z1),(a1,b0,z1),(a1,b1,z1),(a0,b1,z1)],top)
def roof(h,z,rise,l,r):
    c=[(-h,h),(h,h),(h,-h),(-h,-h)]
    fs=[((0,1),0,1),((1,0),1,2),((0,-1),2,3),((-1,0),3,0)]
    return ''.join(face([(*c[i],z),(*c[j],z),(0,0,z+rise)],l if R(*n)[0]==0 else r) for n,i,j in sorted(fs,key=lambda f:seen(*f[0])))
def shadow(rx,ry): return el(172,244,rx,ry,INK,.18)

def sakura(t,C=('#e487a3','#f6b4c0','#ffe0dc')):
    s=shadow(92,34)+f'<path d="M148 244 Q158 200 146 160 L170 158 Q166 200 178 244 Z" fill="#8a5a4a" stroke="{INK}" stroke-width="3"/>'
    for i,(x,y,r) in enumerate([(108,150,46),(214,148,46),(160,160,42),(128,104,52),(196,100,48),(162,66,46)]):
        dx=math.sin(TAU*t+i)*(5 if y<120 else 2)
        s+=el(x+dx,y,r,r*.85,C[0],1,3)+el(x+dx-7,y-9,r*.68,r*.55,C[1])+el(x+dx-14,y-17,r*.3,r*.22,C[2])
    for i in range(7):
        k=(t+i/7)%1
        s+=el(80+i*27+math.sin(TAU*k)*14,110+k*135,6,3.5,C[1],1-k*.6,0,k*360)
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

def npc(kind,aksi,t,back):
    robe,hair={'gadis':('#e487a3','#3f2b3a'),'petani':('#5b8a72','#4d3040'),'anak':('#5d8fd6','#2f2038'),'biksu':('#e59a45',None),'miko':('#d9483f','#2f2038'),'nelayan':('#3f6f8f','#4d3040')}[kind]
    walk=aksi=='jalan'; step=math.sin(TAU*t) if walk else 0
    bob=-abs(step)*4 if walk else math.sin(TAU*t)*1.5
    small=.82 if kind=='anak' else 1
    s=el(48,116,28,8,INK,.2)+f'<g transform="translate(48 116) scale({small}) translate(-48 -116)">'
    s+=ln(40,96,40+step*11,113,'#3f3550',9)+ln(56,96,56+(-step)*11,113,'#3f3550',9)+f'<g transform="translate(0 {bob:.1f})">'
    s+=ln(34,70,24-step*9,90,INK,11)+ln(34,70,24-step*9,90,robe,7)+poly([(34,62),(62,62),(70,100),(26,100)],robe)+ln(31,83,65,83,'#f2dda0',7)
    s+=ln(62,70,72+step*9,90,INK,11)+ln(62,70,72+step*9,90,robe,7)+el(48,42,25,24,'#f7cfae',1,3)
    if back:
        if hair: s+=el(48,40,26,25,hair,1,3)
        s+=poly([(40,78),(58,78),(54,92),(44,92)],'#f2dda0',2)
    elif hair: s+=f'<path d="M22 44 Q20 12 48 14 Q78 12 74 46 Q66 26 48 28 Q34 30 22 44Z" fill="{hair}" stroke="{INK}" stroke-width="3"/>'
    if kind in ('petani','nelayan'): s+=poly([(12,30),(48,4),(84,30)],'#e3c185' if kind=='petani' else '#8b97a8')
    if kind in ('gadis','miko'): s+=el(68,22,8,8,'#f6b4c0' if kind=='gadis' else '#fffaf0',1,2)
    if not back:
        for x in (44,62): s+=el(x,46,3,.8 if (not walk and .5<t<.62) else 4,INK)
        s+=el(38,53,4,2.5,'#e487a3',.6)+el(68,53,4,2.5,'#e487a3',.6)
    return s+'</g></g>'
def kucing(aksi,t,back):
    step=math.sin(TAU*t) if aksi=='jalan' else 0; w=math.sin(TAU*t)*14
    tail=f'<path d="M{26 if back else 70} 100 Q{0 if back else 96} 96 {(12 if back else 84)+w:.0f} 68" fill="none" stroke="#e59a45" stroke-width="8" stroke-linecap="round"/>'
    s=el(48,116,28,8,INK,.2)+('' if back else tail)
    for x,d in ((34,1),(46,-1),(58,1),(68,-1)): s+=ln(x,100,x+step*d*8,114,'#c9772f',7)
    hx=62 if back else 36
    s+=el(48,98,24,15,'#e59a45',1,3)+poly([(hx-18,70),(hx-16,48),(hx-2,64)],'#e59a45')+poly([(hx+4,64),(hx+18,48),(hx+18,72)],'#e59a45')+el(hx,78,21,18,'#f2b266',1,3)
    if back: return s+tail
    return s+el(29,76,2.5,3.5,INK)+el(44,76,2.5,3.5,INK)+el(36,84,3,2,'#c9433c')
def fx_pasang(t):
    return ''.join(el(64+math.cos(i*TAU/10)*(14+t*46),80+math.sin(i*TAU/10)*(6+t*22)-t*12,13*(1-t)+3,10*(1-t)+2,'#f4ead8',1-t) for i in range(10))
def fx_hapus(t):
    return ''.join(el(64+math.cos(i*2.4)*t*55,64+math.sin(i*2.4)*t*40+t*t*30,9,5,['#8cc05f','#f6b4c0','#e3c185'][i%3],1-t,0,t*400+i*40) for i in range(14))
def fx_riak(t):
    return ''.join(f'<ellipse cx="64" cy="64" rx="{8+k*52:.0f}" ry="{4+k*26:.0f}" fill="none" stroke="#e8fff8" stroke-width="4" opacity="{1-k:.2f}"/>' for k in (t,(t+.5)%1))

K=.75
def render(body,w,h):
    x=f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}">{body}</svg>'
    return Image.open(io.BytesIO(cairosvg.svg2png(bytestring=x.encode(),output_width=int(w*K),output_height=int(h*K)))).convert('RGBA')
thumbs=[]
def sheet(name,fn,w,h,n,fps,anchor,dirs=1):
    global ROT
    W,H=int(w*K),int(h*K); img=Image.new('RGBA',(W*n,H*dirs))
    for d in range(dirs):
        ROT=d
        for i in range(n): img.paste(render(fn(i/n),w,h),(i*W,d*H))
    ROT=0
    img.save(f'{ART}/{name}.png',optimize=True); thumbs.append((name,img.crop((0,0,W,H))))
    manifest[name]={'frame':[W,H],'frames':n,'dirs':dirs,'fps':fps,'anchor':[int(anchor[0]*K),int(anchor[1]*K)]}
for f in (sakura,maple,pinus,bambu,bunga,lentera,sumur): sheet(f.__name__,f,320,320,8,8,[160,240])
for f in (torii,kuil,rumah,jembatan,bangku,kios): sheet(f.__name__,f,320,320,6,6,[160,240],4)
for f in (batu,batu_besar): sheet(f.__name__,f,320,320,1,1,[160,240])
for name,body in roads.items():
    sheet(name,lambda t,b=body:f'<g transform="translate(128 0) scale(-1 1)">{b}</g>' if ROT%2 else b,128,64,1,1,[64,32],2)
for k in ('gadis','petani','anak','biksu','miko','nelayan','kucing'):
    for a,f in (('diam',6),('jalan',10)):
        fn=lambda t,k=k,a=a:(kucing(a,t,ROT==1) if k=='kucing' else npc(k,a,t,ROT==1))
        sheet(f'npc_{k}_{a}',fn,96,128,8,f,[48,116],2)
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
