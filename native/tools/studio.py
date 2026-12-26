"""Run from native with blender -b -t 3 -P tools/studio.py -- /path/to/source.glb"""
import bpy as b, sys, os, math
from mathutils import Vector
from pathlib import Path
src=Path(__file__).with_name("convert.py").read_text().split("def pack(")[0]
sys.argv=[sys.argv[0],sys.argv[sys.argv.index('--')+1]]
scope={}
exec(src,scope)
np=scope['np']
b.ops.wm.read_factory_settings(use_empty=True)
sc=b.context.scene
sc.render.engine='CYCLES'
sc.cycles.samples=int(os.getenv("SAMPLES",112))
sc.cycles.use_denoising=False
sc.cycles.max_bounces=4
sc.cycles.adaptive_threshold=.035
sc.cycles.sample_clamp_indirect=2.0
sc.render.film_transparent=True
sc.render.resolution_x=960
sc.render.resolution_y=508
sc.render.image_settings.color_mode='RGBA'
sc.view_settings.view_transform='AgX'
sc.view_settings.look='AgX - Medium High Contrast'
sc.world=b.data.worlds.new("Softbox")
sc.world.color=(.20,.225,.26)
def material(rgb,metal,rough):
    m=b.data.materials.new('finish')
    m.use_nodes=True
    p=m.node_tree.nodes.get('Principled BSDF').inputs
    p['Base Color'].default_value=(*rgb,1)
    p['Metallic'].default_value=metal
    p['Roughness'].default_value=rough
    return m
rubber=material((.013,.014,.017),0,.62)
chrome=material((.62,.65,.69),.91,.2)
paint=material((.008,.105,.48),.72,.27)
paint.node_tree.nodes.get('Principled BSDF').inputs['Coat Weight'].default_value=.65
red=material((.54,.005,.008),.45,.16)
black=material((.008,.009,.012),0,.34)
glass=material((.012,.024,.044),.48,.13)
lens=material((.67,.75,.9),.04,.09)
lens.node_tree.nodes.get('Principled BSDF').inputs['Transmission Weight'].default_value=.94
materials=[rubber,chrome,paint,red,black,black,chrome,red,chrome,chrome,glass,glass,glass]
groups={}
for key,parts in scope['parts'].items():
    groups[key]=[]
    for idx in set(a[3] for a in parts):
        pts=[];faces=[];norms=[];start=0
        for p,n,t,c in parts:
            if c!=idx:continue
            pts.append(p[:,[0,2,1]]/[-248,257,260])
            norms.append(n[:,[0,2,1]]*[-1,1,1])
            faces.append(t+start);start+=len(p)
        mesh=b.data.meshes.new(key)
        mesh.from_pydata(np.vstack(pts).tolist(),[],np.vstack(faces).tolist())
        mesh.update()
        mesh.polygons.foreach_set('use_smooth',[True]*len(mesh.polygons))
        mesh.normals_split_custom_set_from_vertices(np.vstack(norms).tolist())
        mesh.materials.append(lens if key=='lenses' else materials[idx])
        def instance():
            ob=b.data.objects.new(key,mesh)
            sc.collection.objects.link(ob)
            groups[key].append(ob)
            return ob
        if key=='wheel':
            for x in (-1.317,1.104):
                for sign in (-1,1):
                    ob=instance()
                    ob.location=(x,.697*sign,.293)
                    ob.scale=(1.065,sign,1.065)
        else:instance()
def aim(ob,at=(0,0,.68)):
    ob.rotation_euler=(Vector(at)-ob.location).to_track_quat('-Z','Y').to_euler()
b.ops.object.camera_add(location=(5.45,-8.22,2.28))
cam=sc.camera=b.context.object
cam.data.lens=88
aim(cam)
for pos,size,h,power,col in [((0,-1,5),6,1.0,265,(1,1,1)),((-3,2,3),5,1.6,630,(.75,.87,1)),((4,1,2.4),3,1.6,240,(1,.94,.87)),((0,-5,2.6),6,.27,112,(.85,.94,1)),((-4,-1,1.7),1,3,155,(1,1,1))]:
    b.ops.object.light_add(type='AREA',location=pos)
    ob=b.context.object; aim(ob)
    ob.data.shape='RECTANGLE';ob.data.size=size;ob.data.size_y=h
    ob.data.energy=power;ob.data.color=col
b.ops.mesh.primitive_plane_add(size=150)
floor=b.context.object
floor.data.materials.append(material((.042,.05,.06),.15,.42))
floor.visible_camera=False
for model in ['C1','Aygo','107']:
    for doors in ['five','three']:
        for group,objects in groups.items():
            for ob in objects: ob.hide_render=group not in ('base','wheel','lenses',model,doors)
        sc.render.filepath=str(Path('app/src/main/assets',model+doors+'.png').resolve())
        b.ops.render.render(write_still=True)
        if os.getenv('PREVIEW'):sys.exit()
