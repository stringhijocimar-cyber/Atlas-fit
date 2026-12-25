import bpy, numpy as np, math
from mathutils import Vector, Matrix
from pathlib import Path
import zlib, tempfile
p=Path(__file__).resolve().parents[1]/'app/src/main/assets/anatomy'
output=Path(tempfile.mkdtemp(prefix='stronghi-gait-'))
lines=zlib.decompress((p/'athlete.mesh.deflate').read_bytes(),-15).decode().splitlines()
_,N,F=lines[0].split();N=int(N);F=int(F)
J=np.array([[float(v) for v in x.split()] for x in lines[1:13]])
W=np.array([[float(v) for v in x.split()] for x in lines[13:15]])
rows=np.array([[float(t) for t in x.split()] for x in lines[15:15+N]])
P=rows[:,:3]; normals=rows[:,3:6]; bones=rows[:,6:10].astype(int); weights=rows[:,10:14]; UV=rows[:,14:16]
faces=[tuple(map(int,x.split())) for x in lines[15+N:15+N+F]]
def unit(x): return x/max(np.linalg.norm(x),1e-9)
def rot(a,b):
    return np.array(Vector(a).rotation_difference(Vector(b)).to_matrix())
def rx(deg):
    a=math.radians(deg);c=math.cos(a);s=math.sin(a)
    return np.array([[1,0,0],[0,c,-s],[0,s,c]])
def ry(deg):
    a=math.radians(deg);c=math.cos(a);s=math.sin(a)
    return np.array([[c,0,s],[0,1,0],[-s,0,c]])
def around(rest,target,r):
    m=np.eye(4);m[:3,:3]=r;m[:3,3]=target-r@rest;return m
def pt(m,v): return m[:3,:3]@v+m[:3,3]
def ik(start,end,l1,l2):
    a=unit(end-start);d=np.clip(np.linalg.norm(end-start),abs(l1-l2)+.0001,l1+l2-.0001)
    along=(l1*l1-l2*l2+d*d)/(2*d);side=math.sqrt(max(0,l1*l1-along*along))
    bias=np.array([0.,0.,1.]);perp=unit(bias-a*np.dot(a,bias))
    return start+a*along+perp*side
def smooth(x):
    t=np.clip(x,0,1);return t*t*(3-2*t)
def gait(t,i):
    ph=(t+.5*i)%1
    if ph<.6:return .23-.46*ph/.6,0,-11*(1-smooth(ph/.12))+18*smooth((ph-.44)/.16)
    u=(ph-.6)/.4;u2=u*u;u3=u2*u;tan=-.46/.6*.4
    z=(2*u3-3*u2+1)*-.23+(u3-2*u2+u)*tan+(-2*u3+3*u2)*.23+(u3-u2)*tan
    return z,.105*math.sin(math.pi*u)**2,18-29*smooth(u)
def pose(t):
    m=np.repeat(np.eye(4)[None,:,:],12,axis=0);pel=(J[6]+J[9])*.5
    root=pel+np.array([.013*math.sin(2*math.pi*t),.094-.062-.009*math.cos(4*math.pi*t),0])
    torso=ry(5*math.cos(2*math.pi*t))@rx(3)
    m[0]=around(pel,root,ry(-3*math.cos(2*math.pi*t)));m[1]=around(pel,root,torso)
    for i in range(2):
        sign=1 if i==0 else -1;u=2+2*i;l=u+1
        sh=pt(m[1],J[u]);upper=J[l]-J[u];lower=W[i]-J[l];ph=(t+.5*i)%1
        a=math.radians(-22*math.cos(2*math.pi*ph));fore=a+math.radians(18+10*(1+math.sin(2*math.pi*ph))*.5)
        elbow=sh+torso@unit(np.array([sign*.07,-math.cos(a),math.sin(a)]))*np.linalg.norm(upper)
        wrist=elbow+torso@unit(np.array([-sign*.045,-math.cos(fore),math.sin(fore)]))*np.linalg.norm(lower)
        m[u]=around(J[u],sh,rot(upper,elbow-sh));m[l]=around(J[l],elbow,rot(lower,wrist-elbow))
        thigh=6+3*i;shin=thigh+1;foot=thigh+2;ank=J[foot]
        z,h,pitch=gait(t,i);frot=rx(pitch)
        mask=(P[:,1]<=ank[1]+.035)&((weights*(bones==foot)).sum(1)>.7)
        points=(P[mask]-ank)@frot.T
        low=points[:,1].min() if len(points) else -.072
        target=np.array([sign*.135,.094+h-low,ank[2]+z]);hip=pt(m[0],J[thigh])
        a=J[shin]-J[thigh];b=J[foot]-J[shin];l1=np.linalg.norm(a);l2=np.linalg.norm(b)
        d=target-hip;reach=hip+unit(d)*np.clip(np.linalg.norm(d),abs(l1-l2)+.001,l1+l2-.0005)
        knee=ik(hip,reach,l1,l2)
        m[thigh]=around(J[thigh],hip,rot(a,knee-hip));m[shin]=around(J[shin],knee,rot(b,reach-knee));m[foot]=around(ank,reach,frot)
    return m
