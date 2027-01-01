"""Rebuild recipes, advancements and the verification-only test pad. Python 3, standard library."""
from pathlib import Path
import json,struct,gzip
ROOT=Path(__file__).resolve().parents[1]
DATA=ROOT/'src/main/resources/data/riley_dayun'

def write(file,data):
    file.parent.mkdir(parents=True,exist_ok=True)
    file.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')

parts={'C':'#minecraft:coals','I':'minecraft:iron_ingot','B':'minecraft:iron_block','W':'minecraft:white_wool',
       'G':'minecraft:glass','R':'minecraft:redstone','F':'minecraft:furnace','S':'minecraft:chest',
       'A':'riley_dayun:axle','H':'riley_dayun:cab','T':'riley_dayun:trailer'}
for name,pattern,unlock in [('axle',['CIC','III','CIC'],'I'),('cab',['WWW','GRG','BFB'],'I'),
                            ('trailer',['WWW','SSS','BIB'],'I'),('truck',['HIT','AIA','AAA'],'A')]:
    recipe_id='riley_dayun:'+name
    keys={k:({'tag':v[1:]} if v.startswith('#') else {'item':v}) for k,v in parts.items() if k in ''.join(pattern)}
    write(DATA/'recipe'/f'{name}.json',{'type':'minecraft:crafting_shaped','category':'equipment','key':keys,
        'pattern':pattern,'result':{'id':recipe_id,'count':1}})
    write(DATA/'advancement/recipes'/f'{name}.json',{'parent':'minecraft:recipes/root','criteria':{
        'material':{'trigger':'minecraft:inventory_changed','conditions':{'items':[{'items':parts[unlock]}]}},
        'known':{'trigger':'minecraft:recipe_unlocked','conditions':{'recipe':recipe_id}}},
        'requirements':[['material','known']],'rewards':{'recipes':[recipe_id]}})


def crafted(part):
    return {'trigger':'minecraft:recipe_crafted','conditions':{'recipe_id':'riley_dayun:'+part}}


def milestone(name, parent, item, frame='task', *, criteria=None, hidden=False):
    key='advancements.riley_dayun.'+name
    display={'icon':{'id':item},'title':{'translate':key+'.title'},'description':{'translate':key+'.description'},
             'frame':frame,'show_toast':True,'announce_to_chat':frame!='task','hidden':hidden}
    if criteria is None:
        criteria={name:{'trigger':'riley_dayun:trucking','conditions':{'action':name}}}
    data={'display':display,'criteria':criteria}
    if parent:
        data['parent']='riley_dayun:road/'+parent
    else:
        display['background']='riley_dayun:textures/gui/advancements/asphalt.png'
        data['requirements']=[list(criteria)]  # Parts, a complete truck or using one in an existing world.
    write(DATA/'advancement/road'/f'{name}.json',data)


truck_items=[parts[k] for k in 'AHT']+['riley_dayun:truck']
milestone('root',None,'riley_dayun:truck',criteria={
    'inventory':{'trigger':'minecraft:inventory_changed','conditions':{'items':[{'items':truck_items}]}},
    'use':{'trigger':'riley_dayun:trucking'}})
milestone('parts','root','riley_dayun:axle',criteria={p:crafted(p) for p in ('axle','cab','trailer')})
milestone('assembly','parts','minecraft:crafting_table','goal',criteria={'assembly':crafted('truck')})
milestone('crew','assembly','minecraft:oak_boat','goal')
milestone('fuel','root','minecraft:coal')
milestone('repair','fuel','minecraft:iron_ingot')
milestone('pack','repair','minecraft:ender_chest')
milestone('drive','root','riley_dayun:cab')
milestone('reverse','drive','minecraft:comparator','challenge')
milestone('night','reverse','minecraft:lantern')
milestone('impact','night','minecraft:zombie_head','challenge',hidden=True)
milestone('load','root','riley_dayun:trailer')
milestone('full','load','minecraft:chest','goal')
milestone('haul','full','minecraft:shulker_box','challenge')


def i(n): return struct.pack('>i',n)
def string(s): return struct.pack('>H',len(s))+s.encode()
def tag(t,n,p): return bytes([t])+string(n)+p
def xyz(name,x,y,z): return tag(9,name,b'\x03'+i(3)+i(x)+i(y)+i(z))
def compounds(name,values): return tag(9,name,b'\x0a'+i(len(values))+b''.join(b+b'\0' for b in values))
for name,height,length in [('pad',20,112),('ramp',20,112)]:
    file=ROOT/f'src/verification/resources/data/riley_dayun/structure/{name}.nbt'
    file.parent.mkdir(parents=True,exist_ok=True)
    blocks=[xyz('pos',x,0,z)+tag(3,'state',i(0)) for z in range(length) for x in range(49)]
    data=tag(10,'',tag(3,'DataVersion',i(3955))+xyz('size',49,height,length)+compounds('palette',[tag(8,'Name',string('minecraft:stone'))])+compounds('blocks',blocks)+compounds('entities',[])+b'\0')
    file.write_bytes(gzip.compress(data,mtime=0))
