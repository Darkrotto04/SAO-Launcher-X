"""Reduce a character sculpture for make_costumes.py: costume_decimate.py <name> <source.glb> <turn in degrees> <faces> [weld distance]. Needs the package bpy."""
import bpy,sys,os,math
name,src,yaw,target=sys.argv[1],sys.argv[2],float(sys.argv[3]),int(sys.argv[4])
bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.ops.import_scene.gltf(filepath=src,merge_vertices=True)
ms=[o for o in bpy.data.objects if o.type=='MESH']
for o in ms:o.select_set(True)
o=ms[0]; bpy.context.view_layer.objects.active=o
if len(ms)>1: bpy.ops.object.join()
bpy.ops.object.parent_clear(type='CLEAR_KEEP_TRANSFORM'); 
o.rotation_mode='XYZ'; bpy.ops.object.transform_apply(location=True,rotation=True,scale=True)
n=len(o.data.polygons)
import mathutils
o.data.transform(mathutils.Matrix.Rotation(math.radians(yaw),4,'Z'))
zs=[v.co.z for v in o.data.vertices]; z0,z1=min(zs),max(zs)
o.data.transform(mathutils.Matrix.Scale(1/(z1-z0),4)@mathutils.Matrix.Translation((0,0,-z0)))
if len(sys.argv)>5:
  import bmesh
  bm=bmesh.new(); bm.from_mesh(o.data); a=len(bm.verts); bmesh.ops.remove_doubles(bm,verts=bm.verts,dist=float(sys.argv[5])); print('FACES weld',a,len(bm.verts)); bm.to_mesh(o.data); bm.free()
  n=len(o.data.polygons)
m=o.modifiers.new('d','DECIMATE'); m.ratio=min(1,target/n); m.use_collapse_triangulate=True
bpy.ops.object.modifier_apply(modifier='d')
print('FACES',n,len(o.data.polygons),[ (i.name,i.size[:]) for i in bpy.data.images])
for mt in bpy.data.materials:
  for nd in mt.node_tree.nodes:
    if nd.type=='TEX_IMAGE': print('TEX',nd.image.name,[l.to_node.name+':'+l.to_socket.name for l in mt.node_tree.links if l.from_node==nd])
bpy.ops.export_scene.gltf(filepath=f'{name}_d.glb',export_format='GLB')
