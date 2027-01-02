from common import *
import numba as nb
@nb.njit(cache=True)
def raster(P,C,F,W,out,zb):
    for t in range(len(F)):
        a,b,c=F[t]; x0,y0,x1,y1,x2,y2=P[a,0],P[a,1],P[b,0],P[b,1],P[c,0],P[c,1]
        A=(x1-x0)*(y2-y0)-(x2-x0)*(y1-y0)
        if A>=0: continue
        for y in range(max(0,int(min(y0,y1,y2))),min(W-1,int(max(y0,y1,y2))+1)+1):
            for x in range(max(0,int(min(x0,x1,x2))),min(W-1,int(max(x0,x1,x2))+1)+1):
                l1=((x-x0)*(y2-y0)-(x2-x0)*(y-y0))/A; l2=((x1-x0)*(y-y0)-(x-x0)*(y1-y0))/A; l0=1-l1-l2
                if l0<-.01 or l1<-.01 or l2<-.01: continue
                z=l0*P[a,2]+l1*P[b,2]+l2*P[c,2]
                if z>zb[y,x]:
                    zb[y,x]=z
                    for k in range(3): out[y,x,k]=l0*C[a,k]+l1*C[b,k]+l2*C[c,k]
def view(c,f,col,yaw=0,pitch=0,span=3.2,cy=.2,W=420,shade=True):
    a,p=np.radians(yaw),np.radians(pitch)
    R=np.array([[np.cos(a),0,-np.sin(a)],[0,1,0],[np.sin(a),0,np.cos(a)]]); q=(c-[0,cy,-.8])@R.T
    R=np.array([[1,0,0],[0,np.cos(p),-np.sin(p)],[0,np.sin(p),np.cos(p)]]); q=q@R.T
    P=np.stack([W/2+q[:,0]/span*W,W/2-q[:,1]/span*W,q[:,2]],1)
    C=np.array(col,float)
    if shade:
        g=np.cross(q[f[:,1]]-q[f[:,0]],q[f[:,2]]-q[f[:,0]]); N=np.zeros_like(q)
        for k in range(3): np.add.at(N,f[:,k],g)
        N/=np.linalg.norm(N,axis=1,keepdims=True)+1e-12; C=C*(.45+.6*np.clip(N@np.array([.35,.5,.79]),0,1))[:,None]
    o=np.full((W,W,3),60.); z=np.full((W,W),-1e9); raster(P,C,f.astype(np.int64),W,o,z); return np.clip(o,0,255).astype('u1')
