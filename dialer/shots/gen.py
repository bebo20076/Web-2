import random, math
from PIL import Image, ImageDraw, ImageFilter, ImageFont
random.seed(7)
def grad(w,h,cols):
    im=Image.new('RGB',(w,h));d=ImageDraw.Draw(im)
    for y in range(h):
        t=y/(h-1);i=min(int(t*(len(cols)-1)),len(cols)-2);u=t*(len(cols)-1)-i
        c=[int(cols[i][k]+(cols[i+1][k]-cols[i][k])*u) for k in range(3)];d.line([(0,y),(w,y)],fill=tuple(c))
    return im
def scene(name,cols,glow):
    w,h=1080,2340;im=grad(w,h,cols);o=Image.new('RGBA',(w,h));d=ImageDraw.Draw(o)
    for _ in range(14):
        x,y,r=random.randint(0,w),random.randint(0,h),random.randint(120,380);c=random.choice(glow)
        d.ellipse([x-r,y-r,x+r,y+r],fill=c+(70,))
    o=o.filter(ImageFilter.GaussianBlur(90));im=Image.alpha_composite(im.convert('RGBA'),o)
    d=ImageDraw.Draw(im)
    for _ in range(160):
        x,y=random.randint(0,w),random.randint(0,h//2);s=random.choice([1,1,2,3]);d.ellipse([x,y,x+s,y+s],fill=(255,255,255,random.randint(90,230)))
    # mountains
    for k,(base,col) in enumerate([(1500,(40,20,70)),(1700,(25,12,45)),(1900,(12,6,24))]):
        pts=[(0,h)];x=0
        while x<=w: pts.append((x,base+math.sin(x/170+k*2)*90+math.sin(x/53+k)*25));x+=20
        pts+= [(w,h)];d.polygon(pts,fill=col+(255,))
    im.convert('RGB').save(name,quality=92)
scene('bg_main.jpg',[(18,10,48),(70,30,130),(200,70,140),(255,140,90)],[(255,90,180),(120,80,255),(255,170,80)])
scene('bg_call.jpg',[(8,20,60),(40,60,170),(140,60,200),(255,120,160)],[(80,160,255),(255,100,200),(140,90,255)])
f=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',220)
for n,a,b in [('Sara',(255,94,140),(255,180,90)),('Omar',(70,140,255),(60,220,200)),('Mom',(170,90,255),(255,110,190)),('Nour',(255,150,60),(255,90,90)),('Adam',(50,200,130),(40,140,255)),('Lina',(255,120,200),(140,120,255))]:
    im=Image.new('RGB',(512,512));d=ImageDraw.Draw(im)
    for y in range(512):
        t=y/511;d.line([(0,y),(512,y)],fill=tuple(int(a[k]+(b[k]-a[k])*t) for k in range(3)))
    d.text((256,256),n[0],font=f,fill='white',anchor='mm');im.save(f'av_{n}.jpg',quality=92)
