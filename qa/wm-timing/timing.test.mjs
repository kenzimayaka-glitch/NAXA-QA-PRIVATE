import assert from 'node:assert/strict';
import {readFileSync,statSync,mkdtempSync,rmSync} from 'node:fs';
import {execFileSync} from 'node:child_process';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {createHash} from 'node:crypto';
const fragment=readFileSync(new URL('./timing.fragment.txt',import.meta.url),'utf8');
console.log('TIMING_FRAGMENT_SHA256='+createHash('sha256').update(fragment).digest('hex'));
const check=new Function('row','cursor','note','Date',fragment+'\nreturn {previous,elapsed};');
const clock={now:()=>Date.parse('2026-01-01T00:05:00.000Z'),parse:Date.parse};
const start='2026-01-01T00:00:00.000Z';
const valid=(row,cursor)=>{const notes=[];const res=check(row,cursor,x=>notes.push(x),clock);return [res,notes]};
for(const [row,cursor] of [[{started_at:start},[{}]],[{started_at:'?'},[]],[{started_at:'2026-01-01T00:06:00.000Z'},[]],[{started_at:start},[{end_ms:-1}]],[{started_at:start},[{end_ms:1.5}]],[{started_at:start},null],[{started_at:start},[{end_ms:0},{end_ms:1}]]]){
 assert.deepEqual(valid(row,cursor),[false,['invalid_timing']]);
}
assert.deepEqual(valid({started_at:start},[]),[{previous:undefined,elapsed:300000},[]]);
assert.deepEqual(valid({started_at:start},[{end_ms:256000}]),[{previous:{end_ms:256000},elapsed:300000},[]]);
console.log('TIMING_FRAGMENT_CHECKS=9/9');
const dir=mkdtempSync(join(tmpdir(),'synthetic-opus-'));
try {
 const ogg=join(dir,'input.ogg'),wav=join(dir,'window.wav');
 execFileSync('ffmpeg',['-v','error','-f','lavfi','-i','sine=frequency=718:sample_rate=48000:duration=272','-c:a','libopus',ogg]);
 const timings=[];
 for(let i=0;i<32;i++){
  const t=performance.now();
  execFileSync('ffmpeg',['-nostdin','-v','error','-y','-i',ogg,'-ss',String(i*8),'-t','8','-vn','-ac','1','-ar','16000','-c:a','pcm_s16le',wav],{timeout:12000,maxBuffer:65536,env:{PATH:process.env.PATH??'/usr/bin:/bin',HOME:dir}});
  timings.push(performance.now()-t);
  const n=statSync(wav).size;assert(n>=256000&&n<257000);
 }
 const ordered=timings.slice().sort((a,b)=>a-b);
 console.log('SYNTHETIC_OPUS_DECODE_WINDOWS=32/32');
 console.log('DECODE_MS_FIRST_LAST_MEDIAN_P95_MAX='+JSON.stringify([timings[0],timings.at(-1),ordered[15],ordered[30],ordered[31]].map(Math.round)));
 console.log('SCOPE=generic timestamp fragment and FFmpeg decode only; no model, product, admission, notification or hosted connection');
} finally {rmSync(dir,{recursive:true,force:true});}
