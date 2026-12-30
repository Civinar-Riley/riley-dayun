"""Original pixel art for the four components and the truck material atlas. Requires Pillow."""
from pathlib import Path
import json,random,math
from PIL import Image,ImageDraw
root=Path(__file__).resolve().parents[1]/'src/main/resources/assets/riley_dayun'
for p in ('textures/item','textures/entity','models/item'): (root/p).mkdir(parents=True,exist_ok=True)
navy='#102133'; blue='#314a63'; dim='#65819b'; white='#f7ffff'; grey='#b8cdda'; tyre='#121d2b'; orange='#ffa532'

def save(name):
    im.save(root/'textures/item'/f'{name}.png')
    (root/'models/item'/f'{name}.json').write_text(json.dumps({'parent':'minecraft:item/generated','textures':{'layer0':'riley_dayun:item/'+name}},indent=2)+'\n')

def wheel(x,y,r):
    for j,c in enumerate((tyre,blue,tyre,grey,dim,navy)):
        rr=r-j
        if rr>=0: d.ellipse((x-rr,y-rr,x+rr,y+rr),fill=c)
    if r<=3: d.point((x,y),white)
    else: d.rectangle((x-1,y-1,x+1,y+1),fill=white)

def cab(x,y):
    d.rectangle((x,y,x+10,y+13),fill=white,outline=navy)
    d.rectangle((x+1,y+2,x+9,y+6),fill=blue)
    d.line((x+1,y+2,x+9,y+2),fill=dim)
    for i in (3,4): d.line((x+i,y+3,x+i-1,y+5),fill='#87c4d8')
    d.rectangle((x+2,y+8,x+8,y+11),fill=navy)
    for dy in (8,10): d.line((x+3,y+dy,x+7,y+dy),fill=dim)
    for i in (1,9): d.point((x+i,y+11),orange)
    d.line((x+2,y+12,x+8,y+12),fill=grey)

im=Image.new('RGBA',(32,32));d=ImageDraw.Draw(im)
d.rectangle((1,12,30,18),fill=dim,outline=navy); d.rectangle((1,13,30,14),fill=grey)
for x in (8,23): wheel(x,16,7)
save('axle')
im=Image.new('RGBA',(32,32));d=ImageDraw.Draw(im)
d.rectangle((18,4,26,25),fill=grey,outline=navy);d.rectangle((20,9,25,15),fill=blue)
front=Image.new('RGBA',(11,14)); d=ImageDraw.Draw(front);cab(0,0)
im.alpha_composite(front.resize((18,23),Image.Resampling.NEAREST),(3,4)); d=ImageDraw.Draw(im)
d.rectangle((21,18,25,19),fill=dim); d.line((1,9,1,14),fill=navy);d.line((2,10,3,10),fill=navy)
save('cab')
im=Image.new('RGBA',(32,32));d=ImageDraw.Draw(im)
d.rectangle((1,6,30,24),fill=grey,outline=navy);d.rectangle((2,7,22,21),fill=white)
for x in range(4,22,4):d.line((x,8,x,20),fill='#e0edf2')
for x in (22,24,28): d.line((x,7,x,22),fill=blue)
for x in range(3,22,5): d.line((x,22,x+2,22),fill='#e95939')
d.line((2,23,29,23),fill=dim);save('trailer')
im=Image.new('RGBA',(32,32));d=ImageDraw.Draw(im)
d.rectangle((11,5,30,21),fill=white,outline=navy);d.rectangle((12,6,29,7),fill=grey)
for x in range(14,30,3): d.line((x,8,x,18),fill='#dde8ef')
d.rectangle((10,19,30,21),fill=blue)
for x in range(13,30,4): d.line((x,19,x+1,19),fill=orange)
cab(1,9)
for x in (5,13,21,25,29):wheel(x,23,2)
save('truck')
atlas=Image.new('RGBA',(128,128),'white');rand=random.Random(751)
for x in range(32):
    for y in range(32):
        c=rand.choice([249,252,254,255]); atlas.putpixel((x,y),(c,c,c,255))
for y in range(32):
    for x in range(32):
        c=215 if (x+y//4) in (3,4,8,9,10,25) else 255 if y<6 else 173
        atlas.putpixel((x+32,y),(c,c,255,255))
        c=rand.choice([205,231,233,250,244]) if y%5 else 214
        atlas.putpixel((x+64,y),(c,c,c,255))
        c=rand.choice([249,252,255]) if y>1 else 237
        atlas.putpixel((x+96,y),(c,c,255,255))
        c=165 if y%8==0 else rand.choice([215,234,247,255])
        atlas.putpixel((x,y+32),(c,c,c,255))
atlas.save(root/'textures/entity/truck.png')

# A seamless, worn lane marking over the dark asphalt of the advancement tab.
road=root/'textures/gui/advancements'
road.mkdir(parents=True,exist_ok=True)
tile=Image.new('RGB',(16,16))
for y in range(16):
    for x in range(16):
        shade=rand.choice([-5,-3,-1,0,0,2,3,6])
        base=(65,62,50) if y==7 and 3<=x<12 else (34,43,52)
        tile.putpixel((x,y),tuple(c+shade for c in base))
tile.save(road/'asphalt.png')
