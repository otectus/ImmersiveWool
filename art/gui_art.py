"""Authored GUI pixel art: timber joinery, woven linen and working textile tools.

All coordinates are integer pixels. These are editable source drawings, not screenshots or borrowed assets.
Sprites are rendered at native GUI density; reusable frames use a 4-pixel nine-slice border.
"""
import math
from PIL import Image, ImageDraw

INK = '#2d241d'
WOOD = ['#33261d', '#513925', '#735034', '#956b43', '#b88d59', '#dac18b']


def canvas(w, h):
    return Image.new('RGBA', (w, h))


def timber(d, box, dark=False):
    x, y, xx, yy = box
    d.rectangle(box, fill=WOOD[0])
    d.rectangle((x+1,y+1,xx-1,yy-1), fill=WOOD[2 if dark else 3])
    d.line((x+1,y+1,xx-1,y+1), fill=WOOD[4])
    d.line((x+1,y+2,x+1,yy-1), fill=WOOD[3 if dark else 4])
    d.line((x+2,yy-1,xx-1,yy-1), fill=WOOD[1])
    for k in range(y+4, yy-1, 4):
        start = x+3+(k%3)
        if xx-start > 4: d.line((start,k,min(xx-3,start+max(3,(xx-x)//2)),k), fill=WOOD[2 if not dark else 1])


def peg(d,x,y):
    d.rectangle((x,y,x+2,y+2), fill=WOOD[1])
    d.point((x,y),fill=WOOD[5]); d.point((x+1,y+1),fill=WOOD[4])


def frame(kind, hc=False):
    im=canvas(24,24); d=ImageDraw.Draw(im)
    palettes = {
        'panel': ('#443428','#a68c65','#f0e3c7','#d9cbb0','#b7a68a'),
        'paper': ('#b5a389','#f5ead2','#eee3cc','#e9ddc3','#d2c3a6'),
        'inset': ('#281f1a','#6e553a','#3b3026','#342b23','#29231d'),
        'header': ('#35281e','#b28a54','#80603d','#725335','#503a29'),
        'button': ('#33291f','#d3b57b','#a5804d','#957143','#634c31'),
        'button_hover': ('#463620','#fff0bd','#c6a66a','#ae8b53','#80623c'),
        'button_down': ('#33291f','#60492e','#7c6542','#8e754f','#b8a477'),
        'button_disabled': ('#514b41','#a59a83','#9a907c','#928975','#746c5e'),
        'track': ('#30261e','#957952','#332c23','#483b2b','#c4ab7b'),
    }
    edge,light,top,base,shadow=palettes[kind]
    if hc:
        edge,light,top,base,shadow=('#eeeecc','#ffffff','#1b1b1b','#101010','#bfbfa6')
        if 'hover' in kind: top,base='#4c4930','#3a3829'
        if 'disabled' in kind: edge,light,base='#777777','#777777','#303030'
    d.rectangle((0,0,23,23),fill=edge)
    d.rectangle((1,1,22,22),fill=light)
    d.rectangle((2,2,21,21),fill=shadow)
    d.rectangle((2,2,20,20),fill=base)
    d.line((2,2,20,2),fill=top)
    d.line((2,3,2,20),fill=top)
    if not hc:
        # Quiet woven body. Alternating threads are close in value, never fighting labels.
        if kind in ('panel','paper'):
            for yy in range(5,20,4):
                for xx in range(5,20,4): d.point((xx,yy),fill=top)
            if kind=='panel':
                for xx,yy in ((1,1),(20,1),(1,20),(20,20)): peg(d,xx,yy)
        elif kind not in ('track','button_disabled'):
            for yy in (7,15): d.line((5,yy,17,yy),fill=top)
    # Cut outside corners retain the familiar pixel silhouette.
    for p in ((0,0),(23,0),(0,23),(23,23)): d.point(p,fill=(0,0,0,0))
    return im


def slot(output=False,hc=False):
    n=24 if output else 18
    im=canvas(n,n);d=ImageDraw.Draw(im)
    if output:
        timber(d,(0,0,n-1,n-1))
        for x,y in ((1,1),(20,1),(1,20),(20,20)): peg(d,x,y)
    o=3 if output else 0
    d.rectangle((o,o,n-o-1,n-o-1),fill='#eeeedd' if hc else '#6d583e')
    d.rectangle((o+1,o+1,n-o-2,n-o-2),fill='#141414' if hc else '#8b806c')
    d.line((o+1,n-o-1,n-o-1,n-o-1),fill='#ffffff' if hc else '#f0e3c7')
    d.line((n-o-1,o+1,n-o-1,n-o-1),fill='#ffffff' if hc else '#f0e3c7')
    if not hc:
        d.line((o+1,o+1,n-o-2,o+1),fill='#5e503e')
        d.line((o+1,o+2,o+1,n-o-2),fill='#71634f')
        d.point((n-o-3,n-o-3),fill='#9e927c')
    return im


def wheel():
    im=canvas(64,64);d=ImageDraw.Draw(im)
    # Entire rim, spokes, joinery and hub form ONE rotating sprite.
    d.ellipse((2,2,61,61),fill=WOOD[0]); d.ellipse((3,3,60,60),fill=WOOD[4])
    d.ellipse((5,5,58,58),fill=WOOD[3]); d.ellipse((7,7,56,56),fill=WOOD[1])
    d.ellipse((9,9,54,54),fill=(0,0,0,0))
    for i in range(8):
        a=i*math.pi/4
        ex,ey=31.5+25*math.cos(a),31.5+25*math.sin(a)
        d.line((32,32,round(ex),round(ey)),fill=WOOD[0],width=4)
        d.line((31,31,round(ex),round(ey)),fill=WOOD[3],width=2)
        d.point((round(ex),round(ey)),fill=WOOD[5])
    # Segment joints and an offset twine repair make rotation unambiguous.
    for i in range(8):
        a=(i+.5)*math.pi/4
        d.line((round(31.5+25*math.cos(a)),round(31.5+25*math.sin(a)),round(31.5+29*math.cos(a)),round(31.5+29*math.sin(a))),fill=WOOD[1])
    for yy in (12,15,18): d.line((8,yy,13,yy-2),fill=WOOD[5],width=1)
    d.rectangle((27,27,36,36),fill=WOOD[0]);d.rectangle((28,28,35,35),fill=WOOD[4])
    d.rectangle((30,30,33,33),fill=WOOD[1]);d.point((30,30),fill=WOOD[5])
    return im


def stand():
    im=canvas(80,90);d=ImageDraw.Draw(im)
    timber(d,(8,78,65,85));timber(d,(29,42,35,80));timber(d,(58,15,63,79))
    timber(d,(9,73,70,78));timber(d,(13,84,20,88));timber(d,(59,84,66,88))
    timber(d,(53,27,71,33));timber(d,(59,4,63,30));peg(d,24,72);peg(d,60,73)
    return im


def fleece(aligned=False):
    im=canvas(48,24);d=ImageDraw.Draw(im)
    lobes=((8,9,7),(18,8,8),(29,10,9),(39,11,7),(13,15,7),(26,16,7),(36,16,6))
    for cx,cy,r in lobes:
        d.ellipse((cx-r,cy-r,cx+r,cy+r),fill='#8f8c82')
        d.ellipse((cx-r+1,cy-r+1,cx+r-1,cy+r-2),fill='#e7e5dc')
        d.arc((cx-r+2,cy-r+2,cx+r-2,cy+r-3),195,290,fill='#fffef5')
    if aligned:
        for yy in range(5,21,3):
            d.line((4+(yy%3),yy,42-(yy%4),yy),fill='#b3b4ad')
            d.line((9,yy-1,36,yy-1),fill='#f9f9ee')
    else:
        for x,y in ((9,9),(20,7),(30,12),(17,15),(37,10),(27,18)):
            d.arc((x-3,y-2,x+3,y+3),5,290,fill='#b8b7ae')
            d.point((x-2,y-1),fill='#fffef3')
    return im


def carder():
    im=canvas(64,18);d=ImageDraw.Draw(im)
    timber(d,(2,1,46,11));timber(d,(44,4,62,9))
    d.rectangle((5,4,43,10),fill='#5b574b'); d.line((5,4,43,4),fill='#d1c6a8')
    for xx in range(7,44,4):
        d.line((xx,7,xx+1,15),fill='#b7b5a0');d.point((xx,7),fill='#efead1')
    peg(d,3,2);peg(d,43,2)
    return im


def loom():
    im=canvas(128,86);d=ImageDraw.Draw(im)
    timber(d,(1,1,8,83));timber(d,(119,1,126,83));timber(d,(3,2,124,9))
    timber(d,(5,75,122,83));timber(d,(3,14,124,18),True)
    for x,y in ((3,3),(121,3),(3,77),(121,77)):peg(d,x,y)
    for xx in range(14,117,7): d.line((xx,8,xx,18),fill='#ded3b3')
    return im


def shuttle():
    im=canvas(24,9);d=ImageDraw.Draw(im)
    d.polygon([(0,4),(5,0),(18,0),(23,4),(18,8),(5,8)],fill=WOOD[0])
    d.polygon([(2,4),(6,1),(17,1),(21,4),(17,6),(6,6)],fill=WOOD[4])
    d.rectangle((7,2,16,5),fill=WOOD[1])
    for xx in range(8,16,2): d.line((xx,2,xx,5),fill='#e6dcc0')
    d.line((6,7,17,7),fill=WOOD[2]);return im


def beater():
    im=canvas(112,10);d=ImageDraw.Draw(im)
    timber(d,(0,0,111,5))
    for xx in range(3,109,4):d.line((xx,5,xx,9),fill='#c7b892')
    peg(d,2,1);peg(d,107,1);return im


def spool():
    im=canvas(18,28);d=ImageDraw.Draw(im)
    timber(d,(6,3,11,24));timber(d,(1,0,16,4));timber(d,(1,23,16,27))
    return im


def cloth(fold=False):
    im=canvas(32,24 if fold else 16);d=ImageDraw.Draw(im)
    if fold:
        d.polygon([(2,7),(24,2),(30,7),(30,20),(8,23),(2,19)],fill='#77786f')
        d.polygon([(2,7),(24,2),(30,7),(8,13)],fill='#eeeeDF')
        d.polygon([(3,9),(8,14),(29,9),(29,19),(8,22),(3,18)],fill='#bfc1b5')
        for yy in (12,15,18):d.line((8,yy+2,28,yy-3),fill='#858e83')
        d.line((4,8,9,12,26,7),fill='#ffffff')
    else:
        d.rectangle((0,0,31,15),fill='#b5b7a8')
        for yy in range(16):
            for xx in range(32):
                if (xx//2+yy//2)%2==0:d.point((xx,yy),fill='#e0e2d2' if yy%2==0 else '#cbcebc')
                elif xx%2==0:d.point((xx,yy),fill='#989f91')
    return im


def icon(kind):
    im=canvas(12,12);d=ImageDraw.Draw(im)
    if kind=='arrow':
        pts=[(1,4),(6,4),(6,1),(11,6),(6,11),(6,8),(1,8)]
        d.polygon(pts,fill=INK);d.line((2,5,7,5,7,3,9,6,7,8,7,7,2,7),fill='#dfc58e',width=1)
    elif kind in ('good','rough','bad','pending','current'):
        d.rectangle((1,1,10,10),fill=INK);d.rectangle((2,2,9,9),fill={'good':'#678d58','rough':'#b28e4d','bad':'#9b5747','pending':'#514737','current':'#b7a06e'}[kind])
        if kind=='good': d.line((3,6,5,8,9,3),fill='#f5f0d7',width=2)
        elif kind=='rough':d.rectangle((4,4,7,7),outline='#fff0c0');d.point((5,5),fill='#fff0c0')
        elif kind=='bad':d.line((4,3,7,8),fill='#ffe7d6',width=2);d.line((7,3,4,8),fill='#ffe7d6',width=2)
        elif kind=='current':d.polygon([(4,3),(8,6),(4,9)],fill='#fff4cc')
        else:d.line((4,6,7,6),fill='#928573')
    elif kind=='info':
        d.rectangle((2,1,9,10),fill='#5a6b73');d.line((3,2,8,2),fill='#bfccd0');d.line((5,5,6,5,6,8),fill='#f4f0d9');d.point((6,3),fill='#f4f0d9')
    elif kind=='warning':
        d.polygon([(6,0),(11,10),(0,10)],fill=INK);d.polygon([(6,2),(9,9),(2,9)],fill='#d9ae63');d.line((6,4,6,6),fill=INK);d.point((6,8),fill=INK)
    elif kind=='drop':
        d.polygon([(6,0),(10,6),(10,9),(8,11),(4,11),(2,9),(2,6)],fill='#23425a');d.polygon([(6,2),(9,7),(8,9),(4,9),(3,7)],fill='#65b5db');d.point((4,6),fill='#c5f3ef')
    return im


def panel_image(w,h,hc):
    im=canvas(w,h); d=ImageDraw.Draw(im)
    # Woven linen is painted at native pixel density, never stretched into stripes.
    base='#101010' if hc else '#d9cbb0'
    d.rectangle((2,2,w-3,h-3),fill=base)
    if not hc:
        for yy in range(6,h-5,4):
            for xx in range(6,w-5,4):d.point((xx,yy),fill='#e1d3b8')
    border=frame('panel',hc)
    for yy,sy in ((0,0),(h-4,20)):
        for xx in range(4,w-4):im.paste(border.crop((4,sy,5,sy+4)),(xx,yy))
    for xx,sx in ((0,0),(w-4,20)):
        for yy in range(4,h-4):im.paste(border.crop((sx,4,sx+4,5)),(xx,yy))
    for xx,sx in ((0,0),(w-4,20)):
        for yy,sy in ((0,0),(h-4,20)):im.paste(border.crop((sx,sy,sx+4,sy+4)),(xx,yy))
    return im


def textures():
    out={}
    for w,h in ((300,236),(320,236),(300,164),(316,226)):
        for hc in (False,True):out[f'gui/panel_{w}_{h}{"_hc" if hc else ""}.png']=panel_image(w,h,hc)
    for w in (189,286):
        for hc in (False,True):
            im=panel_image(w,94,hc);d=ImageDraw.Draw(im)
            if not hc:
                d.rectangle((3,3,w-4,90),fill='#e9ddc3')
                for yy in range(6,90,5):
                    for xx in range(6,w-4,5):d.point((xx,yy),fill='#ede1c7')
            out[f'gui/paper_{w}{"_hc" if hc else ""}.png']=im
    for kind in ('panel','paper','inset','header','button','button_hover','button_down','button_disabled','track'):
        for hc in (False,True):out[f'gui/{kind}{"_hc" if hc else ""}.png']=frame(kind,hc)
    for hc in (False,True):
        out[f'gui/slot{"_hc" if hc else ""}.png']=slot(False,hc)
        out[f'gui/output_slot{"_hc" if hc else ""}.png']=slot(True,hc)
    out.update({f'gui/{name}.png':fn() for name,fn in [('wheel',wheel),('wheel_stand',stand),('fleece',fleece),('combed_fleece',lambda:fleece(True)),('carder',carder),('loom',loom),('shuttle',shuttle),('beater',beater),('bobbin',spool),('cloth',cloth),('folded_cloth',lambda:cloth(True))]})
    for kind in ('arrow','good','rough','bad','pending','current','info','warning','drop'):out[f'gui/{kind}.png']=icon(kind)
    for parity in (0,1):
        im=canvas(112,64);d=ImageDraw.Draw(im)
        for xx in range(parity*7+3,112,14):
            d.line((xx,0,xx,63),fill='#f0ead4' if parity==0 else '#b0b4a1')
            for yy in range(3,64,6):d.point((xx,yy),fill='#8f957f')
        out[f'gui/warp_{parity}.png']=im
    for direction in ('up','down'):
        im=canvas(12,12);d=ImageDraw.Draw(im)
        pts=[(2,8),(6,3),(10,8)] if direction=='up' else [(2,3),(6,8),(10,3)]
        d.polygon(pts,fill='#f2e2bd');out[f'gui/{direction}.png']=im
    # White neutral fill is tinted by each process; highlights travel by clipping, not by changing progress.
    im=canvas(16,8);d=ImageDraw.Draw(im)
    d.rectangle((0,0,15,7),fill='#b8b8a6');d.line((0,0,15,0),fill='#ffffe0');d.line((0,6,15,6),fill='#77796d');d.line((0,7,15,7),fill='#4c5047')
    for xx in range(0,16,4): d.line((xx,2,xx+1,3),fill='#e1e1c8')
    out['gui/fill.png']=im
    im=canvas(8,12);d=ImageDraw.Draw(im);d.rectangle((0,0,7,11),fill='#47754b')
    for xx in (1,5):d.line((xx,1,xx,10),fill='#b6d795');d.point((xx+1,1),fill='#e2efd1')
    out['gui/target.png']=im
    im=canvas(7,20);d=ImageDraw.Draw(im)
    d.polygon([(0,0),(6,0),(6,3),(4,6),(4,19),(2,19),(2,6),(0,3)],fill=INK)
    d.line((1,1,5,1,3,4,3,18),fill='#fff5ce',width=1);d.line((2,2,4,2),fill='#d3b875')
    out['gui/needle.png']=im
    im=canvas(12,46);d=ImageDraw.Draw(im)
    d.rectangle((0,0,11,45),fill=INK);d.rectangle((1,1,10,44),fill='#a68a5d');d.rectangle((2,3,9,42),fill='#273a3b')
    for yy in (12,22,32):d.line((1,yy,4,yy),fill='#e8d8ae')
    d.line((2,3,2,42),fill='#e9e3c3');d.line((9,4,9,41),fill='#5d6454')
    out['gui/vessel.png']=im
    im=canvas(8,16);d=ImageDraw.Draw(im);d.rectangle((0,0,7,15),fill='#3f80aa')
    for yy in (1,6,11):d.line((1,yy,5,yy),fill='#8bc5d3');d.point((6,yy+1),fill='#5b9ab9')
    out['gui/water.png']=im
    return out
