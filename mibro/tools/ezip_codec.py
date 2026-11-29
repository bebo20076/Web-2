import struct
# ---- DEFLATE constants ----
CL_ORDER=[16,17,18,0,8,7,9,6,10,5,11,4,12,3,13,2,14,1,15]
LEN_BASE=[3,4,5,6,7,8,9,10,11,13,15,17,19,23,27,31,35,43,51,59,67,83,99,115,131,163,195,227,258]
LEN_EXTRA=[0,0,0,0,0,0,0,0,1,1,1,1,2,2,2,2,3,3,3,3,4,4,4,4,5,5,5,5,0]
DIST_BASE=[1,2,3,4,5,7,9,13,17,25,33,49,65,97,129,193,257,385,513,769,1025,1537,2049,3073,4097,6145,8193,12289,16385,24577]
DIST_EXTRA=[0,0,0,0,1,1,2,2,3,3,4,4,5,5,6,6,7,7,8,8,9,9,10,10,11,11,12,12,13,13]

class BitR:
    def __init__(s,data,bitpos=0): s.d=data; s.p=bitpos
    def bit(s):
        b=(s.d[s.p>>3]>>(s.p&7))&1; s.p+=1; return b
    def bits(s,n):
        v=0
        for i in range(n): v|=s.bit()<<i
        return v
    def align4(s, origin=0):
        # align absolute byte position to 4-byte boundary (relative to file origin)
        s.p=(s.p+7)&~7  # to byte
        bytepos=s.p>>3
        bytepos=(bytepos - origin + 3)//4*4 + origin
        s.p=bytepos<<3

def build_huff(lengths):
    # canonical huffman decode table: map (len,code)->sym ; return dict by (length)
    maxlen=max(lengths) if lengths else 0
    bl_count=[0]*(maxlen+1)
    for l in lengths:
        if l>0: bl_count[l]+=1
    code=0; next_code=[0]*(maxlen+1)
    for b in range(1,maxlen+1):
        code=(code+bl_count[b-1])<<1; next_code[b]=code
    table={}
    for sym,l in enumerate(lengths):
        if l>0:
            table[(l,next_code[l])]=sym; next_code[l]+=1
    return table,maxlen
def decode_sym(br,table,maxlen):
    code=0
    for l in range(1,maxlen+1):
        code=(code<<1)|br.bit()
        if (l,code) in table: return table[(l,code)]
    raise ValueError('bad huff code')

def read_tables(br):
    HLIT=br.bits(5)+257; HDIST=br.bits(5)+1; HCLEN=br.bits(4)+4
    cl=[0]*19
    for i in range(HCLEN): cl[CL_ORDER[i]]=br.bits(3)
    clt,clm=build_huff(cl)
    lens=[]
    while len(lens)<HLIT+HDIST:
        s=decode_sym(br,clt,clm)
        if s<16: lens.append(s)
        elif s==16: r=br.bits(2)+3; lens+= [lens[-1]]*r
        elif s==17: r=br.bits(3)+3; lens+=[0]*r
        elif s==18: r=br.bits(7)+11; lens+=[0]*r
    ll=lens[:HLIT]; dl=lens[HLIT:HLIT+HDIST]
    return build_huff(ll),build_huff(dl)

def decode_ezip(d):
    hdr=struct.unpack('<I',d[:4])[0]
    fmt=hdr&0x1f; w=(hdr>>10)&0x7ff; h=(hdr>>21)&0x7ff
    ctrl=d[8]; depth=d[9]; rows=struct.unpack('>H',d[20:22])[0]; nblk=struct.unpack('>H',d[22:24])[0]
    bpp=depth//8
    bt=[struct.unpack('>I',d[24+4*i:28+4*i])[0] for i in range(nblk)]
    datastart=24+4*nblk
    br=BitR(d, datastart*8)
    (llt,llm),(dlt,dlm)=read_tables(br)
    br.align4(0)
    out=bytearray()
    while True:
        bfinal=br.bit(); btype=br.bits(2)
        if btype==0:
            # stored: 16-bit len, 4 skipped bytes? per spec "16-bit length then 4 skipped bytes"
            ln=br.bits(16); _=br.bits(32)  # LEN then skip (NLEN region)
            for _ in range(ln):
                out.append(br.bits(8))
        else:
            while True:
                s=decode_sym(br,llt,llm)
                if s<256: out.append(s)
                elif s==256: break
                else:
                    li=s-257; length=LEN_BASE[li]+br.bits(LEN_EXTRA[li])
                    ds=decode_sym(br,dlt,dlm)
                    dist=DIST_BASE[ds]+br.bits(DIST_EXTRA[ds])
                    for _ in range(length): out.append(out[-dist])
        br.align4(0)
        if bfinal: break
    return fmt,w,h,bpp,rows,bytes(out)

if __name__=='__main__':
    import sys
    d=open(sys.argv[1],'rb').read()
    fmt,w,h,bpp,rows,buf=decode_ezip(d)
    print('fmt',fmt,'w',w,'h',h,'bpp',bpp,'rows',rows,'decoded',len(buf),'expected',h*(w*bpp+1))
    # adler check
    import zlib
    adl=struct.unpack('>I',d[-4:])[0]
    print('adler stored',hex(adl),'computed',hex(zlib.adler32(buf)&0xffffffff),'MATCH' if (zlib.adler32(buf)&0xffffffff)==adl else 'NO')
