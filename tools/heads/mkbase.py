from base import *
import cv2
from scipy.ndimage import gaussian_filter,distance_transform_edt,binary_erosion
POLY=dict(
archer=('B',.5,[(.375,.372),(.615,.372),(.64,.5),(.66,.58),(.72,.6),(.78,.72),(.80,.85),(.80,.90),(.2,.90),(.2,.85),(.22,.72),(.28,.62),(.325,.56),(.35,.47)]),
mage=('L',.5,[(.30,.53),(.335,.498),(.43,.498),(.465,.53),(.5,.535),(.5,.86),(.35,.84),(.31,.78),(.285,.68),(.285,.58)]),
paladin=('R',.505,[(.505,.615),(.55,.565),(.56,.49),(.60,.485),(.66,.505),(.695,.53),(.70,.6),(.69,.66),(.65,.69),(.63,.745),(.72,.76),(.72,.9),(.505,.9)]),
swordf=('L',.508,[(.508,.44),(.465,.365),(.37,.345),(.33,.36),(.29,.43),(.25,.51),(.2,.56),(.195,.65),(.195,.8),(.195,.9),(.508,.9)]),
lancer=('R',.50,[(.50,.67),(.515,.6),(.515,.56),(.515,.45),(.54,.415),(.585,.42),(.61,.48),(.635,.52),(.66,.545),(.69,.58),(.71,.66),(.77,.68),(.78,.75),(.80,.86),(.78,.88),(.5,.90)]),
bard=('R',.495,[(.495,.69),(.55,.675),(.565,.62),(.535,.57),(.53,.52),(.55,.50),(.60,.44),(.62,.46),(.645,.53),(.675,.59),(.69,.65),(.665,.69),(.68,.74),(.74,.74),(.73,.79),(.66,.83),(.60,.87),(.495,.88)]),
white=('R',.50,[(.50,.71),(.56,.70),(.55,.65),(.53,.61),(.545,.53),(.565,.48),(.59,.45),(.62,.5),(.655,.55),(.665,.6),(.65,.68),(.64,.72),(.72,.75),(.77,.78),(.78,.86),(.6,.89),(.5,.89)]),
assassin=('L',.495,[(.495,.70),(.42,.69),(.412,.625),(.437,.61),(.428,.57),(.42,.5),(.40,.53),(.345,.555),(.33,.58),(.335,.64),(.36,.72),(.385,.77),(.30,.82),(.22,.86),(.22,.89),(.495,.89)]))
GEO=dict(
archer=[[(.40,.44),(.60,.44),(.61,.5),(.63,.56),(.655,.62),(.66,.68),(.76,.78),(.78,.90),(.22,.90),(.24,.78),(.34,.68),(.345,.62),(.37,.56),(.39,.5)]],
mage=[[(.322,.57),(.345,.54),(.45,.55),(.5,.58),(.5,.86),(.36,.83),(.335,.78),(.32,.68),(.315,.61)]],
paladin=[],
swordf=[[(.508,.50),(.455,.41),(.39,.40),(.34,.45),(.29,.52),(.25,.57),(.22,.65),(.215,.88),(.508,.88)]],
lancer=[[(.5,.75),(.56,.74),(.70,.72),(.76,.77),(.77,.86),(.5,.89)],[(.555,.48),(.58,.47),(.60,.5),(.64,.555),(.66,.6),(.56,.62),(.55,.56)]],
bard=[[(.495,.74),(.565,.72),(.59,.64),(.575,.58),(.57,.54),(.60,.5),(.615,.52),(.63,.56),(.65,.61),(.655,.66),(.635,.70),(.645,.76),(.70,.77),(.69,.82),(.66,.87),(.495,.88)]],
white=[[(.5,.745),(.62,.745),(.70,.77),(.76,.80),(.76,.86),(.5,.88)]],
assassin=[])
REFG=dict(f='archer',m='archer')
SEX=dict(archer='f',mage='f',paladin='f',swordf='f',lancer='m',bard='m',white='m',assassin='f')
RAD=np.array([.745,.82,.98]); CC=np.array([0,.2,-.86])
def template(D):
    o=(CEN-CC)/RAD; d=D/RAD; a=(d*d).sum(-1); b=2*(d*o).sum(-1); c=(o*o).sum()-1
    return (-b+np.sqrt(b*b-4*a*c))/(2*a)
