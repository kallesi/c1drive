import {body,rim} from '../src/three/model.ts'
import {writeFileSync} from 'node:fs'
import {Color} from 'three'
function pack(g){
 const table=new Map(),position=[],normal=[],palette=[],colors=[],index=[]
 const a=g.attributes
 for(let i=0;i<a.position.count;i++){
   const hex=new Color().fromBufferAttribute(a.color,i).getHex()
   if(!palette.includes(hex))palette.push(hex)
   const pos=[a.position.getX(i),a.position.getY(i),a.position.getZ(i)]
   const n=[a.normal.getX(i),a.normal.getY(i),a.normal.getZ(i)]
   const key=[...pos,...n,hex].join(',')
   if(!table.has(key)){
     table.set(key,table.size)
     position.push(...pos)
     normal.push(...n)
     colors.push(palette.indexOf(hex))
   }
   index.push(table.get(key))
 }
 return {position,normal,palette,colors,index}
}
writeFileSync('src/three/c1.json',JSON.stringify({shell:pack(body()),wheel:pack(rim())}))
