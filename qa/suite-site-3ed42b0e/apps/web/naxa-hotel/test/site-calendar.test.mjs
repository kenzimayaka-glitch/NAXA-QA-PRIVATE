// Isolated SUITE booking store and real iCal codec. No URL, third party or user.
import {test} from 'node:test';
import assert from 'node:assert/strict';
import {mkdtempSync,rmSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {openBookingP04Lab} from '../server/booking-p04-lab.mjs';
import {openSiteCalendar} from '../server/calendar-p04-lab.mjs';
const id=n=>'00000000-0000-4000-8000-'+String(n).padStart(12,'0');
const stamp='20300101T080000Z';
const event=(uid,from,to,seq=1,state='CONFIRMED')=>['BEGIN:VEVENT','UID:'+uid,
 'DTSTART;VALUE=DATE:203001'+from,'DTEND;VALUE=DATE:203001'+to,'SEQUENCE:'+seq,
 'STATUS:'+state,'TRANSP:OPAQUE','END:VEVENT'].join('\r\n');
function setup(t) {
 const dir=mkdtempSync(join(tmpdir(),'suite-fixture-')),filename=join(dir,'pilot.sqlite');
 const booking=openBookingP04Lab({filename});
 const scope={organizationId:id(1),siteId:id(2)};
 const room={...scope,id:id(3),roomType:'test',inventoryStatus:'active',capacity:2};
 const actor={...scope,id:id(4),verified:true,role:'manager'};
 const a={...scope,roomId:room.id,active:true,id:'a',version:1,provider:'fake',feedId:'one',
   intervalMinutes:60,staleMinutes:120,timeZone:'Africa/Douala'};
 const b={...a,id:'b',provider:'second',feedId:'two'};
 const ctx={a,b,actor,now:Date.parse('2030-01-01T08:00Z'),reads:0,allowExport:true,allowImport:true,
   content:[],advance:n=>{ctx.now+=60000*n},
   confirm:(n,from,to)=>booking.confirm({room,actor,
    request:{id:id(n),roomId:room.id,arrival:'2030-01-'+from,departure:'2030-01-'+to,guests:1,offline:false},
    rates:[{...scope,id:'sample',roomType:'test',from:'2030-01-01',until:'2030-02-01',priority:1,minNights:1,
    amount:1,weekdays:[0,1,2,3,4,5,6]}]})};
 const handles=[];
 ctx.open=(bindings=[a,b])=>{
   const h=openSiteCalendar({filename,clock:()=>ctx.now,siteRules:{bindings,
     allows:({direction})=>direction==='import'?ctx.allowImport:ctx.allowExport,
     read:key=>{ctx.reads++;return {...key,verifiedSource:true,fetchedAt:ctx.now,
       text:['BEGIN:VCALENDAR','VERSION:2.0',...ctx.content,'END:VCALENDAR'].join('\r\n')}}}});
   handles.push(h);return h;
 };
 ctx.close=h=>{h.close();handles.splice(handles.indexOf(h),1)};
 t.after(()=>{handles.forEach(h=>h.close());booking.close();rmSync(dir,{recursive:true,force:true})});
 return ctx;
}
test('H11: scoped feed commits actual blocks, separate channel rolls back entire conflicting batch',t=>{
 const p=setup(t),h=p.open(),actor=p.actor;
 p.content=[event('slot',10,12)];
 assert.equal(h.import({channel:p.a,actor}).changes,1);
 assert.equal(p.confirm(100,10,11).reason,'CONFLICT');
 assert.equal(p.confirm(101,12,13).status,'committed');
 p.content=[event('other',15,16),event('slot',11,12)];
 assert.equal(h.import({channel:p.b,actor}).reason,'BLOCK_CONFLICT');
 assert.equal(p.confirm(102,15,16).status,'committed');
 p.advance(60);p.content=[event('slot',12,14,2)];
 assert.equal(h.import({channel:p.a,actor}).reason,'CONFIRMED_BOOKING_CONFLICT');
 assert.equal(p.confirm(103,10,11).reason,'CONFLICT');
 p.advance(60);p.content=[];
 assert.deepEqual(h.import({channel:p.a,actor}).missingPriorUids,['slot']);
 assert.equal(p.confirm(104,10,11).reason,'CONFLICT');
 p.advance(60);p.content=[event('slot',10,12,3,'CANCELLED')];
 assert.equal(h.import({channel:p.a,actor}).reason,'CANCELLATION_REVIEW');
 assert.equal(p.confirm(105,10,11).reason,'CONFLICT');
});
test('H11: persisted cadence and stale warning survive reopening and failed provider',t=>{
 const p=setup(t),request={channel:p.a,actor:p.actor};
 let h=p.open();p.content=[event('a',10,12)];
 assert.equal(h.import(request).status,'committed');
 p.close(h);p.advance(59);h=p.open();
 assert.equal(h.import(request).status,'not_due');assert.equal(p.reads,1);
 p.advance(1);p.content=[event('a',10,11,1)];
 assert.equal(h.import(request).reason,'SEQUENCE_CONFLICT');
 assert.equal(h.import(request).status,'not_due');assert.equal(p.reads,2);
 p.advance(59);assert.equal(h.schedule(request).stale,false);
 p.advance(1);assert.equal(h.schedule(request).stale,true);
 p.content=[event('a',10,11,2)];assert.equal(h.import(request).changes,1);
 assert.equal(h.schedule(request).stale,false);
 assert.equal(p.confirm(106,11,12).status,'committed');
});
test('H11: exports are independent, stable, local only and scoped to a single link',t=>{
 const p=setup(t),request={channel:p.a,actor:p.actor,stamp};
 let h=p.open();
 assert.equal(p.confirm(107,17,18).status,'committed');
 p.content=[event('outside',20,21)];
 assert.equal(h.import(request).changes,1);
 const one=h.export(request);assert.equal(one.status,'encoded');
 assert.equal(one.content.split('BEGIN:VEVENT').length,2);
 assert.ok(!one.content.includes('outside')&&!one.content.includes(id(107)));
 assert.ok(one.content.includes('DTSTART;VALUE=DATE:20300117'));
 assert.notEqual(h.export({...request,channel:p.b}).content,one.content);
 p.close(h);h=p.open();assert.equal(h.export(request).content,one.content);
 p.allowExport=false;assert.equal(h.export(request).reason,'SCOPE');
 assert.equal(h.schedule(request).status,'available');
 p.allowImport=false;assert.equal(h.schedule(request).reason,'SCOPE');
});
test('H11: invalid links never read, stale handles cannot reactivate a suspended binding',t=>{
 const p=setup(t),h=p.open(),request={channel:p.a,actor:p.actor};
 assert.throws(()=>p.open([{...p.a,roomId:id(8),version:2}]),/CONFIGURATION/);
 assert.throws(()=>p.open([{...p.a,id:'copy',roomId:id(8)}]),/CONFIGURATION/);
 assert.equal(h.import({...request,actor:{...p.actor,siteId:id(6)}}).reason,'SCOPE');
 assert.equal(h.import({...request,channel:{...p.a,feedId:'other'}}).reason,'SCOPE');
 const disabled={...p.a,active:false,version:2};
 const current=p.open([disabled]);assert.equal(h.import(request).reason,'SCOPE');
 assert.equal(current.export({...request,channel:{...disabled,active:true},stamp}).reason,'SCOPE');
 assert.throws(()=>p.open(),/CONFIGURATION/);assert.equal(p.reads,0);
});