def deform(t):
    m=pose(t);h=np.c_[P,np.ones(N)];position=np.zeros((N,3));norm=np.zeros((N,3))
    for k in range(4):
        b=bones[:,k];position+=weights[:,k,None]*np.einsum('nij,nj->ni',m[b,:3,:],h)
        norm+=weights[:,k,None]*np.einsum('nij,nj->ni',m[b,:3,:3],normals)
    norm/=np.maximum(np.linalg.norm(norm,axis=1)[:,None],1e-7)
    return position[:,[0,2,1]]*np.array([1,-1,1]),norm[:,[0,2,1]]*np.array([1,-1,1])
bpy.ops.object.select_all(action='SELECT');bpy.ops.object.delete(use_global=False)
scene=bpy.context.scene
scene.render.engine='CYCLES';scene.cycles.samples=48;scene.cycles.use_denoising=False
scene.render.resolution_x=480;scene.render.resolution_y=480;scene.render.resolution_percentage=100
scene.render.image_settings.file_format='PNG';scene.render.film_transparent=False
scene.world.color=(.012,.018,.027)
scene.view_settings.view_transform='AgX'
def mat(name,color,rough=.5,metal=0):
    m=bpy.data.materials.new(name);m.use_nodes=True;b=m.node_tree.nodes.get('Principled BSDF');b.inputs['Base Color'].default_value=(*color,1);b.inputs['Roughness'].default_value=rough;b.inputs['Metallic'].default_value=metal;return m
floor=mat('Stage',(0.025,.045,.07),.65)
dark=mat('Matte charcoal',(.045,.055,.068),.54)
metal=mat('Graphite metal',(.19,.23,.28),.28,.6)
rubber=mat('Treadmill belt',(.015,.020,.026),.9)
screen=mat('Screen',(.10,.29,.24),.25)
def box(name,center,size,material,bevel=.02):
    bpy.ops.mesh.primitive_cube_add(size=1,location=(center[0],-center[2],center[1]));o=bpy.context.object;o.name=name;o.dimensions=(size[0],size[2],size[1]);bpy.ops.object.transform_apply(location=False,rotation=False,scale=True)
    if bevel>0:
        b=o.modifiers.new('Rounded edge','BEVEL');b.width=bevel;b.segments=3
        o.modifiers.new('Weighted normals','WEIGHTED_NORMAL')
    o.data.materials.append(material);return o
def rod(name,a,b,r,material):
    a=Vector((a[0],-a[2],a[1]));b=Vector((b[0],-b[2],b[1]));d=b-a
    bpy.ops.mesh.primitive_cylinder_add(vertices=24,radius=r,depth=d.length,location=(a+b)/2)
    o=bpy.context.object;o.name=name;o.rotation_euler=d.to_track_quat('Z','Y').to_euler();o.data.materials.append(material)
    for f in o.data.polygons:f.use_smooth=True
box('Stage',(0,-.045,0),(200,.08,200),floor,.01)
box('Machine frame',(0,.045,.04),(.88,.09,1.76),metal,.03)
box('Belt',(0,.085,.04),(.69,.018,1.49),rubber,.008)
for s in [-1,1]:
    box('Rail',(s*.386,.084,.04),(.10,.03,1.65),metal,.01)
    rod('Column',(s*.39,.11,.77),(s*.37,1.16,.63),.045,metal)
    rod('Handle',(s*.37,1.16,.63),(s*.37,1.07,.28),.026,dark)
