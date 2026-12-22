"""Build a conservative, rig-compatible sculpt and garment meshes from ATHLETE (CC0)."""
from pathlib import Path
import numpy as np, zlib, math, sys
src=Path(sys.argv[1]);dest=Path(sys.argv[2])
raw=zlib.decompress(src.read_bytes(),-15).decode() if src.suffix=='.deflate' else src.read_text()
lines=raw.splitlines();_,n,f=lines[0].split(); n=int(n);f=int(f)
j=np.array([[float(v) for v in s.split()] for s in lines[1:13]])
w=np.array([[float(v) for v in s.split()] for s in lines[13:15]])
rows=np.array([[float(v) for v in s.split()] for s in lines[15:15+n]])
faces=np.array([[int(v) for v in s.split()] for s in lines[15+n:15+n+f]],dtype=np.int32)
P=rows[:,:3].copy();N=rows[:,3:6].copy();weight=rows[:,10:14];bones=rows[:,6:10].astype(int)
def sm(a,b,x):
 t=np.clip((x-a)/(b-a),0,1);return t*t*(3-2*t)
def g(x,c,r):return np.exp(-((x-c)/r)**2)
def bone_weight(i):return (weight*(bones==i)).sum(1)
x=np.abs(P[:,0]);y=P[:,1];z=P[:,2];front=sm(.018,.084,z)
trunk=np.clip(bone_weight(0)+bone_weight(1),0,1)
# Preserve landmark lengths; concentrate changes on soft-tissue surfaces.
Q=P.copy()
# V taper: back and chest expand, waist slightly tapered.
Q[:,0]*=1+trunk*(.10*g(y,1.28,.115)*sm(.07,.18,x)-.047*g(y,1.04,.115))
# Sculpt pectorals and separate the sternum/under-pectoral line.
pec=trunk*front*g(x,.118,.083)*g(y,1.343,.066)
Q[:,2]+=.034*pec
Q[:,2]-=.010*trunk*front*g(x,.018,.022)*g(y,1.335,.085)
Q[:,2]-=.008*trunk*front*g(y,1.269,.019)*g(x,.12,.10)
# Reduce abdominal convexity, sculpt three pairs of abdominal blocks.
abd=trunk*front*g(x,.07,.105)*g(y,1.115,.124)
Q[:,2]-=.023*abd
for yc,amp in [(1.215,.016),(1.155,.020),(1.093,.018),(1.035,.010)]:
 Q[:,2]+=amp*trunk*front*g(x,.047,.038)*g(y,yc,.034)
Q[:,2]-=.008*trunk*front*g(x,0,.017)*g(y,1.13,.137)
# Oblique / serratus form along the rib cage.
Q[:,2]+=.009*trunk*front*g(x,.107,.028)*g(y,1.16,.09)
Q[:,2]-=.014*trunk*sm(.03,.085,-z)*g(x,.110,.07)*g(y,1.28,.13)
# Local arm, thigh, and calf volume, weighted away from joints.
def bulge(index,a,b,scale,center,sigma):
 global Q
 axis=b-a; u=np.sum((P-a)*axis,axis=1)/np.dot(axis,axis)
 origin=a+u[:,None]*axis;radial=P-origin
 mask=bone_weight(index)*g(u,center,sigma)*sm(-.15,.10,u)*(1-sm(.83,1.10,u))
 Q+=radial*(scale*mask)[:,None]
for side in range(2):
 u=2+2*side;l=u+1;t=6+3*side;s=t+1
 bulge(u,j[u],j[l],.23,.42,.31)
 bulge(l,j[l],w[side],.13,.36,.30)
 bulge(t,j[t],j[s],.16,.46,.34)
 bulge(s,j[s],j[s+1],.18,.42,.27)
