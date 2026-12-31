// Fixture: public synthetic inventories. No user, order or network.
import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readLinenBoard} from '../server/suite-linen-board.mjs';

const organizationId='test-house', itemId='synthetic-towel';
const requireValid=(ok,status)=>{if(!ok)throw Error(String(status))};
function build(siteId) {
 const scope={organizationId,siteId}, metadata={...scope,id:itemId,version:8};
 const counts={clean:35,dirty:10,laundry:12,lost:4,worn:2};
 const inventory=[{itemId,label:'Towel',version:8,body:{...metadata,appId:'naxa-hotel',
    kind:'linen_stock',data:{...metadata,counts}}}];
 const sheet={...scope,itemId,state:'approved',version:4,boardVersion:8,
   from:'2030-02-01',until:'2030-03-01',cycleDays:1,includesFitted:true,
   usableSets:3,cleanSets:2,types:[{type:'room',rooms:10,unitsPerRoom:2}]};
 const catalogue={...scope,timeZone:'Africa/Douala',sheets:[sheet]};
 const input={...scope,inventory,requireValid,now:()=>Date.parse('2030-01-31T23:30Z'),
   loadPolicy:async request=>{assert.deepEqual(request,scope);return catalogue}};
 return {input,catalogue,sheet};
}
test('H5: the real board projection keeps a legacy response unless the server supplies policy',async()=>{
 const {input}=build('A');
 const base=await readLinenBoard({...input,loadPolicy:undefined});
 assert.deepEqual(Object.keys(base),['rows']);
 const current=await readLinenBoard(input);
 assert.deepEqual(current.rows,base.rows);
 assert.deepEqual(current.restock,{status:'advisory',items:[{itemId,boardVersion:8,policyVersion:4,
   day:'2030-02-01',targetUsable:60,targetClean:40,replacementDeficit:3,cleanDeficit:5}]});
});
test('H5: two hotels can have the same item but distinct approved inputs and local dates',async()=>{
 const a=build('A'),b=build('B');
 b.sheet.types=[{type:'double',rooms:5,unitsPerRoom:2},{type:'suite',rooms:5,unitsPerRoom:4}];
 b.sheet.version=6;
 const [first,second]=await Promise.all([a,b].map(x=>readLinenBoard(x.input)));
 assert.equal(first.restock.items[0].targetUsable,60);
 assert.equal(second.restock.items[0].targetUsable,90);
 assert.equal(second.restock.items[0].policyVersion,6);
 b.catalogue.timeZone='UTC';
 assert.equal((await readLinenBoard(b.input)).restock.status,'unavailable');
 b.input.now=()=>Date.parse('2030-02-01T00:00Z');
 b.sheet.usableSets=4;
 assert.equal((await readLinenBoard(b.input)).restock.items[0].targetUsable,120);
});
test('H5: mixed projection refused before policy read, conflicting or stale catalogue fails closed',async()=>{
 const {input,catalogue,sheet}=build('A');
 let calls=0;input.loadPolicy=async()=>{calls++;return catalogue};
 input.inventory[0].body.data.siteId='B';
 await assert.rejects(()=>readLinenBoard(input),/409/);assert.equal(calls,0);
 input.inventory[0].body.data.siteId='A';
 const noAdvice=async()=>assert.deepEqual((await readLinenBoard(input)).restock,{status:'unavailable',items:[]});
 catalogue.sheets.push({...sheet,version:5});await noAdvice();catalogue.sheets.pop();
 sheet.boardVersion=7;await noAdvice();sheet.boardVersion=8;
 sheet.siteId='B';await noAdvice();sheet.siteId='A';
 input.now=()=>Date.parse('2030-02-28T23:00Z');await noAdvice();
 input.loadPolicy=async()=>{throw Error('synthetic outage')};await noAdvice();
});
