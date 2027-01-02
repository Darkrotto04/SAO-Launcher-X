"""Write bases, hair and ears for the game."""
from mkhair import *; from ears import ear
import json,gzip,fast_simplification,xatlas
OUT='/home/claude/sao-launcher-x/godot/costumes/heads/'; os.makedirs(OUT,exist_ok=True)
def normals(v,f):
    g=np.cross(v[f[:,1]]-v[f[:,0]],v[f[:,2]]-v[f[:,0]]); N_=np.zeros_like(v)
    for k in range(3): np.add.at(N_,f[:,k],g)
    return N_/np.maximum(np.linalg.norm(N_,axis=1,keepdims=True),1e-12)
def write(name,v,n,uv,a,col,f,info,tex):
    raw=v.astype('<f4').tobytes()+n.astype('<f4').tobytes()+uv.astype('<f4').tobytes()+a.astype('<f4').tobytes()+np.round(np.clip(col,0,1)*255).astype('u1').tobytes()+f[:,[0,2,1]].astype('<u4').tobytes()
    info.update(v=len(v),i=int(f.size),size=len(raw)); open(OUT+name+'.cos','wb').write(gzip.compress(raw,9,mtime=0)); json.dump(info,open(OUT+name+'.json','w'),separators=(',',':'))
    Image.fromarray(tex.astype('u1')).save(OUT+name+'.webp',quality=90); print(name,len(v),len(f),os.path.getsize(OUT+name+'.cos')//1024,'KB',os.path.getsize(OUT+name+'.webp')//1024,'KB',flush=True)
def rmap(R,n=48): return [round(float(x),4) for x in cv2.resize(R.astype('f4'),(n,n),interpolation=cv2.INTER_AREA).ravel()]
EYE=dict(archer=(.105,.582,.030,.030),mage=(.118,.585,.038,.040),swordf=(.155,.59,.030,.025),paladin=(.125,.57,.045,.042),lancer=(.098,.58,.030,.022),bard=(.105,.572,.022,.022))
def out_base(n):
    b=np.load(f'base_{n}.npz'); R,C,sk=b['R'],b['C'].copy(),b['sk']; fem=SEX[n]=='f'
    p,f,uv=mesh(R,300); p2,f2=fast_simplification.simplify(p.astype('f4'),f.astype('i4'),target_count=9000); 
    th=np.arctan2(p2[:,0],p2[:,2]-CEN[2]); X,Y,_=tomap(p2); uv=np.c_[X/N,Y/N]
    # the seam at the back: vertices with x ~ 0 behind
    t=uv[f2]; bad=(t[:,:,0].max(1)-t[:,:,0].min(1))>.5; f3=f2[~bad]
    fb=f2[bad]; ex=[]; exu=[]; nf=[]; nv=len(p2)
    for tr in fb:
        u=uv[tr].copy(); u[u[:,0]<.5,0]+=1; ex+=list(p2[tr]); exu+=list(u); nf.append([nv,nv+1,nv+2]); nv+=3
    if nf: p2=np.vstack([p2,ex]); uv=np.vstack([uv,exu]); f3=np.vstack([f3,nf])
    # smooth normals from the map
    e=2e-3; d=p2-CEN; r=np.linalg.norm(d,axis=1); d/=r[:,None]; a=np.cross(d,[0,1,0]); a/=np.linalg.norm(a,axis=1,keepdims=True)+1e-9; bb=np.cross(a,d)
    def S(dd): dd=dd/np.linalg.norm(dd,axis=1,keepdims=True); return CEN+dd*look(R,CEN+dd)[:,None]
    h=.012; nn=np.cross(S(d+a*h)-S(d-a*h),S(d+bb*h)-S(d-bb*h)); nn/=np.linalg.norm(nn,axis=1,keepdims=True)+1e-9; nn*=np.sign((nn*d).sum(1))[:,None]
    # neck
    m=28; rx,rz=(.40,.40) if fem else (.53,.53); ys=np.linspace(-.35,-2.6,10); nkv=[]; nkn=[]; 
    for y in ys:
        k=(-.35-y)/2.25; cz=-.92-.30*k; w=1-.10*np.sin(min(k*2.2,1)*np.pi)+.25*max(k-.55,0)
        for i in range(m):
            t_=i/m*2*np.pi; nkv.append([np.sin(t_)*rx*w,y,cz+np.cos(t_)*rz*w]); nkn.append([np.sin(t_),0,np.cos(t_)])
    nkf=[[a_*m+i,(a_+1)*m+i,(a_+1)*m+(i+1)%m] for a_ in range(9) for i in range(m)]+[[a_*m+i,(a_+1)*m+(i+1)%m,a_*m+(i+1)%m] for a_ in range(9) for i in range(m)]
    nkv=np.array(nkv); nk=len(nkv); V=np.vstack([p2,nkv]); NN=np.vstack([nn,nkn]); UV=np.vstack([uv,np.tile([.5,.99],(nk,1))]); F=np.vstack([f3,np.array(nkf)+len(p2)])
    # scalp weight: hairline by direction
    t=np.degrees(np.abs(np.arctan2(V[:,0],V[:,2]-CEN[2]))); ph=np.degrees(np.arcsin(np.clip((V[:,1]-CEN[1])/np.linalg.norm(V-CEN,axis=1),-1,1)))
    line=np.interp(t,[0,35,55,72,85,100,125,180],[50,47,40,24,0,-18,-34,-38]); scalp=np.clip((ph-line)/9,0,1); scalp[len(p2):]=0
    col=np.c_[scalp,np.ones(len(V))]
    Cc=cv2.resize(C.astype('f4'),(N,N)); ex_=EYE[n]
    P=lambda u,v: (lambda dd: CEN+dd*look(R,(CEN+dd)[None])[0])(np.array([np.sin(u2ang(u))*np.cos(v2ph(v)),np.sin(v2ph(v)),np.cos(u2ang(u))*np.cos(v2ph(v))]))
    c_=P(.5+ex_[0],ex_[1]); a_=P(.5+ex_[0]+ex_[2],ex_[1]); b_=P(.5+ex_[0],ex_[1]-ex_[3]); mo=P(.538,MO[n]); ex_=[round(float(x),3) for x in (c_[0],c_[1],a_[0]-c_[0],b_[1]-c_[1])]
    info=dict(mouth=[round(float(x),3) for x in mo],sex=SEX[n],sk=[round(float(x)/255,4) for x in sk],rmap=rmap(R),eye=ex_)
    write('face_'+n,V,NN,UV,np.zeros(len(V)),col,F,info,Cc)
MO=dict(archer=.775,mage=.772,swordf=.80,paladin=.765,lancer=.785,bard=.745)
HC=dict(archer=(79,4.6,10),swordf=None)
def out_hair(n,faces=15000,size=1024):
    H=hair(n); T=np.load('base_archer.npz')['R']; Rs=source_map(n,H,T); d=H['d']
    F0=H['q'][H['fh']]; us,ni=np.unique(F0,return_inverse=True); p=H['p'][us]; f=ni.reshape(-1,3); L=H['L'][us]; uv0=d['uv'][H['first']][us]
    # smooth the cut edge
    from collections import Counter
    e=np.sort(np.vstack([f[:,[0,1]],f[:,[1,2]],f[:,[2,0]]]),1); u_,ct=np.unique(e,axis=0,return_counts=True); be=u_[ct==1]; m=len(p); A=coo_matrix((np.ones(2*len(be)),(np.r_[be[:,0],be[:,1]],np.r_[be[:,1],be[:,0]])),shape=(m,m)).tocsr(); deg=np.asarray(A.sum(1)).ravel(); k=deg>0; ps=p.copy()
    for _ in range(25): ps[k]=.5*ps[k]+.5*(A@ps)[k]/deg[k][:,None]
    a=look(Rs,ps); rr=np.linalg.norm(ps-CEN,axis=1); 
    # cut edge dips under the skin
    ps[k]=CEN+(ps-CEN)[k]/rr[k][:,None]*np.where(rr[k]-a[k]<.12,np.minimum(rr[k],a[k]-.015),rr[k])[:,None]
    nh=normals(ps,f)
    v2,f2=(ps,f) if len(f)<=faces else fast_simplification.simplify(ps.astype('f4'),f.astype('i4'),target_count=faces,agg=5)
    v2=np.asarray(v2,float); 
    vm,idx,uv=xatlas.parametrize(v2.astype('f4'),np.asarray(f2).astype('u4')); V=v2[vm]
    # samples of the source with colour
    tv=ps[f]; ar=np.linalg.norm(np.cross(tv[:,1]-tv[:,0],tv[:,2]-tv[:,0]),axis=1); rng=np.random.RandomState(0); ns=900000; ti=rng.choice(len(f),ns,p=ar/ar.sum()); w=rng.dirichlet((1,1,1),ns)
    # use the corner uv of the original faces (seams)
    of=d['f']; orig=of[H['fh'][:len(of)]] ; 
    if len(orig)<len(f): orig=np.vstack([orig,np.tile(orig[:1],(len(f)-len(orig),1))])
    sp=(tv[ti]*w[...,None]).sum(1); su=(d['uv'][orig[ti]]*w[...,None]).sum(1); sc=samp(d['tex'],su).astype(float)
    tr=cKDTree(sp); tn=nh
    pos=np.zeros((size,size,3)); zb=np.full((size,size),-1.); rast(uv[:,0]*size,uv[:,1]*size,np.zeros(len(uv)),V,idx.astype(np.int64),size,zb,pos); ok=zb>-1
    di,ix=tr.query(pos[ok],k=3,workers=-1); ww=1/(di+1e-4); ww/=ww.sum(1,keepdims=True); tex=np.zeros((size,size,3)); tex[ok]=(sc[ix]*ww[...,None]).sum(1)
    _,(iy,ix2)=distance_transform_edt(~ok,return_indices=True); tex=tex[iy,ix2]
    # recolour weight: only what is hair, not ornaments
    Lv=lab(tex[np.clip((uv[:,1]*size).astype(int),0,size-1),np.clip((uv[:,0]*size).astype(int),0,size-1)]/255.)
    hw={'rose':lambda q,p:q[:,0]>-1,'archer':lambda q,p:(q[:,1]<16),'swordf':lambda q,p:q[:,0]>-1,'assassin':lambda q,p:(q[:,1]>26)&~((p[:,0]<-.9)&(p[:,0]>-1.35)&(p[:,2]>-.95)&(p[:,1]<.1)),'paladin':lambda q,p:(q[:,2]>14)&(q[:,0]>35),'lancer':lambda q,p:q[:,0]>-1,'white':lambda q,p:q[:,0]>-1,'ronin':lambda q,p:q[:,1]<14,'demon':lambda q,p:q[:,0]>-1}[n](Lv,V).astype(float)
    lum=(tex[ok]/255.)@[.2126,.7152,.0722]; wm=hw>.5
    med=np.median(tex[np.clip((uv[wm,1]*size).astype(int),0,size-1),np.clip((uv[wm,0]*size).astype(int),0,size-1)],0)
    nn=nh[cKDTree(ps).query(V)[1]]
    write('hair_'+n,V,nn,uv,look(Rs,V),np.c_[np.zeros(len(V)),hw],idx,dict(med=[round(float(x)/255,4) for x in med]),tex)
def out_ear():
    p,f,rgb,uv=ear('archer',lambda p,L:(p[:,0]>.715)&(p[:,1]<.24)&(p[:,1]>-.36)&(p[:,2]>-1.08)&(p[:,2]<-.70)&(L[:,0]>40),None,1)
    f=f[:]; v=p; d=hires('archer'); uq=uv; size=256; lo,hi=uq.min(0),uq.max(0)
    # its own little picture: planar projection from the side
    z,y=v[:,2],v[:,1]; U=np.c_[(z-z.min())/(z.max()-z.min()),1-(y-y.min())/(y.max()-y.min())]*.92+.04
    tr=cKDTree(U); g=(np.arange(size)+.5)/size; G=np.stack(np.meshgrid(g,g),-1).reshape(-1,2); di,ix=tr.query(G,k=4); w=1/(di+1e-3); w/=w.sum(1,keepdims=True); tex=(rgb[ix]*w[...,None]).sum(1).reshape(size,size,3)
    v2,f2=fast_simplification.simplify(v.astype('f4'),f.astype('i4'),target_count=900) if len(f)>900 else (v,f); v2=np.asarray(v2,float); f2=np.asarray(f2); ix=cKDTree(v).query(v2)[1]; U=U[ix]; n_=normals(v2,f2)
    sk=np.median(rgb,0); T=np.load('base_archer.npz')['R']
    write('ear',v2,n_,U,look(T,v2),np.c_[np.zeros(len(v2)),np.ones(len(v2))],f2,dict(sk=[round(float(x)/255,4) for x in sk]),tex)
if __name__=='__main__':
    w=sys.argv[1:]
    for n in ('archer','mage','swordf','paladin','lancer','bard'):
        if not w or 'face' in w: out_base(n)
    for n in T_:
        if not w or n in w: out_hair(n)
    if not w or 'ear' in w: out_ear()