# Deltoid contour (smooth, preserve shoulder joint).
for side in range(2):
 sign=1 if side==0 else -1;u=2+side*2
 mask=bone_weight(u)*g(x,.215,.073)*g(y,1.385,.072)
 Q[:,0]+=sign*.014*mask
 Q[:,2]+=.011*mask*front
# Regenerate normals including UV seam duplicates by area-weighted smoothing.
def normals(points,fs,old=None):
 a=points[fs[:,0]];b=points[fs[:,1]];c=points[fs[:,2]]
 cross=np.cross(b-a,c-a);acc=np.zeros_like(points)
 for k in range(3):np.add.at(acc,fs[:,k],cross)
 # Merge coincident UV seam vertices; normal estimates remain consistent across seam.
 _,idx=np.unique(np.round(points,5),axis=0,return_inverse=True)
 merged=np.zeros((idx.max()+1,3));np.add.at(merged,idx,acc);acc=merged[idx]
 m=np.linalg.norm(acc,axis=1);bad=m<1e-9
 acc/=np.maximum(m[:,None],1e-9)
 if old is not None:
  dot=(acc*old).sum(1);acc[dot<0]*=-1;acc[bad]=old[bad]
 return acc
NR=normals(Q,faces,N)
body=rows.copy();body[:,:3]=Q;body[:,3:6]=NR
body=np.c_[body,np.zeros(n)]
pieces=[body];polys=[faces];base=n
def shell(mask,offset,tag,wrinkles=False):
 global base
 # All three vertices included, material seams are separate geometry.
 f=faces[mask[faces].all(1)]
 if not len(f):return
 ids,inv=np.unique(f.ravel(),return_inverse=True)
 sub=body[ids].copy();amount=np.full(len(ids),offset)
 if wrinkles:
  q=Q[ids];amount+=.0022*np.sin(q[:,1]*112+q[:,2]*52)*g(q[:,1],.82,.12)
 sub[:,:3]+=NR[ids]*amount[:,None];sub[:,16]=tag
 pieces.append(sub);polys.append(inv.reshape(-1,3)+base);base+=len(ids)
# Shorts with true continuous cut edges (triangle clipping; no jagged triangle-mask hems).
def clipped_band(low,high,offset,tag):
 global base
 verts=[];tris=[]
 def interp(a,b,t):
  r=a+(b-a)*t
  mix={}
  for row,k in [(a,1-t),(b,t)]:
   for bone,wgt in zip(row[6:10],row[10:14]):
    mix[int(bone)]=mix.get(int(bone),0)+k*wgt
  best=sorted(mix.items(),key=lambda kv:-kv[1])[:4]
  r[6:14]=0
  for i,(bone,wgt) in enumerate(best):r[6+i]=bone;r[10+i]=wgt/max(sum(w for _,w in best),1e-8)
  return r
 def clip(poly,value,keep):
  ret=[]
  for a,b in zip(poly,poly[1:]+poly[:1]):
   ka,kb=keep(a[1]),keep(b[1])
   if ka:ret.append(a)
   if ka!=kb:ret.append(interp(a,b,(value-a[1])/(b[1]-a[1])))
  return ret
 for f in faces:
  if not ((x[f]<.365).all() and y[f].max()>=low and y[f].min()<=high):continue
  poly=clip([body[i].copy() for i in f],low,lambda v:v>=low)
  if poly:poly=clip(poly,high,lambda v:v<=high)
  if len(poly)<3:continue
  k=len(verts)
  for r in poly:
   nrm=r[3:6]/max(np.linalg.norm(r[3:6]),1e-8)
   r[:3]+=offset*nrm
   r[3:6]=nrm;r[16]=tag;verts.append(r)
  for i in range(1,len(poly)-1):tris.append([k,k+i,k+i+1])
 if verts:
  a=np.array(verts);f=np.array(tris,dtype=np.int32)
  # Weld exact duplicates; preserve UV/weight splits.
  a,idx=np.unique(np.round(a,5),axis=0,return_inverse=True)
  pieces.append(a);polys.append(idx[f]+base);base+=len(a)
