# Pohon, tanaman, bangunan besar, NPC. Pakai: python3 tools/pasang_aset_ai2.py <folder_png> <folder_npc>
import sys, glob, json, math
import numpy as np
from PIL import Image, ImageDraw
UP,NPC=sys.argv[1],sys.argv[2]; ART='app/src/main/assets/art'
M=json.load(open(f'{ART}/manifest_ai.json')); board=[]
def buka(n): return Image.open(glob.glob(f'{UP}/1000620{n}.*')[0]).convert('RGBA')
def potong(im): return im.crop(im.getchannel('A').point(lambda v:255 if v>127 else 0).getbbox())
def kecil(im,f):
    w,h=max(1,round(im.width*f)),max(1,round(im.height*f))
    a=np.array(im).astype(float); a[...,:3]*=a[...,3:]/255
    s=np.array(Image.fromarray(a.astype(np.uint8),'RGBA').resize((w,h),Image.BOX)).astype(float)
    al=s[...,3:]; rgb=np.clip(s[...,:3]*255/np.maximum(al,1),0,255).astype(np.uint8)
    q=np.array(Image.fromarray(rgb).quantize(96,dither=Image.Dither.NONE).convert('RGB'))
    return Image.fromarray(np.dstack([q,np.where(al[...,0]>110,255,0).astype(np.uint8)]),'RGBA')
def tengah_bawah(s,bagian=.08):
    a=np.array(s)[...,3]; cols=np.where(a[int(s.height*(1-bagian)):].any(0))[0]; return int((cols[0]+cols[-1])/2)
def simpan(name,frames,anchor,fps,dirs=1):
    W,H=frames[0][0].size; sheet=Image.new('RGBA',(W*len(frames[0]),H*len(frames)))
    for r,row in enumerate(frames):
        for i,f in enumerate(row): sheet.paste(f,(i*W,r*H))
    sheet.save(f'{ART}/ai_{name}.png',optimize=True)
    M[name]={'frame':[W,H],'frames':len(frames[0]),'dirs':dirs if len(frames)>1 else 1,'fps':fps,'anchor':anchor,'k':0.5}
