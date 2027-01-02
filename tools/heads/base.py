"""Radial map of a face: R(theta, phi), colour; canonical space. u = theta via asinh stretch, v = height angle."""
from splat import *; from frame import canon,REF,skinlike
CEN=np.array([0,.05,-.95]); N=1024; ST=4.
def ang2u(t): return .5+.5*np.arcsinh(ST*t/np.pi)/np.arcsinh(ST)
def u2ang(u): return np.sinh((u-.5)*2*np.arcsinh(ST))*np.pi/ST
PH0,PH1=-1.25,1.5708     # height angle at the bottom and top of the map
def v2ph(v): return PH1+(PH0-PH1)*v
def dirs(n=N):
    u=(np.arange(n)+.5)/n; T,Ph=np.meshgrid(u2ang(u),v2ph(u)); return np.stack([np.sin(T)*np.cos(Ph),np.sin(Ph),np.cos(T)*np.cos(Ph)],-1)
def tomap(p):
    q=p-CEN; r=np.linalg.norm(q,axis=1); t=np.arctan2(q[:,0],q[:,2]); ph=np.arcsin(q[:,1]/r); return ang2u(t)*N,(ph-PH1)/(PH0-PH1)*N,r
@nb.njit(cache=True)
def rast(X,Y,Z,A,F,n,zb,out):
    for t in range(len(F)):
        a,b,c=F[t]; x0,y0,x1,y1,x2,y2=X[a],Y[a],X[b],Y[b],X[c],Y[c]
        if max(abs(x1-x0),abs(x2-x0))>n/4: continue
        D=(x1-x0)*(y2-y0)-(x2-x0)*(y1-y0)
        if D==0: continue
        for y in range(max(0,int(min(y0,y1,y2)-.5)),min(n-1,int(max(y0,y1,y2)+.5))+1):
            for x in range(max(0,int(min(x0,x1,x2)-.5)),min(n-1,int(max(x0,x1,x2)+.5))+1):
                l1=((x+.5-x0)*(y2-y0)-(x2-x0)*(y+.5-y0))/D; l2=((x1-x0)*(y+.5-y0)-(x+.5-x0)*(y1-y0))/D; l0=1-l1-l2
                if l0<-.02 or l1<-.02 or l2<-.02: continue
                z=l0*Z[a]+l1*Z[b]+l2*Z[c]
                if z>zb[y,x]:
                    zb[y,x]=z
                    for k in range(A.shape[1]): out[y,x,k]=l0*A[a,k]+l1*A[b,k]+l2*A[c,k]
def maps(n,facesel=None):
    d=hires(n); z=np.load(f'/home/claude/hr/f_{n}.npz'); c=canon(n,d['v'],(z['o'],z['R'],float(z['s'])))
    X,Y,Z=tomap(c); f=d['f'].astype(np.int64)
    g=np.cross(c[f[:,1]]-c[f[:,0]],c[f[:,2]]-c[f[:,0]]); m=c[f].mean(1)-CEN; out=(g*m).sum(1)>0       # outward faces only
    f=f[out&d['head'][f].any(1)&(c[f].mean(1)[:,1]>-1.9)]
    if facesel is not None: f=f[facesel(c[f].mean(1),d['col'][f].mean(1))]
    zb=np.full((N,N),-1.); o=np.zeros((N,N,2)); rast(X,Y,Z,d['uv'].astype(float),f,N,zb,o)
    rgb=samp(d['tex'],o.reshape(-1,2)).reshape(N,N,3).astype(float); rgb[zb<0]=0
    return zb,rgb
if __name__=='__main__':
    L=sys.argv[1:] or list(LM); im=[]
    for n in L:
        r,c=maps(n); h=np.where(r>0,(np.clip(r,0.5,2.2)-.5)/1.7*255,0); im.append(np.hstack([c,np.repeat(h[...,None],3,2)])[::2,::2])
    im=[np.hstack(im[i:i+2]) for i in range(0,len(im)//2*2,2)]; Image.fromarray(np.vstack(im).astype('u1')).save('/tmp/b1.png')
