import bpy,sys,math,json,mathutils,glob
name,src,yaw,target=sys.argv[1],sys.argv[2],float(sys.argv[3]),int(sys.argv[4])
bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.ops.import_scene.gltf(filepath=src,merge_vertices=True)
ms=[o for o in bpy.data.objects if o.type=='MESH']
for o in ms:o.select_set(True)
o=ms[0]; bpy.context.view_layer.objects.active=o
if len(ms)>1: bpy.ops.object.join()
bpy.ops.object.parent_clear(type='CLEAR_KEEP_TRANSFORM'); o.rotation_mode='XYZ'; bpy.ops.object.transform_apply(location=True,rotation=True,scale=True)
n=len(o.data.polygons); o.data.transform(mathutils.Matrix.Rotation(math.radians(yaw),4,'Z'))
zs=[v.co.z for v in o.data.vertices]; z0,z1=min(zs),max(zs)
o.data.transform(mathutils.Matrix.Scale(1/(z1-z0),4)@mathutils.Matrix.Translation((0,0,-z0)))
fr=json.load(open('/home/claude/hr/frames.json'))[name]; O,R,s=fr['o'],fr['r'],fr['s']
g=o.vertex_groups.new(name='face'); hi=[]
for v in o.data.vertices:
    p=(v.co.x-O[0],v.co.z-O[1],-v.co.y-O[2]); c=[sum(R[k*3+j]*p[j] for j in range(3))/s for k in range(3)]
    if abs(c[0])<.75 and -1.1<c[1]<.45 and -.7<c[2]<.5: hi.append(v.index)
g.add([v.index for v in o.data.vertices],1.0,'REPLACE'); g.add(hi,float(sys.argv[5]),'REPLACE')
m=o.modifiers.new('d','DECIMATE'); m.ratio=min(1,target/n); m.use_collapse_triangulate=True; m.vertex_group='face'; m.vertex_group_factor=float(sys.argv[6]); m.invert_vertex_group=sys.argv[7]=='1'
bpy.ops.object.modifier_apply(modifier='d')
def cn(p):
    p=(p.x-O[0],p.z-O[1],-p.y-O[2]); return [sum(R[k*3+j]*p[j] for j in range(3))/s for k in range(3)]
k=0
for p in o.data.polygons:
    c=cn(p.center); k+=abs(c[0])<.75 and -1.1<c[1]<.45 and -.7<c[2]<.5
print('FACES',name,n,len(o.data.polygons),'wajah',k)
o.vertex_groups.clear()
bpy.ops.export_scene.gltf(filepath=f'/home/claude/hr/dec/{name}_d.glb',export_format='GLB')