def screened(diff,known,n=256,lam=.0005,it=6000):
    k=cv2.resize(known.astype('f4'),(n,n),interpolation=cv2.INTER_AREA)>.5; d=cv2.resize(np.where(known,diff,0).astype('f4'),(n,n),interpolation=cv2.INTER_AREA)/np.maximum(cv2.resize(known.astype('f4'),(n,n),interpolation=cv2.INTER_AREA),1e-3)
    x=np.where(k,d,0)
    for _ in range(it):
        p=np.pad(x,1,mode='edge'); p[:,0]=x[:,-1].tolist()[0] if False else p[:,0]
        y=(p[:-2,1:-1]+p[2:,1:-1]+p[1:-1,:-2]+p[1:-1,2:])/(4+lam*4); x=np.where(k,d,y)
    return cv2.resize(x,(N,N),interpolation=cv2.INTER_CUBIC)
def base(n,dbg=False):
    half,ax,poly=POLY[n]
    z=np.load(f'm_{n}.npz') if os.path.exists(f'm_{n}.npz') else None
    if z is None: r,c=maps(n); np.savez(f'm_{n}.npz',r=r,c=c.astype('u1')); z=dict(r=r,c=c.astype('u1'))
    r,c=z['r'].copy(),z['c'].copy()
    m=np.zeros((N,N),'u1'); cv2.fillPoly(m,[np.round(np.array(poly)*N).astype(int)],1); m=m.astype(bool)&(r>0)
    if n=='archer':
        L=lab(c.reshape(-1,3)/255.).reshape(N,N,3); hair=(L[...,1]<10.5)&(L[...,0]>45); hair=cv2.morphologyEx(hair.astype('u1'),cv2.MORPH_OPEN,np.ones((5,5)))>0; U,V=np.meshgrid((np.arange(N)+.5)/N,(np.arange(N)+.5)/N)
        eye=(np.abs(np.abs(U-.5)-.085)<.075)&(V>.488)&(V<.62)&~((np.abs(U-.5)>.14)&(V<.55)); hair&=~eye; hair&=(V<.62)|(np.abs(U-.5)>.27); hair=cv2.dilate(hair.astype('u1'),np.ones((9,9)))>0; hair&=~eye
        sm=cv2.medianBlur(r.astype('f4'),5); m&=~hair; m&=~((U-.5)**2+((V-.492)*.8)**2<.03**2)
        m&=~(((U-.5)**2+(V-.97)**2)<.0)
    g=np.zeros((N,N),'u1'); [cv2.fillPoly(g,[np.round(np.array(q)*N).astype(int)],1) for q in GEO[n]]; g=g.astype(bool)&(r>0)
    # shift the axis to the middle and mirror
    sh=int(round((.5-ax)*N)); r,c,m,g=[np.roll(a,sh,1) for a in (r,c,m,g)]
    if half in 'LR':
        s=slice(0,N//2) if half=='L' else slice(N//2,N)
        for a in (r,c,m,g):
            h=a[:,s].copy(); 
            if half=='L': a[:,N//2:]=h[:,::-1]
            else: a[:,:N//2]=h[:,::-1]
    else:
        mm=m[:,::-1]; fill=mm&~m; r[fill]=r[:,::-1][fill]; c[fill]=c[:,::-1][fill]; m=m|fill
    D=dirs(); ref=REFG[SEX[n]]; T=template(D) if ref==n else np.load(f'base_{ref}.npz')['R']
    m2=binary_erosion(m,iterations=3); g=binary_erosion(g,iterations=2)
    R=T+screened(r-T,g); R=np.where(g,r,R); inn=distance_transform_edt(g); oo=distance_transform_edt(~g)
    for sg,a0 in ((18,14),(9,8)):
        S=cv2.GaussianBlur(R.astype('f4'),(0,0),sg); w=np.clip(inn/a0-.15,0,1)*(oo==0); w=w*w*(3-2*w); R=R*w+S*(1-w)
    w=np.exp(-((np.arange(N)-N/2+.5)/5)**2)[None]; R=R*(1-w)+cv2.GaussianBlur(R.astype('f4'),(0,0),4)*w
    R=cv2.GaussianBlur(R.astype('f4'),(0,0),3.5 if n=='swordf' else 1.6)
    # colour
    Lc=lab(cv2.GaussianBlur(c,(0,0),1.2).reshape(-1,3)/255.).reshape(N,N,3); sk=np.median(c[m2],0); sl=np.median(Lc[m2],0)
    U,V=np.meshgrid(np.abs((np.arange(N)+.5)/N-.5),(np.arange(N)+.5)/N)
    feat=(U>.02)&(U<dict(swordf=.25,mage=.205,paladin=.195,archer=.178,lancer=.16).get(n,.172))&(V>.475)&(V<.645)|(U<.125)&(V>.73)&(V<.88)|(U<.055)&(V>.64)&(V<.74)
    dl=Lc-sl; like=(dl[...,0]/26)**2+(dl[...,1]/11)**2+(dl[...,2]/12)**2<1
    bad=~like&~feat
    if n=='assassin': bad|=(Lc[...,1]>30)
    if n=='paladin': bad|=(Lc[...,2]>23)&(Lc[...,1]<14)&(Lc[...,0]>60)
    m2&=~(cv2.dilate(cv2.morphologyEx((bad&m2).astype('u1'),cv2.MORPH_OPEN,np.ones((3,3))),np.ones((11,11)))>0)
    k0=(m2&like&~(feat&(V<.73))).astype(float); fill=np.tile(sk,(N,N,1)).astype(float); cf=c.astype('f4')
    for sg in (120,45,16):
        ws=cv2.GaussianBlur(k0,(0,0),sg); S=np.stack([cv2.GaussianBlur(cf[...,q]*k0,(0,0),sg) for q in range(3)],-1)/np.maximum(ws,1e-6)[...,None]; t=np.clip(ws*3.5-.1,0,1)[...,None]; fill=fill*(1-t)+S*t
    far=np.clip(distance_transform_edt(~m2)/220,0,1)[...,None]; fill=fill*(1-far)+sk*far
    de=distance_transform_edt(m2); ft=cv2.GaussianBlur(feat.astype('f4'),(0,0),8); a=np.clip(de/(8*ft+46*(1-ft)),0,1); a=(a*a*(3-2*a))[...,None]; C=c*a+fill*(1-a)
    # one even skin colour: slow changes of the painted light are taken out, a little blush stays
    k1=(like&(a[...,0]>.3)&~(feat&(V<.73))&~((U<.125)&(V>.73)&(V<.84))).astype('f4')+.02; k1[a[...,0]<=.3]=.6; lo=np.stack([cv2.GaussianBlur((C[...,q]*k1).astype('f4'),(0,0),26) for q in range(3)],-1)/cv2.GaussianBlur(k1,(0,0),26)[...,None]
    C=np.clip(C*(sk/np.maximum(lo,8))**.9,0,255)
    if SEX[n]=='m':
        th=np.degrees(np.abs(u2ang((np.arange(N)+.5)/N)))[None]; ph=np.degrees(v2ph((np.arange(N)+.5)/N))[:,None]
        q=np.clip((-ph-5)/30,0,1); R=R*(1+.085*np.exp(-((th-52)/27)**2)*q*q*(3-2*q))
    C[int(.975*N):]=sk
    return R,C,sk,m2
def mesh(R,n=240):
    g=np.linspace(0,1,n); U,V=np.meshgrid(g,g); th,ph=u2ang(U),v2ph(V); D=np.stack([np.sin(th)*np.cos(ph),np.sin(ph),np.cos(th)*np.cos(ph)],-1)
    rr=cv2.remap(R.astype('f4'),(U*N-.5).astype('f4'),(V*N-.5).astype('f4'),cv2.INTER_LINEAR,borderMode=cv2.BORDER_REPLICATE)
    p=(CEN+D*rr[...,None]).reshape(-1,3); i=np.arange(n*n).reshape(n,n); a,b,c,d=i[:-1,:-1].ravel(),i[:-1,1:].ravel(),i[1:,1:].ravel(),i[1:,:-1].ravel()
    return p,np.vstack([np.c_[a,d,c],np.c_[a,c,b]]),np.c_[U.ravel(),V.ravel()]
if __name__=='__main__':
    rows=[]
    for n in sys.argv[1:] or POLY:
        R,C,sk,m=base(n); p,f,uv=mesh(R); col=cv2.remap(C.astype('f4'),(uv[:,0]*N-.5).astype('f4').reshape(240,240),(uv[:,1]*N-.5).astype('f4').reshape(240,240),cv2.INTER_LINEAR,borderMode=cv2.BORDER_REPLICATE).reshape(-1,3)
        np.savez(f'base_{n}.npz',R=R,C=C,sk=sk,m=m); rows.append(np.hstack([view(p,f,col,y,W=400,span=2.8) for y in (0,-40,90)]))
    while len(rows)%2: rows.append(rows[0]*0)
    Image.fromarray(np.vstack([np.hstack(rows[i:i+2]) for i in range(0,len(rows),2)])).save('/tmp/b3.png')
