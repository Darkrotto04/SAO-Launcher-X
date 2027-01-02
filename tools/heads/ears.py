from mkhair import *
# human ear from the archer (left side, x > 0), elf ear from the mage
def ear(n,sel,ref,side=1):
    d=hires(n); z=np.load(f'f_{n}.npz'); c=canon(n,d['v'],(z['o'],z['R'],float(z['s']))); p,q,inv,first=weld(c,d['f']); L=d['col'][first]
    p=p*[side,1,1]; k=sel(p,L)&d['head'][first]; f=q[k[q].all(1)]
    if side<0: f=f[:,::-1]
    m=len(p); _,co=connected_components(coo_matrix((np.ones(len(f)*2),(np.r_[f[:,0],f[:,1]],np.r_[f[:,1],f[:,2]])),shape=(m,m)),directed=False); big=np.bincount(co[f[:,0]]).argmax(); f=f[co[f[:,0]]==big]
    us,ni=np.unique(f,return_inverse=True); rgb=samp(d['tex'],d['uv'])[first][us].astype(float); return p[us],ni.reshape(-1,3),rgb,d['uv'][first][us]
if __name__=='__main__':
    T=np.load('base_archer.npz')['R']; rows=[]
    b=np.load('base_archer.npz'); bp,bf,uv=mesh(b['R']); bc=samp(b['C'],np.c_[uv[:,0],1-uv[:,1]])
    for n,sel,side in (('archer',lambda p,L:(p[:,0]>.70)&(np.abs(p[:,1]+.1)<.42)&(p[:,2]>-1.3)&(p[:,2]<-.62)&(L[:,1]>11),1),('mage',lambda p,L:(p[:,0]>.72)&(p[:,1]>-.45)&(p[:,1]<1.1)&(L[:,1]>9)&(p[:,2]>-1.6)&(p[:,2]<-.3),1),('mage',lambda p,L:(p[:,0]>.72)&(p[:,1]>-.45)&(p[:,1]<1.1)&(L[:,1]>9)&(p[:,2]>-1.6)&(p[:,2]<-.3),-1)):
        p,f,rgb,_=ear(n,sel,None,side); print(n,len(p),p.min(0).round(2),p.max(0).round(2))
        V=np.vstack([bp,p]); F=np.vstack([bf,f+len(bp)]); C=np.vstack([bc,rgb]); rows.append(np.hstack([view(V,F,C,y,W=420,span=3) for y in (0,40,90,130)]))
    Image.fromarray(np.vstack(rows)).save('/tmp/e1.png')
