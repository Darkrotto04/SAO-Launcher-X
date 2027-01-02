"""Full dwarf beard with moustache, grown from the jaw of a face."""
from export import *
def go():
    R=np.load('base_bard.npz')['R']; n,m=97,60; A=np.linspace(-1,1,n); rng=np.random.RandomState(3)
    V=np.zeros((m,n,3)); tx=np.zeros((m,n,2))
    for i,a in enumerate(A):
        th=np.radians(80)*a; top=np.radians(np.interp(abs(a),[0,.18,.35,.6,1],[-45,-43,-34,-22,-4])); bot=np.radians(-60)
        for j in range(m):
            b=j/(m-1); tx[j,i]=((a+1)/2,b)
            s=min(b/.42,1); ph=top+(bot-top)*s; d=np.array([np.sin(th)*np.cos(ph),np.sin(ph),np.cos(th)*np.cos(ph)]); r=look(R,(CEN+d)[None])[0]
            fat=.02+.17*np.sin(min(s*1.25,1)*np.pi/2)*(1-.35*abs(a)**3) if b>0 else -.02
            st=.030*np.sin(a*46+2.1*np.sin(b*5+a*3))+.016*np.sin(a*95+b*9); p=CEN+d*(r+fat+st*min(s*2,1))
            if b>.42:
                h=(b-.42)/.58; w=1-abs(a)**2.2; e=np.array([p[0]*.34+.10*np.sin(a*11)*(1-h),-1.05-1.15*w-.10*np.cos(a*23),(.62-.10*abs(a)-.15*(1-w))]); q=h**.85; c=p+np.array([0,-.55*h,.10*np.sin(h*np.pi)]); p=c*(1-q)+e*q
            V[j,i]=p
    i=np.arange(m*n).reshape(m,n); a,b,c,d=i[:-1,:-1].ravel(),i[:-1,1:].ravel(),i[1:,1:].ravel(),i[1:,:-1].ravel(); P=[V.reshape(-1,3)]; F=[np.vstack([np.c_[a,d,c],np.c_[a,c,b]])]; U=[tx.reshape(-1,2)]
    # moustache: two tapered locks
    for sd in (-1,1):
        K=18; M=10; pts=[]
        for k in range(K):
            t=k/(K-1); th=np.radians(3+38*t)*sd; ph=np.radians(-33.5-3*np.sin(t*np.pi)-20*t**2.2); dd=np.array([np.sin(th)*np.cos(ph),np.sin(ph),np.cos(th)*np.cos(ph)]); pts.append(CEN+dd*(look(R,(CEN+dd)[None])[0]+.05+.16*t**2))
        pts=np.array(pts); off=sum(len(x) for x in P); ring=[]
        for k in range(K):
            t=k/(K-1); g=pts[min(k+1,K-1)]-pts[max(k-1,0)]; g/=np.linalg.norm(g); u=np.cross(g,[0,0,1.]); u/=np.linalg.norm(u); w_=np.cross(g,u); rad=.085*np.sin(np.pi*min(.18+t*.82,1))**.7+.004
            for z in range(M): an=z/M*2*np.pi; ring.append(pts[k]+rad*(u*np.cos(an)+w_*np.sin(an)*.7)*(1+.10*np.cos(an*4)))
        ring=np.array(ring); ff=[[k*M+z,k*M+(z+1)%M,(k+1)*M+(z+1)%M] for k in range(K-1) for z in range(M)]+[[k*M+z,(k+1)*M+(z+1)%M,(k+1)*M+z] for k in range(K-1) for z in range(M)]; ff=np.array(ff)
        g=np.cross(ring[ff[:,1]]-ring[ff[:,0]],ring[ff[:,2]]-ring[ff[:,0]]); cen=ring.reshape(K,M,3).mean(1).repeat(M,0)
        if ((ring[ff[:,0]]-cen[ff[:,0]])*g).sum()<0: ff=ff[:,::-1]
        P.append(ring); F.append(ff+off); U.append(np.array([[z/M*.3,k/K] for k in range(K) for z in range(M)]))
    P,F,U=np.vstack(P),np.vstack(F),np.vstack(U); N_=normals(P,F)
    # outward check
    k=F[:len(a)*2]; g=np.cross(P[k[:,1]]-P[k[:,0]],P[k[:,2]]-P[k[:,0]]); 
    if (g[:,2]).sum()<0: F[:len(k)]=k[:,::-1]; N_=normals(P,F)
    t=rng.rand(8,512); t=cv2.resize(t.astype('f4'),(512,512),interpolation=cv2.INTER_CUBIC); t=cv2.GaussianBlur(t,(0,0),.8); t=.55+.55*(t-.5); t=np.clip(t,.2,.95)[...,None]*np.array([150,120,95])*1.25
    write('beard',P,N_,U,look(R,P),np.c_[np.zeros(len(P)),np.ones(len(P))],F,dict(med=[round(float(x)/255,4) for x in np.median(t.reshape(-1,3),0)]),t)
go()
