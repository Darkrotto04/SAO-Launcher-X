from mkbase import *
from labels import *
from scipy.sparse.csgraph import connected_components
SRCADJ={}   # extra scale and shift of the source head: n -> (scale, dy, dz)
def hair(n):
    d=hires(n); z=np.load(f'f_{n}.npz'); c=canon(n,d['v'],(z['o'],z['R'],float(z['s'])))
    if n in SRCADJ: k,dy,dz=SRCADJ[n]; c=c*k+[0,dy,dz]
    p,q,inv,first=weld(c,d['f']); L=np.zeros((len(p),3)); np.add.at(L,inv,d['col']); L/=np.bincount(inv)[:,None]; hd=d['head'][first]
    h=T_[n](p,L)&hd
    if n=='demon': h&=~((np.abs(p[:,0])>.87)&(p[:,1]>.3)&(p[:,2]>-1.75)|(np.abs(p[:,0])>1.15)&(p[:,1]>.12)|(p[:,1]>1.25)&(np.abs(p[:,0])>.45))
    e=edges(q); m=len(p); A=coo_matrix((np.ones(2*len(e)),(np.r_[e[:,0],e[:,1]],np.r_[e[:,1],e[:,0]])),shape=(m,m)).tocsr(); deg=np.maximum(np.asarray(A.sum(1)).ravel(),1)
    x=h.astype(float)
    for _ in range(14 if m>20000 else 2): x=.5*x+.5*(A@x)/deg
    h=(x>.5)&hd
    for want in (True,False):       # islands
        k=h==want; o=k[e[:,0]]&k[e[:,1]]; _,co=connected_components(coo_matrix((np.ones(o.sum()),(e[o,0],e[o,1])),shape=(m,m)),directed=False); sz=np.bincount(co); big=m*.004 if want else m*.0025
        h[k&(sz[co]<big)]=not want
    h&=hd
    fh=h[q].sum(1)>=2; skin=hd[q].all(1)&(h[q].sum(1)==0)
    if n=='demon':                     # close the holes that the horns leave
        from collections import defaultdict
        b=q[fh]; cnt=defaultdict(int)
        for t in b:
            for a,c_ in ((0,1),(1,2),(2,0)): cnt[(t[a],t[c_])]+=1
        nx={b_:a for (a,b_) in cnt if (b_,a) not in cnt}; P=[p]; Q=[q]; Ls=[L]; add=0; seen=set()
        for s0 in list(nx):
            if s0 in seen: continue
            loop=[]; cur=s0
            while cur in nx and cur not in seen: seen.add(cur); loop.append(cur); cur=nx[cur]
            X=p[loop]; 
            if cur!=s0 or len(loop)<12: continue
            m_=np.median(X,0); m_[0]=np.sign(m_[0])*min(abs(m_[0]),.80)
            if abs(m_[0])<.5 or m_[1]<.15: continue
            k=len(p)+add; add+=1; P.append(m_[None]); Ls.append(np.median(L[loop],0)[None]); lp=np.array(loop); Q.append(np.c_[lp,np.roll(lp,-1),np.full(len(lp),k)])
        if add:
            n0=len(q); p=np.vstack(P); q=np.vstack(Q); L=np.vstack(Ls); first=np.r_[first,np.full(add,first[np.where(h)[0][0]])]; hd=np.r_[hd,np.ones(add,bool)]; h=np.r_[h,np.ones(add,bool)]
            fh=np.r_[fh,np.ones(len(q)-n0,bool)]; skin=np.r_[skin,np.zeros(len(q)-n0,bool)]; print('tutup',add)
    if n=='swordf':                    # the swept side on both sides: it covers the temples and the ears
        p=p.copy(); p[:,0]-=-.02; f_=q[fh]; s_=(p[f_][:,:,0]>0).any(1); o_=d['f'][fh[:len(d['f'])]][s_]; f_=f_[s_]; u_,i_=np.unique(f_,return_inverse=True); g_=i_.reshape(-1,3); P=p[u_]; P[:,0]=np.maximum(P[:,0],0)*.93; m_=len(u_)
        p=np.vstack([P,P*[-1,1,1]]); L=np.vstack([L[u_]]*2); first=np.r_[first[u_],first[u_]]; fh=np.ones(2*len(g_),bool); q=np.vstack([g_,g_[:,::-1]+m_]); h=np.ones(2*m_,bool); skin=~fh; inv=None
        d=dict(d); d['f']=np.vstack([o_,o_[:,::-1]])
    return dict(p=p,q=q,L=L,h=h,fh=fh,skin=skin,d=d,first=first,inv=inv)
def source_map(n,H,T):
    """radius of the head under this hair"""
    X,Y,Z=tomap(H['p']); zb=np.full((N,N),-1.); o=np.zeros((N,N,1)); rast(X,Y,Z,np.zeros((len(Z),1)),H['q'][H['skin']].astype(np.int64),N,zb,o)
    zh=np.full((N,N),-1.); rast(X,Y,Z,np.zeros((len(Z),1)),H['q'][H['fh']].astype(np.int64),N,zh,o)
    hold=cv2.erode((zh>0).astype('u1'),np.ones((3,3)))>0
    k=(zb>0)&~cv2.dilate((zh>0).astype('u1'),np.ones((9,9))).astype(bool)&(np.abs(zb-T)<.22)
    R=T+screened(zb-T,k,it=3000); R=np.where(k,zb,R)
    hr=np.where(zh>0,zh,9); inner=cv2.erode(hr.astype('f4'),np.ones((25,25)))-.05; R=np.minimum(R,inner); return cv2.GaussianBlur(R.astype('f4'),(0,0),7)
def look(R,p):
    from scipy.ndimage import map_coordinates
    X,Y,_=tomap(p); return map_coordinates(R,[Y-.5,X-.5],order=1,mode='nearest')
def fit(p,Rs,Rb):
    q=p-CEN; r=np.linalg.norm(q,axis=1); a,b=look(Rs,p),look(Rb,p); h=r-a; n=r+(b-a)*np.exp(-np.maximum(h,0)/.5); n=np.maximum(n,b-.02); return CEN+q/r[:,None]*n[:,None]
if __name__=='__main__':
    rows=[]; BA=dict(f='archer',m='lancer')
    for n in sys.argv[1:] or T_:
        H=hair(n); b=np.load('base_archer.npz' if n in ('archer','swordf','assassin','paladin') else 'base_lancer.npz'); T=np.load('base_archer.npz')['R']; Rs=source_map(n,H,T)
        us,ni=np.unique(H['q'][H['fh']],return_inverse=True); hp=fit(H['p'][us],Rs,b['R']); rgb=samp(H['d']['tex'],H['d']['uv'])[H['first']][us].astype(float)
        np.savez(f'hair_{n}.npz',p=H['p'][us],f=ni.reshape(-1,3),rgb=rgb,Rs=Rs,uv=H['d']['uv'][H['first']][us])
        bp,bf,uv=mesh(b['R']); bc=samp(b['C'],np.c_[uv[:,0],1-uv[:,1]])
        V=np.vstack([bp,hp]); F=np.vstack([bf,ni.reshape(-1,3)+len(bp)]); C=np.vstack([bc,rgb]); print(n,len(us),flush=True)
        rows.append(np.hstack([view(V,F,C,y,W=300,span=3.4,cy=.1) for y in (0,-40,90,180)]))
    while len(rows)%2: rows.append(rows[0]*0)
    while len(rows)%2: rows.append(rows[0]*0)
    Image.fromarray(np.vstack([np.hstack(rows[i:i+2]) for i in range(0,len(rows),2)])).save('/tmp/h1.png')