# pohon: 4 frame tiupan angin
for n,names,widths in ((785,('sakura','maple','pinus','bambu'),(70,68,56,44)),(786,('jeruk','kesemek','dedalu','cemara'),(66,68,68,48))):
    im=buka(n); half=im.width//2
    for i,(name,wd) in enumerate(zip(names,widths)):
        v=potong(im.crop((i%2*half,i//2*half,i%2*half+half,i//2*half+half))); s=kecil(v,wd*2/v.width)
        ax=tengah_bawah(s); W,H=2*max(ax,s.width-ax)+8,s.height+14; ay=s.height-int(wd*.2)+4; frames=[]
        for ph in range(4):
            a=np.array(s); out=np.zeros_like(a)
            for y in range(s.height):
                d=round(math.sin(ph*math.pi/2)*2*((s.height-y)/s.height)**1.5); out[y]=np.roll(a[y],d,0)
            c=Image.new('RGBA',(W,H))
            ImageDraw.Draw(c).ellipse((W//2-wd*.6,4+ay-wd*.2,W//2+wd*.6+8,4+ay+wd*.2),fill=(40,30,60,50))
            c.alpha_composite(Image.fromarray(out),(W//2-ax,4)); frames.append(c)
        simpan(name,[frames],[W//2,ay+4],4); board.append(frames[0])
# tanaman: 4 tahap di atas petak tanah
CW,CH,CX,CY=80,96,40,76
def petak(name_list,n):
    im=buka(n); c=im.width//4; cells=[[potong(im.crop((x*c,y*c,(x+1)*c,(y+1)*c))) for x in range(4)] for y in range(4)]
    f=64/np.median([r[0].width for r in cells])
    for name,row in zip(name_list,cells):
        out=[]
        for v in row:
            s=kecil(v,f); fr=Image.new('RGBA',(CW,CH)); fr.alpha_composite(s,(CX-tengah_bawah(s,.12),CY+17-s.height)); out.append(fr)
        simpan(f'tanam_{name}',[out],[CX,CY],1); board.append(out[3])
petak(('padi','lobak','stroberi','terong'),783); petak(('teh','labu','wortel','kubis'),784)
# petak kosong: tahap awal wortel tanpa tunas
a=np.array(Image.open(f'{ART}/ai_tanam_wortel.png').crop((0,0,CW,CH))).copy(); src=a.copy()
yy,xx=np.mgrid[0:CH,0:CW]; dia=(abs(xx-CX)/32+abs(yy-CY)/16)<=1.05
a[(~dia)&(yy<CY)]=0
soil=np.median(src[dia&(src[...,0]>src[...,1])&(src[...,3]>0)],axis=0).astype(np.uint8)
for y,x in zip(*np.where(dia&(src[...,1]>=src[...,0]))):
    m=src[y,min(CW-1,max(0,2*CX-x))]; a[y,x]=m if m[0]>m[1] and m[3]>0 else soil
bare=Image.fromarray(a); simpan('ladang',[[bare]],[CX,CY],0)
M['ladang']['fps']=1
# tomat dan jagung: tanaman bawaan di atas petak baru
old=json.load(open(f'{ART}/manifest.json'))
for name in ('tomat','jagung'):
    o=old[f'tanam_{name}']; w,h=o['frame']; ox,oy=o['anchor']; sh=Image.open(f'{ART}/tanam_{name}.png').convert('RGBA'); out=[]
    for i in (0,1,1,2):
        fr=bare.copy(); p=sh.crop((i*w,0,(i+1)*w,h)).resize((w*2,h*2),Image.NEAREST)
        layer=Image.new('RGBA',(CW,CH)); layer.paste(p,(CX-2*ox,CY-2*oy)); fr.alpha_composite(layer); out.append(fr)
    simpan(f'tanam_{name}',[out],[CX,CY],1)
# bangunan besar: lebar alas = petak x 32 satuan dunia
for name,n,tiles in (('pasar',787,7),('istana',788,8),('penginapan',789,6),('kompleks_kuil',790,9)):
    v=potong(buka(n)); ax=tengah_bawah(v,.008); s=kecil(v,tiles*64/(2*ax)); ax=tengah_bawah(s,.008)
    simpan(name,[[s]],[ax,s.height-tiles*16],1); board.append(s)
# NPC: pose depan, gerak naik-turun; kanan memakai cermin
KINDS=['petani','gadis','miko','pedagang','nelayan','kakek','tukang','pembuat_roti','tukang_pos','ahli_teh','pemilik_penginapan','biksu','penjaga','pelukis','pemerah','anak']
files=sorted(glob.glob(f'{NPC}/*/cropped_tight_transparent/*original.png'))
assert len(files)==16
for name,f in zip(KINDS,files):
    v=potong(Image.open(f).convert('RGBA')); s=kecil(v,(46 if name=='anak' else 56)/v.height)
    W,H=s.width+10,s.height+8
    def frame(img,dy,lean):
        c=Image.new('RGBA',(W,H)); ImageDraw.Draw(c).ellipse((W//2-14,H-8,W//2+14,H-1),fill=(40,30,60,60))
        top=img.crop((0,0,img.width,img.height//2)); low=img.crop((0,img.height//2,img.width,img.height))
        c.alpha_composite(top,(5+lean,4+dy)); c.alpha_composite(low,(5,4+dy+img.height//2)); return c
    m=s.transpose(Image.FLIP_LEFT_RIGHT)
    for aksi,seq,fps in (('jalan',((0,1),(-3,0),(0,-1),(-3,0)),8),('diam',((0,0),(0,0),(-1,0),(-1,0)),3)):
        rows=[[frame(m if d in (0,3,6) else s,dy,lean) for dy,lean in seq] for d in range(8)]
        simpan(f'npc_{name}_{aksi}',rows,[W//2,H-4],fps,8)
    board.append(frame(s,0,0))
json.dump(M,open(f'{ART}/manifest_ai.json','w'))
B=Image.new('RGB',(8*200,math.ceil(len(board)/8)*200),(120,179,80))
for i,im in enumerate(board):
    im=im.copy(); im.thumbnail((192,192),Image.NEAREST); B.paste(im,(i%8*200+(200-im.width)//2,i//8*200+(200-im.height)//2),im)
B.save('docs/preview_aset_baru.png'); print(len(M))
