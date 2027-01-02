from common import *
def surf_z(v,x,y,r=.0025):
    k=np.hypot(v[:,0]-x,v[:,1]-y)<r
    if not k.any(): k=np.hypot(v[:,0]-x,v[:,1]-y)<r*2.5
    return v[k,2].max() if k.any() else np.nan
def frame(n,d=None):
    """origin (between the eyes, on the surface), rows = axes x (to the left eye), y up, z forward, scale = eye line to chin"""
    d=d or hires(n); v=d['v'][d['head']]; er,el,mo,ch=[np.array([a,b,surf_z(v,a,b)]) for a,b in LM[n]]
    if n in FIX: 
        yaw,roll=FIX[n]; mid=np.array([(er[0]+el[0])/2,(er[1]+el[1])/2,np.nanmax([er[2],el[2]])])
        y=np.radians(yaw); x=np.array([np.cos(y)*np.cos(np.radians(roll)),np.sin(np.radians(roll)),-np.sin(y)])
    else: x=el-er; mid=(er+el)/2
    x/=np.linalg.norm(x); up=mid-mo; up=np.array([up[0],abs(up[1]),0.]) if n in FLAT else up
    up=up-up@x*x; 
    # the mouth lies a little in front or behind: keep the face upright
    up/=np.linalg.norm(up); z=np.cross(x,up); s=np.linalg.norm((mid-ch)[:2])
    return mid,np.stack([x,up,z]),s
FIX=dict(rose=(-16,0),white=(-22,4),lancer=(-10,0),demon=(-8,0),bard=(-4,0))
FLAT={'rose','white','lancer','ronin','bard','demon','light','archer','mage','swordf','assassin','paladin','nun'}
def skinlike(col,ref,t=1.): return ((col[:,0]-ref[0])/26)**2+((col[:,1]-ref[1])/8)**2+((col[:,2]-ref[2])/9)**2<t
def refine(n,d,fr,ref):
    """turn the frame until the skin of the face is symmetric"""
    from scipy.optimize import minimize
    from scipy.spatial.transform import Rotation as Ro
    c=canon(n,d['v'],fr); k=d['head']&skinlike(d['col'],ref)&(np.abs(c[:,0])<.95)&(c[:,1]>-1.0)&(c[:,1]<.5)&(c[:,2]>-1.)
    p=c[k]; rng=np.random.RandomState(0); t=cKDTree(p); q0=p[rng.permutation(len(p))[:3000]]
    def cost(a):
        R=Ro.from_euler('yz',a[:2],degrees=True).as_matrix(); q=(q0@R.T); q[:,0]=-(q[:,0]-a[2])+a[2]; q=q@R
        e=t.query(q)[0]; e.sort(); return e[:int(len(e)*.55)].mean()
    best=min((minimize(cost,(y,0,x),method='Nelder-Mead',options=dict(xatol=.05,fatol=1e-5,initial_simplex=[(y,0,x),(y+6,0,x),(y,5,x),(y,0,x+.1)])) for y in (-12,0,12) for x in (0,)),key=lambda r:r.fun)
    a=best.x; R=Ro.from_euler('yz',a[:2],degrees=True).as_matrix(); o,B,s=fr
    B2=R@B; o2=o+s*a[2]*B2[0]
    return (o2,B2,s),a,best.fun
def canon(n,v,fr): o,R,s=fr; return (v-o)@R.T/s
REF=dict(rose=(80,11,15),archer=(81,18,14.4),mage=(80,6.2,7),swordf=(72,10,16),assassin=(86.9,11,13.5),paladin=(85.7,14,16),nun=(81,11.5,15),white=(82,7,8),lancer=(76,12,13),ronin=(80,11.6,17.8),bard=(77,12,24.7),demon=(81,10,14),light=(40,10,20))
if __name__=='__main__':
    for n in sys.argv[1:] or LM:
        d=hires(n); fr=frame(n,d); fr2,a,e=refine(n,d,fr,REF[n]); x=fr2[1][0]
        print(n,'geser',a.round(2),round(e,4),'O',fr2[0].round(4).tolist(),'yaw',np.degrees(np.arctan2(-x[2],x[0])).round(1),'roll',np.degrees(np.arcsin(x[1])).round(1),flush=True)
        np.savez(f'f_{n}.npz',o=fr2[0],R=fr2[1],s=fr2[2])
