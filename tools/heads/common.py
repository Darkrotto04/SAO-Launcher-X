import numpy as np,trimesh,os,sys
from PIL import Image
from scipy.spatial import cKDTree
from scipy.sparse import coo_matrix,diags
sys.path.insert(0,'/home/claude/sao-launcher-x/tools')
from src import S,P,load
YAW=dict(archer=0,mage=0,swordf=270,light=0,vael=0,kitsune=0)
# landmarks seen from the front: right eye (x<0), left eye, mouth, chin (x, y)
LM=dict(rose=((-.072,.910),(-.031,.912),(-.046,.874),(-.042,.860)),archer=((-.013,.910),(.018,.910),(.002,.881),(.002,.866)),mage=((-.023,.846),(.021,.845),(-.003,.814),(-.003,.795)),
swordf=((-.143,.913),(-.098,.911),(-.12,.875),(-.119,.852)),assassin=((-.053,.883),(-.012,.882),(-.032,.846),(-.033,.829)),
paladin=((-.023,.890),(.019,.902),(.003,.865),(.006,.847)),nun=((-.029,.906),(.018,.906),(-.004,.877),(-.005,.856)),
white=((-.045,.921),(-.019,.926),(-.034,.893),(-.031,.875)),lancer=((-.006,.908),(.023,.911),(.012,.878),(.012,.860)),
ronin=((-.014,.910),(.016,.912),(.010,.877),(.010,.856)),bard=((-.010,.895),(.026,.901),(.010,.868),(.014,.847)),
demon=((-.036,.892),(-.008,.894),(-.024,.873),(-.022,.857)),light=((-.018,.893),(.016,.893),(0,.867),(0,.845)))
def lab(rgb):
    c=np.where(rgb>.04045,((rgb+.055)/1.055)**2.4,rgb/12.92)
    x=c@np.array([[.4124,.2126,.0193],[.3576,.7152,.1192],[.1805,.0722,.9505]])/np.array([.9505,1,1.089])
    f=np.where(x>.008856,np.cbrt(x),7.787*x+16/116)
    return np.stack([116*f[:,1]-16,500*(f[:,0]-f[:,1]),200*(f[:,1]-f[:,2])],1)
def samp(px,uv):
    h,w=px.shape[:2]
    return px[np.clip(((1-uv[:,1]%1)*h).astype(int),0,h-1),np.clip((uv[:,0]%1*w).astype(int),0,w-1)]
def hires(n):
    """{v,f,uv,tex(float rgb),col(lab per welded vertex),head(bool)} of the head and everything that hangs from it"""
    c=f'/home/claude/hr/c_{n}.npz'
    if os.path.exists(c):
        d=dict(np.load(c)); return d
    _,g=load(n); sc=trimesh.load(g[0],process=False); m=list(sc.dump())[0]
    v=np.array(m.vertices); y=np.radians(YAW.get(n,270)); R=np.array([[np.cos(y),0,np.sin(y)],[0,1,0],[-np.sin(y),0,np.cos(y)]]); v=v@R.T
    v/=(v.max(0)-v.min(0))[1]; v[:,1]-=v[:,1].min(); f=np.array(m.faces); uv=np.array(m.visual.uv)
    tex=np.asarray(m.visual.material.baseColorTexture.convert('RGB')); nt=m.visual.material.normalTexture; orm=m.visual.material.metallicRoughnessTexture
    d=(f'/home/claude/hr/dec/{n}_part.glb' if n=='rose' else P+f'cos/{n}_part.glb')
    if os.path.exists(d):
        q=list(trimesh.load(d,process=False).geometry.values())[0]; hd=q.visual.vertex_colors[:,0]>200; hd&=q.visual.vertex_colors[:,1]<100
        di,ix=cKDTree(q.vertices).query(v,workers=-1); head=hd[ix]
    else: head=np.ones(len(v),bool)
    top=LM[n][3][1] if n in LM else .7
    keep=head|(v[:,1]>top-.07)
    fk=f[keep[f].all(1)]; us,ni=np.unique(fk,return_inverse=True); v,uv,head=v[us],uv[us],head[us]; f=ni.reshape(-1,3)
    d=dict(v=v,f=f,uv=uv,head=head,tex=tex,col=lab(samp(tex/255.,uv)))
    if nt is not None: d['nt']=np.asarray(nt.convert('RGB'))
    if orm is not None: d['orm']=np.asarray(orm.convert('RGB'))
    np.savez(c,**d); return d
def weld(v,f):
    _,first,inv=np.unique(np.round(v*1e6).astype(int),axis=0,return_index=True,return_inverse=True); inv=inv.ravel(); return v[first],inv[f],inv,first
def edges(q):
    e=np.unique(np.sort(np.vstack([q[:,[0,1]],q[:,[1,2]],q[:,[2,0]]]),1),axis=0); return e[e[:,0]!=e[:,1]]
