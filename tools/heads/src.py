import trimesh,numpy as np,glob,sys
P='/home/claude/work/'
S={'archer':'ppl/x_seraphyne','mage':'ppl/x_lumipoppy','swordf':'ppl/x_stylized-female-warrior','assassin':'ppl/x_crimson-kunoichi','paladin':'ppl/x_angel-paladin','nun':'ppl/x_dark-nun',
'white':'new/x_white','lancer':'new/x_lancer','ronin':'new/x_ronin','bard':'new/x_bard','demon':'new/x_demon','light':'new/x_light','rose':'new/x_rose','vael':'ppl/x_vaelshira','kitsune':'ppl/x_shirayume'}
def load(n):
    f=[x for x in glob.glob(P+S[n]+'/source/*')]
    g=[x for x in f if x.endswith(('.glb','.gltf'))]
    return f,g
if __name__=='__main__':
    for n in S:
        f,g=load(n); 
        if not g: print(n,f); continue
        sc=trimesh.load(g[0],process=False); ms=list(sc.geometry.values()); T=sc.dump() if len(ms)>1 else None
        m=trimesh.util.concatenate([x.copy() for x in sc.dump()]) if len(ms)>1 else list(sc.dump())[0]
        v=m.vertices; line=[n,len(ms),len(m.faces),(v.max(0)-v.min(0)).round(3)]
        mt=ms[0].visual.material; line+=[getattr(mt.baseColorTexture,'size',None),getattr(mt.normalTexture,'size',None)]
        import os
        d=P+f'cos/{n}_d.glb'
        if os.path.exists(d):
            q=list(trimesh.load(d,process=False).geometry.values())[0].vertices; h=(v.max(0)-v.min(0))[1]; best=[]
            for y in (0,90,180,270):
                a=np.radians(y); R=np.array([[np.cos(a),0,np.sin(a)],[0,1,0],[-np.sin(a),0,np.cos(a)]]); w=(v@R.T); w=w/h; w[:,1]-=w[:,1].min()
                e=np.abs(np.r_[w.min(0),w.max(0)]-np.r_[q.min(0),q.max(0)]).max(); best.append((round(float(e),4),y))
            line.append(min(best))
        print(*line,flush=True)
