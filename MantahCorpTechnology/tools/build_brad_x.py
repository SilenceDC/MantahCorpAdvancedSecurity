"""Build the original, reference-inspired upright BRAD-X GeckoLib mesh.

Uses the shipped material atlas; standard BRAD geometry is deliberately independent.
Run with Python 3 from any directory. Model coordinates are 16 units per block.
"""
import json
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/mantahcorptech'
bones = []
# Small per-face material patches avoid stretching box UVs across unrelated colours.
materials = {'shell': (8, 8, 12, 12), 'edge': (83, 87, 10, 10),
             'dark': (6, 73, 10, 10), 'joint': (72, 10, 10, 10),
             'white': (114, 40, 3, 3), 'red': (120, 11, 3, 3)}

def bone(name, parent, pivot):
    b = dict(name=name, pivot=pivot, cubes=[])
    if parent:
        b['parent'] = parent
    bones.append(b)
    return b

def box(b, origin, size, material='shell', rotation=None, pivot=None):
    u, v, w, h = materials[material]
    cube = dict(origin=origin, size=size,
                uv={face: {'uv': [u,v], 'uv_size': [w,h]}
                    for face in ['north','south','east','west','up','down']})
    if rotation:
        cube.update(rotation=rotation, pivot=pivot or [origin[i]+size[i]/2 for i in range(3)])
    b['cubes'].append(cube)

root = bone('root', None, [0,0,0])
body = bone('chassis', 'root', [0,24,0])
box(body, [-3,20,-2], [6,10,5], 'dark', [-9,0,0])
box(body, [-4.3,22,-2.8], [8.6,3,5.6], 'edge')
box(body, [-4.5,26,-3], [9,7,6], 'dark')
box(body, [-4.9,29,-3.6], [9.8,4,6.6], 'shell', [8,0,0])
box(body, [-3.6,26.8,-3.8], [7.2,3.8,1.3], 'shell', [-12,0,0])
box(body, [-2.4,28,-4.55], [4.8,0.65,0.4], 'edge')
box(body, [-0.75,28.05,-4.8], [1.5,0.35,0.2], 'red')
for y in [22,24,26]:
    box(body, [-2.4,y,-3.15], [4.8,0.65,0.65], 'edge')
for x in [-3.8,3.2]:
    box(body, [x,27,-4], [0.6,5.4,0.7], 'joint')
    for y in [27.2,31.5]:
        box(body, [x-0.18,y,-4.2], [0.95,0.8,0.4], 'edge')
box(body, [-3,28,2.7], [6,6,2], 'edge', [-12,0,0])
for y in [28.5,29.7,30.9,32.1]:
    box(body, [-2.1,y,4.4], [4.2,0.45,0.35], 'dark')

neck = bone('neck','chassis',[0,33,1])
box(neck, [-2.7,32,-1.5], [5.4,9,4.4], 'dark', [-24,0,0])
box(neck, [-2.5,35,0.6], [5,7,1.2], 'edge', [-28,0,0])
for side in [-1,1]:
    for i in range(4):
        box(neck, [side*2.7-0.2,33+i*1.6,-2-i*0.55], [0.4,1.25,4.1], 'joint', [-22,0,0])
head = bone('head','neck',[0,40,-2])
box(head, [-3.2,39,-8.8], [6.4,3.1,9.8], 'dark')
box(head, [-3.5,41,-8.5], [7,1.7,9], 'shell', [5,0,0])
box(head, [-2.9,42.4,-5.7], [5.8,0.65,5.4], 'shell')
box(head, [-3,40.5,-11], [6,1.25,3], 'shell', [8,0,0])
box(head, [-2.7,39.6,-11.2], [5.4,0.6,2.7], 'joint')
for side in [-1,1]:
    box(head, [side*3.35-0.3,40.1,-7.8], [0.6,1.5,3.6], 'edge')
    for z in [-2.9,-1.9,-0.9]:
        box(head, [side*3.23-0.15,40,z], [0.3,0.9,0.4], 'dark')
for name,mat in [('eyes_white','white'),('eyes_red','red')]:
    eyes = bone(name,'head',[0,40,-7])
    for side in [-1,1]:
        box(eyes,[side*3.62-0.08,40.5,-7.5],[0.16,0.55,2],mat)
jaw = bone('jaw','head',[0,39.8,-1])
box(jaw,[-2.8,38.8,-10.7],[5.6,0.85,9.4],'edge')
box(jaw,[-2.4,39.55,-10.6],[4.8,0.3,6.4],'dark')