box('Motor housing',(0,.12,.76),(.74,.10,.24),dark,.035)
panel=box('Console',(0,1.23,.60),(.66,.06,.30),dark,.02);panel.rotation_euler.x=math.radians(35)
scr=box('Display',(0,1.261,.586),(.34,.008,.15),screen,.005);scr.rotation_euler.x=math.radians(35)
skin=mat('Anatomical matte',(.5,.51,.55),.52,.0);n=skin.node_tree.nodes;l=skin.node_tree.links;bs=n.get('Principled BSDF')
tex=n.new('ShaderNodeTexImage');tex.image=bpy.data.images.load(str(p/'athlete-skin.webp'))
bw=n.new('ShaderNodeRGBToBW');l.new(tex.outputs['Color'],bw.inputs[0])
ramp=n.new('ShaderNodeMapRange');ramp.inputs['From Min'].default_value=.12;ramp.inputs['From Max'].default_value=.78;ramp.inputs['To Min'].default_value=.32;ramp.inputs['To Max'].default_value=1.0;l.new(bw.outputs[0],ramp.inputs['Value'])
attr=n.new('ShaderNodeVertexColor');attr.layer_name='anatomy'
mix=n.new('ShaderNodeMixRGB');mix.blend_type='MULTIPLY';mix.inputs[0].default_value=.8;l.new(attr.outputs['Color'],mix.inputs[1]);l.new(ramp.outputs['Result'],mix.inputs[2]);l.new(mix.outputs[0],bs.inputs['Base Color'])
normal=n.new('ShaderNodeTexImage');normal.image=bpy.data.images.load(str(p/'athlete-normal.webp'));normal.image.colorspace_settings.name='Non-Color'
nm=n.new('ShaderNodeNormalMap');nm.inputs['Strength'].default_value=.48;l.new(normal.outputs['Color'],nm.inputs['Color']);l.new(nm.outputs['Normal'],bs.inputs['Normal'])
V,Nrm=deform(0); mesh=bpy.data.meshes.new('Recovered athlete');mesh.from_pydata(V.tolist(),[],faces);mesh.update();obj=bpy.data.objects.new('Athlete',mesh);scene.collection.objects.link(obj);mesh.materials.append(skin)
uv=mesh.uv_layers.new(name='UVMap');
for loop in mesh.loops:uv.data[loop.index].uv=UV[loop.vertex_index]
for poly in mesh.polygons:poly.use_smooth=True
colors=mesh.color_attributes.new(name='anatomy',type='FLOAT_COLOR',domain='POINT')
def sm(a,b,x):t=np.clip((x-a)/(b-a),0,1);return t*t*(3-2*t)
x=np.abs(P[:,0]);y=P[:,1];z=P[:,2]
leg=sm(.075,.12,x)*(1-sm(.25,.30,x))
q=leg*sm(.48,.55,y)*(1-sm(.75,.83,y))*sm(.01,.075,z)
ca=leg*sm(.13,.20,y)*(1-sm(.39,.47,y))*(1-sm(-.015,.05,z))
hi=np.maximum(q,ca)[:,None]
rgb=np.array([.49,.52,.56])*(1-hi)+np.array([.12,.58,.32])*hi
shorts=sm(.728,.742,y)*(1-sm(.995,1.008,y))*(x<.32)
shoes=1-sm(.078,.088,y)
cloth=np.maximum(shorts,shoes)[:,None];rgb=rgb*(1-cloth)+np.array([.075,.09,.11])*cloth
for i in range(len(rgb)):colors.data[i].color=(*rgb[i],1)
def look(o,target):o.rotation_euler=(Vector(target)-o.location).to_track_quat('-Z','Y').to_euler()
def area(name,loc,energy,size,color):
    d=bpy.data.lights.new(name,'AREA');d.energy=energy;d.shape='DISK';d.size=size;d.color=color;o=bpy.data.objects.new(name,d);scene.collection.objects.link(o);o.location=loc;look(o,(0,0,.9))
area('Key',(-3,-4,4),380,3,(.87,.93,1));area('Fill',(3,-2,2),150,2,(.62,.76,1));area('Rim',(1,3,3.8),550,2.5,(.7,.84,1))
bpy.ops.object.camera_add(location=(-3.9,-.30,1.52));cam=bpy.context.object;look(cam,(0,-.10,.92));cam.data.type='ORTHO';cam.data.ortho_scale=2.27;scene.camera=cam
for idx,t in enumerate([0,.25,.5,.75]):
    V,Nrm=deform(t)
    mesh.vertices.foreach_set('co',V.ravel());mesh.update()
    try:mesh.normals_split_custom_set_from_vertices(Nrm.tolist())
    except Exception:pass
    scene.render.filepath=str(output/f'walk_phase_{idx}.png')
    bpy.ops.render.render(write_still=True)

print('Rendered PNGs:',output)
