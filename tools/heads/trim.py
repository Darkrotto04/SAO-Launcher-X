"""After export.py: cut the wing tip that sticks to hair_paladin (far out at the height of the ears)."""
import gzip,json,numpy as np,sys
D='/home/claude/sao-launcher-x/godot/costumes/heads/hair_paladin'
j=json.load(open(D+'.json')); n,i=j['v'],j['i']; b=gzip.open(D+'.cos').read()
f=np.frombuffer(b,'<u4',i,len(b)-i*4).reshape(-1,3); p=np.frombuffer(b,'<f4',n*3).reshape(-1,3); uv=np.frombuffer(b,'<f4',n*2,n*24).reshape(-1,2)
c=p[f].mean(1); cut=(c[:,0]<-2.3)&(c[:,1]>-.45); print('cut',cut.sum())
f=f[~cut]; j['i']=int(f.size); raw=b[:n*(12+12+8)]; tail=b[:len(b)-i*4]
# the crown and the flower keep their own colours: also their golden and shaded parts
from scipy.spatial import cKDTree
col=np.frombuffer(tail,'u1',n*2,n*36).reshape(-1,2).copy()
seed=(col[:,1]<128)&((p[:,1]>.45)&(p[:,2]>-1.2)|(p[:,0]>.85)&(p[:,1]>-.35)&(p[:,2]>-1.7))
near=cKDTree(p[seed]).query(p)[0]<.13; zone=(p[:,1]>.45)&(p[:,2]>-1.2)|(p[:,0]>.85)&(p[:,1]>-.35)
print('crown',seed.sum(),(near&zone).sum(),[p[seed][:,k].min().round(2) for k in range(3)],[p[seed][:,k].max().round(2) for k in range(3)])
col[near&zone,1]=0; tail=tail[:n*36]+col.tobytes()
raw=tail+f.astype('<u4').tobytes(); j['size']=len(raw)
open(D+'.cos','wb').write(gzip.compress(raw,9,mtime=0)); json.dump(j,open(D+'.json','w'),separators=(',',':'))
