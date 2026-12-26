"""Run blender -b -t 4 -P native/tools/showroom.py -- source.glb output-directory.
Bake the original full-density geometry before the mobile mesh simplification."""
import bpy, sys, math
from mathutils import Vector
from pathlib import Path
src, target = sys.argv[sys.argv.index('--')+1:][:2]
sys.argv=['convert.py',src]
exec(Path(__file__).with_name("convert.py").read_text().split('def pack(')[0])
bpy.ops.wm.read_factory_settings(use_empty=True)
sc=bpy.context.scene
sc.render.engine='CYCLES'
sc.cycles.samples=20
sc.cycles.max_bounces=2
sc.cycles.use_denoising=False
sc.render.film_transparent=True
sc.render.image_settings.file_format='PNG'
sc.render.image_settings.color_mode='RGBA'
sc.render.resolution_percentage=100
sc.view_settings.view_transform='AgX'
sc.view_settings.look='AgX - Medium High Contrast'
sc.world=bpy.data.worlds.new('Studio')
sc.world.color=(.32,.34,.39)
def surface(i,hexcode,metal,rough):
    m=bpy.data.materials.new(str(i))
    m.use_nodes=True
    p=m.node_tree.nodes.get('Principled BSDF').inputs
    p['Base Color'].default_value=tuple((int(hexcode[k:k+2],16)/255)**2.2 for k in (0,2,4))+(1,)
    p['Metallic'].default_value=metal
    p['Roughness'].default_value=rough
    return m
materials=[surface(i,*info) for i,info in enumerate([
('22232a',0,.64),('a7acb4',.72,.34),('275893',.51,.38),('aa1219',.22,.31),
('161820',0,.56),('10131a',.19,.38),('dddddd',.29,.3),('a11118',.28,.32),
('c3c6c9',.8,.22),('485369',.5,.28),('141821',.38,.33),('141821',.5,.25),('171e27',.53,.28)])]
groups={}
for key,arr in parts.items():
    if key=='lenses':continue
    for p,n,t,c in arr:
        if not len(t):continue
        pos=p/[-248,260,-257]
        mesh=bpy.data.meshes.new(key)
        mesh.from_pydata(pos.tolist(),[],t.tolist())
        mesh.materials.append(materials[c])
        mesh.polygons.foreach_set('use_smooth',np.ones(len(t),dtype=bool))
        mesh.normals_split_custom_set_from_vertices((n*[-1,1,-1]).tolist())
        for tx,side in ([(x,s) for x in (-1.317,1.104) for s in (-1,1)] if key=='wheel' else [(0,0)]):
            obj=bpy.data.objects.new(key,mesh)
            if side:
                obj.scale=(1.065,1.065,-side)
                obj.location=(tx,.293,.697*side)
            sc.collection.objects.link(obj)
            groups.setdefault(key,[]).append(obj)
def aim(obj,location):
    obj.location=location
    obj.rotation_euler=(Vector((0,.69,0))-Vector(location)).to_track_quat('-Z','Y').to_euler()
for loc,power,w,h in [((4,5,-2),410,5,3),((-2,4,4),175,5,1.8),((-4,2,-3),105,5,3),((4,.7,3),90,3,2)]:
    data=bpy.data.lights.new('Softbox','AREA')
    data.energy=power
    data.shape='RECTANGLE'
    data.size=w
    data.size_y=h
    obj=bpy.data.objects.new('Light',data)
    sc.collection.objects.link(obj)
    aim(obj,loc)
cam=bpy.data.cameras.new('Studio')
cam.type='ORTHO'
cam.ortho_scale=4.16
sc.camera=bpy.data.objects.new('Camera',cam)
sc.collection.objects.link(sc.camera)
for profile in ['C1','107','Aygo']:
    for doors in ['five','three']:
        for group,objects in groups.items():
            for o in objects:o.hide_render=group not in ('base','wheel',doors,profile)
        for flip in [False,True]:
            out=Path(target)/(profile+doors+('Floor' if flip else '')+'.png')
            if out.exists():continue
            yaw=.81
            pitch=.335*(-1 if flip else 1)
            aim(sc.camera,(math.sin(yaw)*math.cos(pitch)*10,.69+math.sin(pitch)*10,math.cos(yaw)*math.cos(pitch)*10))
            # Camera roll keeps the model's Y axis vertical.
            sc.camera.rotation_euler.rotate_axis('Z',math.atan2(-sc.camera.rotation_euler.to_matrix()[1][0],sc.camera.rotation_euler.to_matrix()[1][1]))
            sc.render.resolution_x=624 if flip else 1248
            sc.render.resolution_y=384 if flip else 768
            sc.render.filepath=str(out)
            sc.cycles.samples=6 if flip else 20
            bpy.ops.render.render(write_still=True)
