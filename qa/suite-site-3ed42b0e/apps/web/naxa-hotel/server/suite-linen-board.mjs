// H5. Inputs come from the scoped stock transaction and a server-side catalogue.
// No order, write, fallback target or permission is inferred here.
const positive = n => Number.isSafeInteger(n) && n > 0 && n <= 2147483647;
const isoDay = s => typeof s === 'string' && /^\d{4}-\d\d-\d\d$/.test(s) &&
  Number.isFinite(Date.parse(s)) && new Date(s).toISOString().slice(0,10) === s;

function localDate(now, zone) {
  if (!Number.isSafeInteger(now) || now < 0 || typeof zone !== 'string' || !zone) return null;
  try {
    const parts = new Intl.DateTimeFormat('en-CA', {timeZone:zone, year:'numeric', month:'2-digit', day:'2-digit'})
      .formatToParts(new Date(now));
    return ['year','month','day'].map(k => parts.find(p => p.type===k).value).join('-');
  } catch { return null; }
}

function recommendation(row, sheet, day) {
  if (!day || !sheet || sheet.state !== 'approved' || !positive(sheet.version) ||
      sheet.boardVersion !== row.version || !isoDay(sheet.from) || !isoDay(sheet.until) ||
      day < sheet.from || day >= sheet.until || sheet.cycleDays !== 1 || sheet.includesFitted !== true ||
      !positive(sheet.usableSets) || !positive(sheet.cleanSets) || sheet.cleanSets > sheet.usableSets ||
      !Array.isArray(sheet.types) || !sheet.types.length) return null;
  const seen = new Set();
  let units = 0;
  for (const group of sheet.types) {
    if (!group || typeof group.type !== 'string' || !group.type.trim() ||
        group.type !== group.type.trim() || seen.has(group.type) ||
        !positive(group.rooms) || !positive(group.unitsPerRoom)) return null;
    seen.add(group.type);
    units += group.rooms * group.unitsPerRoom;
    if (!positive(units)) return null;
  }
  const targetUsable = units * sheet.usableSets, targetClean = units * sheet.cleanSets;
  if (!positive(targetUsable)) return null;
  const usable = row.clean + row.dirty + row.laundry;
  return {itemId:row.itemId,boardVersion:row.version,policyVersion:sheet.version,day,
    targetUsable,targetClean,replacementDeficit:Math.max(0,targetUsable-usable),
    cleanDeficit:Math.max(0,targetClean-row.clean)};
}

// Preserve the old board contract when no catalogue is attached. Never mix
// organizations, infer zero targets or choose one of two competing sheets.
async function linenBoard({organizationId,siteId,rows,loadPolicy,now=Date.now}) {
  if (typeof loadPolicy !== 'function') return {rows};
  const missing = {rows,restock:{status:'unavailable',items:[]}};
  if (!organizationId || !siteId || !Array.isArray(rows) || rows.length>200) return missing;
  const ids = new Set();
  for (const r of rows) {
    if (!r?.itemId || ids.has(r.itemId) || !Number.isSafeInteger(r.version) || r.version<0) return missing;
    ids.add(r.itemId);
    let n=0;
    for(const k of ['clean','dirty','laundry','lost','worn']) {
      if (!Number.isSafeInteger(r[k]) || r[k]<0 || (n+=r[k])>2147483647) return missing;
    }
  }
  let catalogue;
  try { catalogue = await loadPolicy({organizationId,siteId}); } catch { return missing; }
  if (!catalogue || catalogue.organizationId !== organizationId || catalogue.siteId !== siteId ||
      !Array.isArray(catalogue.sheets)) return missing;
  const day = localDate(now(),catalogue.timeZone);
  const active = new Map();
  for (const sheet of catalogue.sheets) {
    if (!sheet || sheet.organizationId !== organizationId || sheet.siteId !== siteId) return missing;
    if (!ids.has(sheet.itemId) || sheet.state !== 'approved') continue;
    if (!isoDay(sheet.from) || !isoDay(sheet.until) || sheet.from>=sheet.until) return missing;
    if (day < sheet.from || day >= sheet.until) continue;
    if (active.has(sheet.itemId)) return missing;
    active.set(sheet.itemId,sheet);
  }
  const items = rows.map(row => recommendation(row,active.get(row.itemId),day)).filter(Boolean);
  if (!items.length) return missing;
  return {rows,restock:{status:items.length===rows.length?'advisory':'partial',items}};
}

const appId='naxa-hotel';
const states=['clean','dirty','laundry','lost','worn'];
const integer=v=>Number.isInteger(v)&&v>=0&&v<=2147483647;
const safeText=(s,max)=>typeof s==='string'&&s.length>0&&s.length<=max&&s.trim()===s&&
  !/[\u0000-\u001f\u007f-\u009f\u202a-\u202e\u2066-\u2069\ud800-\udfff]/u.test(s);

export function projectLinen(row,org,site,requireValid){
 const {itemId,label,version,body}=row;
 const matches=x=>x&&x.id===itemId&&x.version===version&&x.organizationId===org&&x.siteId===site;
 requireValid(safeText(label,80)&&integer(version)&&body.appId===appId&&body.kind==='linen_stock'&&
      matches(body)&&matches(body.data)&&states.every(k=>integer(body.data.counts?.[k])),409);
 return {itemId,label,version,...Object.fromEntries(states.map(k=>[k,body.data.counts[k]]))};
}

export async function readLinenBoard({inventory,organizationId,siteId,loadPolicy,requireValid,now}){
  requireValid(Array.isArray(inventory) && inventory.length<=200,409);
  const rows=inventory.map(row=>projectLinen(row,organizationId,siteId,requireValid));
  return linenBoard({organizationId,siteId,rows,loadPolicy,now});
}
