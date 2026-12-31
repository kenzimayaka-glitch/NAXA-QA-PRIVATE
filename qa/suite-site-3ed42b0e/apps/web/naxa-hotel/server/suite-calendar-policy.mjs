// Site-specific calendar policy. Configuration and decisions come exclusively
// from the host. This adapter does not issue permissions or fetch URLs.
import {randomUUID} from 'node:crypto';
const key=c=>[c.organizationId,c.siteId,c.id];
const id=v=>typeof v==='string' && /^[A-Za-z0-9_.:-]{1,128}$/.test(v);
const pos=v=>Number.isSafeInteger(v) && v>0 && Number.isSafeInteger(v*60000);
const check=ok=>{if(!ok)throw new Error('CALENDAR_CONFIGURATION_REVIEW')};

export function siteCalendarPolicy(db, settings, clock) {
  check(Array.isArray(settings?.bindings) && typeof settings?.allows==='function');
  const configured=new Map();
  db.exec(`CREATE TABLE IF NOT EXISTS suite_calendar_links(
    org TEXT NOT NULL, site TEXT NOT NULL, channel TEXT NOT NULL, room TEXT NOT NULL,
    provider TEXT NOT NULL, feed TEXT NOT NULL, version INTEGER NOT NULL,
    config TEXT NOT NULL, since INTEGER NOT NULL, last_ok INTEGER, attempted INTEGER,
    PRIMARY KEY(org,site,channel), UNIQUE(org,site,room,provider), UNIQUE(provider,feed));
    CREATE TABLE IF NOT EXISTS suite_calendar_uids(
    org TEXT NOT NULL, site TEXT NOT NULL, channel TEXT NOT NULL, booking TEXT NOT NULL,
    uid TEXT UNIQUE NOT NULL, arrival TEXT NOT NULL, departure TEXT NOT NULL, seq INTEGER NOT NULL,
    PRIMARY KEY(org,site,channel,booking));`);
  const prior=c=>db.prepare('SELECT * FROM suite_calendar_links WHERE org=? AND site=? AND channel=?').get(...key(c));
  const index=c=>JSON.stringify(key(c));
  db.exec('BEGIN IMMEDIATE');
  try {
    for(const input of settings.bindings) {
      const {organizationId,siteId,id:channel,roomId,provider,feedId,version,active,intervalMinutes,staleMinutes,timeZone}=input;
      const c=Object.freeze({organizationId,siteId,id:channel,roomId,provider,feedId,version,active,intervalMinutes,staleMinutes,timeZone});
      check([...key(c),roomId,provider,feedId].every(id) && pos(version) && typeof active==='boolean' &&
        pos(intervalMinutes) && pos(staleMinutes) && staleMinutes>=intervalMinutes && idZone(timeZone) && !configured.has(index(c)));
      const old=prior(c),config=JSON.stringify(c);
      if(old) {
        check(old.room===roomId && old.provider===provider && old.feed===feedId);
        check(version>old.version || (version===old.version && old.config===config));
        if(version>old.version) db.prepare('UPDATE suite_calendar_links SET version=?,config=? WHERE org=? AND site=? AND channel=?')
          .run(version,config,...key(c));
      } else {
        // Never silently attach unversioned history to a different feed.
        check(!db.prepare('SELECT 1 FROM channel_events WHERE org=? AND site=? AND channel=?').get(...key(c)));
        db.prepare('INSERT INTO suite_calendar_links VALUES(?,?,?,?,?,?,?,?,?,NULL,NULL)')
          .run(...key(c),roomId,provider,feedId,version,config,clock());
      }
      configured.set(index(c),c);
    }
    db.exec('COMMIT');
  }catch(e){db.exec('ROLLBACK');throw new Error('CALENDAR_CONFIGURATION_REVIEW')}
  function allowed(channel,actor,direction){
    if (!channel) return false;
    const c=configured.get(index(channel));
    return !!c && c.active && channel.version===c.version && channel.roomId===c.roomId &&
      channel.feedId===c.feedId && channel.provider===c.provider && prior(c)?.config===JSON.stringify(c) &&
      settings.allows({binding:c,actor,direction})===true;
  }
  function status(c){
    const row=prior(c),now=clock(),rule=configured.get(index(c));
    const dueAt=row.attempted===null?row.since:row.attempted+rule.intervalMinutes*60000;
    const freshAt=row.last_ok??row.since;
    if(!Number.isSafeInteger(now) || now<Math.max(row.since,row.attempted??0,freshAt))return {status:'review_required',reason:'CLOCK'};
    return {status:'available',version:row.version,lastSuccess:row.last_ok,dueAt,due:now>=dueAt,
      stale:now-freshAt>=rule.staleMinutes*60000,timeZone:rule.timeZone,realTime:false};
  }
  function mark(c,ok,when=clock()){
    db.prepare(ok?'UPDATE suite_calendar_links SET last_ok=? WHERE org=? AND site=? AND channel=?':
      'UPDATE suite_calendar_links SET attempted=? WHERE org=? AND site=? AND channel=?').run(when,...key(c));
  }
  function entry(c,e){
    const k=[...key(c),e.id];
    const old=db.prepare('SELECT * FROM suite_calendar_uids WHERE org=? AND site=? AND channel=? AND booking=?').get(...k);
    const uid=old?.uid??randomUUID(), changed=old && (old.arrival!==e.arrival||old.departure!==e.departure);
    const sequence=(old?.seq??0)+(changed?1:0);
    if(!old||changed)db.prepare(`INSERT INTO suite_calendar_uids VALUES(?,?,?,?,?,?,?,?)
      ON CONFLICT(org,site,channel,booking) DO UPDATE SET arrival=excluded.arrival,departure=excluded.departure,seq=excluded.seq`)
      .run(...k,uid,e.arrival,e.departure,sequence);
    return {uid,arrival:e.arrival,departure:e.departure,sequence,status:'active'};
  }
  return {allowed,status,mark,entry};
}
function idZone(zone){
  if(typeof zone!=='string'||!zone)return false;
  try{new Intl.DateTimeFormat('en',{timeZone:zone});return true}catch{return false}
}
