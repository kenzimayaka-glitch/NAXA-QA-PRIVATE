import {DatabaseSync} from 'node:sqlite';
import {calendarCodec} from '../src/calendar-codec.mjs';
import {reconcileChannel} from '../src/channel-reconciliation.mjs';
import {localBookingDecision} from '../src/booking-policy.mjs';
import {createHash} from 'node:crypto';
import {siteCalendarPolicy} from './suite-calendar-policy.mjs';
const id=x=>typeof x==='string'&&/^[A-Za-z0-9_.:-]{1,128}$/.test(x);
const deny=reason=>({status:'review_required',reason});
// Same SQLite database as booking-p04-lab, so calendar imports and bookings share a write lock.
// The host supplies a current catalogue, separate import/export decisions and
// a trusted synchronous reader. No incoming payload can select a URL or policy.
export function openSiteCalendar({filename,clock=Date.now,siteRules}={}){
 if(!siteRules || typeof siteRules.read!=='function')throw Error('CALENDAR_CONFIGURATION_REVIEW');
 return openCalendarP04Lab({filename,clock,siteRules});
}
export function openCalendarP04Lab({filename,clock=Date.now,siteRules}={}){
 const db=new DatabaseSync(filename);db.exec('PRAGMA busy_timeout=5000; CREATE TABLE IF NOT EXISTS channel_events(org TEXT NOT NULL,site TEXT NOT NULL,channel TEXT NOT NULL,uid TEXT NOT NULL,body TEXT NOT NULL,PRIMARY KEY(org,site,channel,uid)); CREATE TABLE IF NOT EXISTS calendar_audit(org TEXT NOT NULL,site TEXT NOT NULL,channel TEXT NOT NULL,ref TEXT NOT NULL,action TEXT NOT NULL)');
 let policy;
 try{policy=siteRules===undefined?null:siteCalendarPolicy(db,siteRules,clock)}
 catch(e){db.close();throw e}
 const legacy=()=>!db.prepare("SELECT 1 FROM sqlite_master WHERE type='table' AND name='suite_calendar_links'").get();
 const key=c=>[c.organizationId,c.siteId,c.id];
 const allowed=(c,a,direction)=>c&&[c.id,c.organizationId,c.siteId,c.roomId,a?.id].every(id)&&c.active===true&&a.verified===true&&a.role==='manager'&&a.siteId===c.siteId&&a.organizationId===c.organizationId && (policy?policy.allowed(c,a,direction):legacy());
 const blockId=(c,uid)=>'ical-'+createHash('sha256').update(JSON.stringify([...key(c),uid])).digest('hex');
 const stop=(result,attempted=false)=>{
   if(attempted){db.exec('ROLLBACK TO feed; RELEASE feed; COMMIT')}else db.exec('ROLLBACK');
   return result;
 };
 return {
  schedule({channel,actor}={}){
    if(!policy||!allowed(channel,actor,'import'))return deny('SCOPE');
    return policy.status(channel);
  },
  import({channel,actor,text,verifiedSource,fetchedAt}={}){
   if(!allowed(channel,actor,'import'))return deny('SCOPE');
   db.exec('BEGIN IMMEDIATE');try{
    if(!allowed(channel,actor,'import'))return stop(deny('SCOPE'));
    let successfulAt;
    if(policy){
      const schedule=policy.status(channel);
      if(!schedule.due)return stop(schedule.status==='available'?{...schedule,status:'not_due'}:schedule);
      policy.mark(channel,false);
      db.exec('SAVEPOINT feed');
      let sample;
      // Only use the preconfigured feed identifier, never data or a URI from the caller.
      try{sample=siteRules.read({provider:channel.provider,feedId:channel.feedId})}
      catch{return stop(deny('SOURCE_UNAVAILABLE'),true)}
      if(!sample || sample.provider!==channel.provider || sample.feedId!==channel.feedId ||
         sample.verifiedSource!==true || !Number.isSafeInteger(sample.fetchedAt) ||
         sample.fetchedAt<schedule.dueAt || sample.fetchedAt>clock())return stop(deny('SOURCE_REVIEW'),true);
      text=sample.text;fetchedAt=sample.fetchedAt;verifiedSource=true;
      successfulAt=fetchedAt;
    }
    const reject=r=>stop(r,!!policy);
    if(verifiedSource!==true)return reject(deny('SCOPE'));
    const decoded=calendarCodec({mode:'import',text,strictBusy:!!policy});
    if(decoded.status!=='normalized_for_reconciliation')return reject(decoded);
    const prior=db.prepare('SELECT body FROM channel_events WHERE org=? AND site=? AND channel=?').all(...key(channel)).map(x=>JSON.parse(x.body));
    const r=reconcileChannel({channel,feed:{channelId:channel.id,verifiedSource,fetchedAt,events:decoded.events},prior,now:clock()});if(r.status!=='ready_for_server_reconciliation')return reject(r);
    const confirmed=db.prepare("SELECT room AS roomId,arrival,departure,state AS status FROM bookings WHERE org=? AND site=? AND room=? AND state='confirmed'").all(channel.organizationId,channel.siteId,channel.roomId);
    for(const e of r.changes){
     // Explicit cancellations require human review and never remove the existing block automatically.
     if(e.operation==='review_cancellation')return reject(deny('CANCELLATION_REVIEW'));
     if(localBookingDecision({roomId:channel.roomId,arrival:e.arrival,departure:e.departure},confirmed,true)!=='server_confirmation_required')return reject(deny('CONFIRMED_BOOKING_CONFLICT'));
     const ref=blockId(channel,e.uid);
     if(policy){
       const priorBlock=db.prepare('SELECT room FROM room_blocks WHERE org=? AND site=? AND id=?').get(channel.organizationId,channel.siteId,ref);
       if(priorBlock && (priorBlock.room!==channel.roomId||!prior.some(p=>p.uid===e.uid)))return reject(deny('BLOCK_OWNERSHIP'));
       const occupied=db.prepare('SELECT 1 FROM room_blocks WHERE org=? AND site=? AND room=? AND id<>? AND arrival<? AND departure>? LIMIT 1')
         .get(channel.organizationId,channel.siteId,channel.roomId,ref,e.departure,e.arrival);
       if(occupied)return reject(deny('BLOCK_CONFLICT'));
     }
     db.prepare('INSERT INTO room_blocks VALUES(?,?,?,?,?,?) ON CONFLICT(org,site,id) DO UPDATE SET arrival=excluded.arrival,departure=excluded.departure').run(channel.organizationId,channel.siteId,channel.roomId,ref,e.arrival,e.departure);
     const stored={uid:e.uid,sequence:e.sequence,arrival:e.arrival,departure:e.departure,status:e.status,channelId:channel.id,roomId:channel.roomId};
     db.prepare('INSERT INTO channel_events VALUES(?,?,?,?,?) ON CONFLICT(org,site,channel,uid) DO UPDATE SET body=excluded.body').run(...key(channel),e.uid,JSON.stringify(stored));db.prepare('INSERT INTO calendar_audit VALUES(?,?,?,?,?)').run(...key(channel),ref,'block');
    }if(policy){
       if(!allowed(channel,actor,'import'))return reject(deny('SCOPE'));
       policy.mark(channel,true,successfulAt);
       db.exec('RELEASE feed');
     }
     db.exec('COMMIT');return {status:'committed',changes:r.changes.length,missingPriorUids:r.missingPriorUids,realTime:false};
   }catch(e){db.exec('ROLLBACK');throw e}
  },
  export({channel,actor,stamp}={}){
   if(!allowed(channel,actor,'export'))return deny('SCOPE');
   db.exec('BEGIN IMMEDIATE');try {
   if(!allowed(channel,actor,'export'))return stop(deny('SCOPE'));
   const events=db.prepare("SELECT id,arrival,departure FROM bookings WHERE org=? AND site=? AND room=? AND state='confirmed'").all(channel.organizationId,channel.siteId,channel.roomId).map(e=>policy?policy.entry(channel,e):({uid:createHash('sha256').update(JSON.stringify([...key(channel),e.id])).digest('hex'),arrival:e.arrival,departure:e.departure,sequence:0,status:'active'}));
   const result=calendarCodec({mode:'export',events,stamp});
   if(result.status!=='encoded')return stop(result);
   if(!allowed(channel,actor,'export'))return stop(deny('SCOPE'));
   db.exec('COMMIT');return result;
   }catch(e){db.exec('ROLLBACK');throw e}
  },
  close(){db.close()}
 }
}