clipped_band(.655,1.025,.007,1)
clipped_band(.990,1.025,.011,5)
# Short dark hair cap following original head and texture coordinates; model geometry rather than a gray scalp.
hair=(y>1.615+.060*sm(.025,.145,z))&(y>1.59)&(x<.12)
shell(hair,.004,4)
def append_loft(rings,tag,bone):
 global base
 vertices=[];fs=[];K=24
 for xc,zc,half,ymn,ymx in rings:
  for i in range(K):
   a=2*np.pi*i/K
   # Squarer outsole contour and gently rounded toe box.
   cx=np.cos(a);sy=np.sin(a)
   px=xc+half*cx
   py=(ymn+ymx)/2+(ymx-ymn)/2*(np.sign(sy)*abs(sy)**(.62 if tag==3 else .80))
   vertices.append([px,py,zc])
 for k in range(len(rings)-1):
  for i in range(K):
   a=k*K+i;b=k*K+(i+1)%K;c=(k+1)*K+(i+1)%K;d=(k+1)*K+i
   fs += [[a,b,c],[a,c,d]]
 for k in [0,len(rings)-1]:
  center=len(vertices);vertices.append(np.mean(np.array(vertices[k*K:(k+1)*K]),axis=0).tolist())
  for i in range(K):
   a=k*K+i;b=k*K+(i+1)%K
   fs.append([center,b,a] if k==0 else [center,a,b])
 v=np.array(vertices);f=np.array(fs,dtype=np.int32);no=normals(v,f)
 # Ensure outward normals.
 ctr=np.mean(v,axis=0);flip=(no*(v-ctr)).sum(1)<0;no[flip]*=-1
 r=np.zeros((len(v),17));r[:,:3]=v;r[:,3:6]=no;r[:,6]=bone;r[:,10]=1
 r[:,14]=np.linspace(0,1,len(v));r[:,15]=.5;r[:,16]=tag
 pieces.append(r);polys.append(f+base);base+=len(v)
# Shoes with actual uppers and light outsole geometry, fixed to foot joints.
for side in range(2):
 sign=1 if side==0 else -1;bone=8+3*side
 # Coordinates follow the original foot envelope, keeping the lower plane at y=0.
 specs=[(-.056,.195,.012,.010,.048),(-.044,.195,.036,.006,.075),(-.015,.193,.047,.006,.095),
        (.025,.193,.049,.006,.096),(.070,.196,.052,.006,.071),(.125,.204,.056,.006,.061),
        (.179,.209,.054,.006,.052),(.213,.207,.042,.008,.042),(.232,.204,.011,.012,.026)]
 append_loft([(sign*xc,z,half,0,.018) for z,xc,half,_,_ in specs],3,bone)
 append_loft([(sign*xc,z,half*.98,lo+.011,hi) for z,xc,half,lo,hi in specs],2,bone)
out=np.concatenate(pieces);fs=np.concatenate(polys)
assert len(out)<65535 and fs.max()<len(out) and np.isfinite(out).all()
head=f'ATLASMESH3 {len(out)} {len(fs)}\n'+'\n'.join(lines[1:15])+'\n'
format_row=lambda r:' '.join(f'{v:.5f}' for v in r[:6])+' '+' '.join(str(int(v)) for v in r[6:10])+' '+' '.join(f'{v:.5f}' for v in r[10:16])+' '+str(int(r[16]))
text=head+'\n'.join(map(format_row,out))+'\n'+'\n'.join(' '.join(map(str,f)) for f in fs)+'\n'
dest.write_text(text)
print('Mesh',len(out),'vertices',len(fs),'faces', 'materials',dict(zip(*np.unique(out[:,16].astype(int),return_counts=True))))
print('Shape displacements',np.max(np.linalg.norm(Q-P,axis=1)), 'm')
