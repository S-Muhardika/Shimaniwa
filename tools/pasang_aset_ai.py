# Potong lembar aset AI (4 sudut) jadi sprite sheet game. Pakai: python3 tools/pasang_aset_ai.py <folder_jpg> <folder_pack>
import sys, glob, json
import numpy as np
from PIL import Image, ImageFilter, ImageDraw
UP,PACK=sys.argv[1],sys.argv[2]; ART='app/src/main/assets/art'
STD=('tl','tr','bl','br')
def jpg(n): return lambda v: Image.open(f'{UP}/1000620{n}.jpg').crop({'tl':(0,0,1024,1024),'tr':(1024,0,2048,1024),'bl':(0,1024,1024,2048),'br':(1024,1024,2048,2048)}[v])
def pack(d): return lambda v: Image.open(sorted(glob.glob(f'{PACK}/{d}/transparent_aligned_cell/*.png'))[['tl','tr','bl','br'].index(v)])
# nama: (sumber, urutan arah 0-3, lebar dalam satuan dunia, petak, tinggi alas)
JOBS={'toko_roti':(jpg(641),STD,78,2,.21),'penggilingan':(jpg(642),STD,78,2,.21),'kandang_ayam':(jpg(643),STD,76,2,.22),
 'kandang_sapi':(jpg(644),STD,80,2,.22),'pabrik_susu':(jpg(645),STD,80,2,.21),'lumbung':(jpg(646),STD,74,2,.21),
 'torii':(jpg(647),('tr','br','bl','tl'),44,1,.2),'onsen':(jpg(648),STD,80,2,.21),'kios':(jpg(649),STD,74,2,.21),'kantor_pos':(jpg(650),STD,76,2,.21),
 'rumah':(pack('01_minka_house'),STD,74,2,.21),'kuil':(pack('02_shinto_shrine'),('tl','br','bl','tr'),76,2,.21),
 'pagoda':(pack('03_five_tier_pagoda'),('tl','tr','bl','br'),84,3,.2),'aula':(pack('04_large_temple_hall'),STD,110,3,.22),
 'kincir':(pack('05_windmill'),STD,68,2,.18),'gudang_pelabuhan':(pack('06_harbor_warehouse'),('tl',),96,2,.22)}
def bersih(im):
    a=np.array(im.convert('RGBA')).astype(int); r,g,b=a[...,0],a[...,1],a[...,2]
    a[(r>165)&(b>165)&(g<125)&(abs(r-b)<90),3]=0
    out=Image.fromarray(a.astype(np.uint8))
    out.putalpha(out.getchannel('A').point(lambda v:255 if v>127 else 0).filter(ImageFilter.MinFilter(3)))
    return out.crop(out.getbbox())
def kecil(im,w):
    h=round(im.height*w/im.width); a=np.array(im).astype(float)
    a[...,:3]*=a[...,3:]/255
    s=np.array(Image.fromarray(a.astype(np.uint8),'RGBA').resize((w,h),Image.BOX)).astype(float)
    al=s[...,3:]; rgb=np.clip(s[...,:3]*255/np.maximum(al,1),0,255).astype(np.uint8)
    q=np.array(Image.fromarray(rgb).quantize(64,dither=Image.Dither.NONE).convert('RGB'))
    return Image.fromarray(np.dstack([q,np.where(al[...,0]>127,255,0).astype(np.uint8)]),'RGBA')
manifest={}; board=[]
for name,(src,order,wd,tiles,base) in JOBS.items():
    views=[bersih(src(v)) for v in order]
    med=float(np.median([v.width for v in views])); px=int(min(med,wd*2)); k=wd/px; f=px/med
    cells=[]
    for v in views:
        s=kecil(v,max(1,round(v.width*f)))
        al=np.array(s)[...,3]; top=al[:max(1,int(s.height*.4))]
        cols=np.where(top.any(0))[0] if name not in ('torii','kincir') else np.where(al.any(0))[0]
        cells.append((s,int((cols[0]+cols[-1])/2),int(s.height-base*px)))
    L=max(x for s,x,y in cells); R=max(s.width-x for s,x,y in cells); U=max(y for s,x,y in cells); D=max(s.height-y for s,x,y in cells)
    hw,hh=tiles*16/k,tiles*8/k
    L,R,D=max(L,int(hw)+6),max(R,int(hw)+6),max(D,int(hh)+4)
    W,H=L+R,U+D; sheet=Image.new('RGBA',(W,H*len(cells)))
    for i,(s,x,y) in enumerate(cells):
        c=Image.new('RGBA',(W,H))
        ImageDraw.Draw(c).polygon([(L+4,U-hh+3),(L+hw+4,U+3),(L+4,U+hh+3),(L-hw+4,U+3)],fill=(40,30,60,55))
        c.alpha_composite(s,(L-x,U-y)); sheet.paste(c,(0,i*H))
    sheet.save(f'{ART}/ai_{name}.png',optimize=True)
    manifest[name]={'frame':[W,H],'frames':1,'dirs':len(cells),'fps':1,'anchor':[L,U],'k':round(k,4)}
    board.append(sheet.crop((0,0,W,H)))
json.dump(manifest,open(f'{ART}/manifest_ai.json','w'))
B=Image.new('RGB',(4*240,4*240),(120,179,80))
for i,im in enumerate(board):
    im=im.copy(); im.thumbnail((232,232),Image.NEAREST); B.paste(im,(i%4*240+(240-im.width)//2,i//4*240+(240-im.height)//2),im)
B.save('docs/preview_bangunan.png'); print(len(manifest))
