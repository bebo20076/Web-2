import numpy as np
def unfilter(buf,w,h,bpp,rows):
    stride=w*bpp; out=np.zeros((h,stride),np.uint8); pos=0
    def paeth(a,b,c):
        p=a+b-c;pa=abs(p-a);pb=abs(p-b);pc=abs(p-c)
        return a if(pa<=pb and pa<=pc) else(b if pb<=pc else c)
    prev=np.zeros(stride,np.uint8)
    for y in range(h):
        ft=buf[pos];pos+=1; row=bytearray(buf[pos:pos+stride]);pos+=stride
        if y%rows==0: prev=np.zeros(stride,np.uint8)
        for x in range(stride):
            a=row[x-bpp] if x>=bpp else 0; b=int(prev[x]); c=int(prev[x-bpp]) if x>=bpp else 0
            if ft==1: row[x]=(row[x]+a)&0xff
            elif ft==2: row[x]=(row[x]+b)&0xff
            elif ft==3: row[x]=(row[x]+((a+b)>>1))&0xff
            elif ft==4: row[x]=(row[x]+paeth(a,b,c))&0xff
        out[y]=np.frombuffer(bytes(row),np.uint8); prev=out[y]
    return out
def to_rgb(img,w,h):
    px=img.reshape(h,w,3); lo=px[...,0].astype(np.uint16);hi=px[...,1].astype(np.uint16); v=(hi<<8)|lo
    r=((v>>11)&0x1f)<<3;g=((v>>5)&0x3f)<<2;b=(v&0x1f)<<3
    return np.stack([r,g,b],-1).astype(np.uint8)