for side,name in [(-1,'left'),(1,'right')]:
    x = side*5.7
    arm = bone(name+'_arm','chassis',[x,31.7,0])
    box(arm,[x-1.6,29.8,-1.6],[3.2,3.2,3.2],'joint')
    box(arm,[x-1.9,29,-2],[3.8,4.4,4],'shell', [0,0,side*8])
    box(arm,[x-1,22,-0.9],[2,8.5,2.2],'dark',[-8,0,0])
    box(arm,[x-1.25,23,-1.5],[2.5,5.8,1.2],'shell',[-8,0,0])
    box(arm,[x-1.4,21,-1.4],[2.8,2.2,2.8],'joint')
    fore = bone(name+'_forearm',name+'_arm',[x,22,0])
    box(fore,[x-1.15,12,-2.6],[2.3,9.5,2.6],'dark',[-7,0,0])
    box(fore,[x-1.5,15,-3],[3,6,1.3],'edge',[-7,0,0])
    for dx in [-0.85,0.65]:
        box(fore,[x+dx,12.5,-3.45],[0.3,7.8,0.35],'shell',[-7,0,0])
    box(fore,[x-1.4,11.5,-3.4],[2.8,2.3,3.3],'shell')
    box(fore,[x-0.65,11.9,-3.65],[1.3,1.2,0.35],'edge')
    hand = bone(name+'_hand',name+'_forearm',[x,11.5,-2])
    box(hand,[x-1.25,9.2,-2.9],[2.5,2.4,1.7],'joint')
    for finger in range(3):
        fx=x-1.15+finger*0.85
        box(hand,[fx,7.3,-3],[0.55,2.2,0.8],'edge',[-12,0,0])
        box(hand,[fx,6.5,-3.45],[0.55,1.1,0.7],'joint',[-30,0,0])
    box(hand,[x+side*1.55-0.3,9,-2.8],[0.65,2.2,0.8],'edge',[0,0,side*32])
    leg = bone(name+'_thigh','chassis',[side*3.5,22,1])
    lx=side*3.5
    box(leg,[lx-1.7,19,-0.8],[3.4,3.4,3.5],'joint')
    box(leg,[lx-1.5,12,-2.5],[3,9.5,3.4],'dark',[18,0,0])
    box(leg,[lx-2.1,14,-3.5],[4.2,7.5,4.8],'shell',[18,0,side*5])
    box(leg,[lx-1.7,13.2,-3.7],[3.4,2,3.8],'edge',[18,0,0])
    box(leg,[lx-1.65,11.4,-3.5],[3.3,2.6,3.3],'joint')
    shin=bone(name+'_shin',name+'_thigh',[lx,12.5,-2])
    box(shin,[lx-1.1,3,-0.5],[2.2,9.5,2.2],'dark',[-16,0,0])
    box(shin,[lx-1.45,5.8,-0.95],[2.9,5.8,1.3],'edge',[-16,0,0])
    box(shin,[lx-0.35,4,1.7],[0.7,7.5,0.7],'shell',[-16,0,0])
    box(shin,[lx-1.25,2,0.5],[2.5,2.5,2.2],'joint')
    foot=bone(name+'_foot',name+'_shin',[lx,2,1.2])
    box(foot,[lx-1.6,0.6,-1.7],[3.2,1.4,4.5],'edge')
    for toe in range(3):
        tx=lx-1.5+toe*1.15
        box(foot,[tx,0,-3.7],[0.8,0.8,3.1],'joint')
        box(foot,[tx,0,-4.2],[0.8,0.55,1.1],'edge')

model={'format_version':'1.12.0','minecraft:geometry':[{
    'description':{'identifier':'geometry.mantahcorptech.brad_x','texture_width':128,
                   'texture_height':128,'visible_bounds_width':3.5,
                   'visible_bounds_height':4,'visible_bounds_offset':[0,1.4,0]},'bones':bones}]}
(ASSETS/'geo/brad_x.geo.json').write_text(json.dumps(model,indent=2)+'\n')

def keys(values, duration):
    return {str(round(i*duration/(len(values)-1),3)):v for i,v in enumerate(values)}
def rot(values,duration): return {'rotation':keys(values,duration)}
animations={}
animations['animation.brad.idle']={'loop':True,'animation_length':3,'bones':{
    'chassis':{'position':keys([[0,0,0],[0,0.12,0],[0,0,0]],3)},
    'head':rot([[0,-2,0],[-1,2,0],[0,-2,0]],3)}}
for name,duration,angle in [('walk',1.0,20),('run',0.6,32)]:
    moving={'chassis':{'position':keys([[0,0,0],[0,0.6,0],[0,0,0],[0,0.6,0],[0,0,0]],duration)}}
    for side,phase in [('left',1),('right',-1)]:
        a=angle*phase
        moving[side+'_thigh']=rot([[a,0,0],[0,0,0],[-a,0,0],[0,0,0],[a,0,0]],duration)
        moving[side+'_shin']=rot([[0,0,0],[max(0,phase)*28,0,0],[0,0,0],[max(0,-phase)*28,0,0],[0,0,0]],duration)
        moving[side+'_foot']=rot([[-a/2,0,0],[0,0,0],[a/2,0,0],[0,0,0],[-a/2,0,0]],duration)
        moving[side+'_arm']=rot([[-a*0.65,0,0],[a*0.65,0,0],[-a*0.65,0,0]],duration)
        moving[side+'_forearm']=rot([[-9,0,0],[-17,0,0],[-9,0,0]],duration)
    animations['animation.brad.'+name]={'loop':True,'animation_length':duration,'bones':moving}
animations['animation.brad.scan']={'loop':False,'animation_length':1.3,'bones':{
    'head':rot([[0,0,0],[-4,-25,0],[-4,25,0],[0,0,0]],1.3)}}
# Mouth-mounted tranquilizer stays aligned with the server-side shot origin.
animations['animation.brad.tranquilize']={'loop':False,'animation_length':1.6,'bones':{
    'jaw':{'rotation':{'0.0':[0,0,0],'0.09':[16,0,0],'0.35':[12,0,0],'0.6':[0,0,0]}},
    'head':rot([[0,0,0],[-3,0,0],[0,0,0],[0,0,0]],1.6),
    'left_forearm':rot([[0,0,0],[-18,0,0],[-18,0,0],[0,0,0]],1.6),
    'right_forearm':rot([[0,0,0],[-18,0,0],[-18,0,0],[0,0,0]],1.6)}}
(ASSETS/'animations/brad_x.animation.json').write_text(json.dumps({'format_version':'1.8.0','animations':animations},indent=2)+'\n')
print(f'Built upright BRAD-X: {len(bones)} bones, {sum(len(b["cubes"]) for b in bones)} cubes, {len(animations)} animations')
