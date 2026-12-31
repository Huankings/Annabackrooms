'use strict';
// 用法：node generate.cjs [结果目录] [说明 JSON]。只读原始 CSV 与 PNG，输出文件不依赖网络。
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const root = path.resolve(process.argv[2] || path.join(__dirname, '../../work/bench/results'));
const read = (file) => fs.readFileSync(file, 'utf8').replace(/^\uFEFF/, '');
const configFile = process.argv[3] || path.join(root, 'notes.json');
const config = process.argv[3] || fs.existsSync(configFile) ? JSON.parse(read(configFile)) : {};
const escape = text => String(text).replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;')
    .replaceAll('"','&quot;').replaceAll("'",'&#39;');
const layers = new Map([
    ['level0','第 0 层'], ['level1','第 1 层'], ['level2','第 2 层'],
    ['poolrooms','池室'], ['inf_grass','无尽草原'], ['level324','第 324 层'], ['overworld','主世界']
]);
function load(group) {
    const lines = read(path.join(root,group,'frames.csv')).trim().split(/\r?\n/);
    const columns = line => line.split(',').map(v => v.trim().replace(/^"(.*)"$/, '$1'));
    const fields = columns(lines.shift()).map(v => v.toLowerCase());
    const ordered = ['scene','round','frame','ms'].map(k => fields.indexOf(k));
    assert(!ordered.includes(-1), group + ' 需要 scene,round,frame,ms 四列');
    const data = new Map();
    for (const [index,line] of lines.entries()) {
        if (!line.trim()) continue;
        const cols = columns(line);
        const [id,r,frame,t] = ordered.map(i => cols[i]);
        const where = group + '/frames.csv 第 ' + (index+2) + ' 行';
        assert(id && /^[a-zA-Z0-9_]+$/.test(id) && r && /^[a-zA-Z0-9_]+$/.test(r) &&
            /^\d+$/.test(frame) && Number.isFinite(Number(t)) && Number(t)>0, where + ' 数据不完整或无效');
        if (!data.has(id)) data.set(id,new Map());
        const rounds = data.get(id);
        if (!rounds.has(r)) rounds.set(r,new Map());
        const values = rounds.get(r);
        assert(!values.has(frame), where + ' 帧编号重复');
        values.set(frame, Number(t));
    }
    return data;
}
const sum = arr => arr.reduce((a,b) => a+b,0);
function metrics(ms) {
    const n = ms.length;
    const time = sum(ms);
    const sorted = [...ms].sort((a,b) => a-b);
    const slow = sorted.slice(-Math.ceil(n/100));
    return {frames:n, seconds:time/1000, fps:1000*n/time, low:1000*slow.length/sum(slow),
        p95:sorted[Math.ceil(n*0.95)-1], p99:sorted[Math.ceil(n*0.99)-1]};
}
function inspect(group,id) {
    const file = group + '/screenshots/' + id + '.png';
    if (!fs.existsSync(path.join(root,file))) return null;
    const fd = fs.openSync(path.join(root,file),'r');
    const header = Buffer.alloc(24);
    try { fs.readSync(fd,header,0,24,0); } finally { fs.closeSync(fd); }
    assert(header.subarray(0,8).toString('hex')==='89504e470d0a1a0a', file + ' 缺少 PNG 文件头');
    return [header.readUInt32BE(16),header.readUInt32BE(20)];
}
const before = load('before'), after = load('after');
assert.deepEqual([...before.keys()].sort(),[...after.keys()].sort(),'两组场景不一致');
// 相机元数据使用截图所属轮次。GPU 时间独立采样，不能直接与 CPU 侧统计相加。
const groups = ['before','after'];
const both = file => groups.every(g=>fs.existsSync(path.join(root,g,file)));
const havePost = both('post.csv');
const havePose = both('poses.csv');
function rows(group,file) {
    const lines = read(path.join(root,group,file)).trim().split(/\r?\n/);
    const header = lines.shift().split(',');
    return lines.filter(Boolean).map(line => {
        const values = line.split(',');
        return Object.fromEntries(header.map((name,i)=>[name,values[i]]));
    });
}
function grouped(file,key) {
    return Object.fromEntries(groups.map(group=>[group,new Map(rows(group,file).map(row=>[key(row),row]))]));
}
const post = havePost ? grouped('post.csv',r=>r.scene+':'+r.round) : {};
const poses = havePose ? grouped('poses.csv',r=>r.scene) : {};
const angle = (a,b)=>Math.abs((((a-b+180)%360)+360)%360-180);
const ids = [...layers.keys(), ...[...before.keys()].filter(id => !layers.has(id))];
const change = (a,b) => (b/a - 1)*100;
const rounds = [];
const scenes = ids.map(id => {
    assert(before.has(id), '缺少场景 ' + id);
    const result = {id, label:layers.get(id) || (id==='level0_pan' ? '第 0 层 · 转视角' : id)};
    for (const [group,source] of [['before',before],['after',after]]) {
        const times = [];
        let samplesGPU=0,timeGPU=0;
        for (const [round,frames] of source.get(id)) {
            const samples = Array.from(frames.values());
            for(const ms of samples) times.push(ms);
            const row = {id,group,round,...metrics(samples)};
            if(havePost){
                const p = post[group].get(id+':'+round);
                row.post_samples = p ? Number(p.samples) : 0;
                row.post_ms = row.post_samples ? Number(p.mean_ms) : '';
                if(row.post_samples){
                    assert(Number.isFinite(row.post_ms) && row.post_ms>=0 && Number.isSafeInteger(row.post_samples) && row.post_samples>0,'异常的 GPU 时间记录');
                    samplesGPU+=row.post_samples;
                    timeGPU+=row.post_samples*row.post_ms;
                }
            }
            rounds.push(row);
        }
        result[group] = {rounds:source.get(id).size, ...metrics(times)};
        if(havePost){
            result[group].post_ms = samplesGPU ? timeGPU/samplesGPU : '';
            result[group].post_samples = samplesGPU;
        }
    }
    result.d = change(result.before.fps,result.after.fps);
    result.image = inspect('before',id);
    assert.deepEqual(result.image,inspect('after',id),id+' 缺少一张截图或尺寸不一致');
    if (layers.has(id)) assert(result.image, '缺少场景截图 ' + id);
    return result;
});
const images = scenes.filter(s=>s.image);
const shadows = [];
for (const scene of images) {
    const id = scene.id+'_noshadow', image=inspect('before',id);
    if(image && inspect('after',id)){
        assert.deepEqual(image,inspect('after',id), id+' 关闭阴影的截图尺寸不一致');
        shadows.push({id,label:scene.label+' · 关闭阴影',image});
    }
}
const fmt = (n,p=1) => n.toFixed(p);
const pct = n => (n>=0 ? '+' : '−')+fmt(Math.abs(n))+'%';
const signClass = d => d>=0.05 ? 'gain' : d<=-0.05 ? 'loss' : '';
const delta = d => `<span class="change ${signClass(d)}">${pct(d)}</span>`;
const maxFps = Math.max(...scenes.flatMap(s=>[s.before.fps,s.after.fps]));
const fixed = scenes.filter(s=>layers.has(s.id));
const geo = 100 * Math.expm1(sum(fixed.map(s=>Math.log(s.after.fps/s.before.fps)))/fixed.length);
const total = sum(rounds.map(r=>r.frames)).toLocaleString('en-US');
const source = read(path.join(__dirname,'page.html'));
const links = images.map(({id,label})=>`<a href="#${id}">${label}</a>`).join('');
const shadowLinks = shadows.length ? `<div class="tabs secondary">${shadows.map(({id,label})=>`<a href="#${id}">${label}</a>`).join('')}</div>` : '';
const textNotes = notes => (Array.isArray(notes)?notes:[notes]).filter(Boolean)
    .map(text=>`<p>${escape(text)}</p>`).join('');
const settings = Object.entries(config.settings || {}).map(([key,val]) =>
    `<div><dt>${escape(key)}</dt><dd>${escape(val)}</dd></div>`).join('');
function statsRow(scene) {
    const {id,label,before:a,after:b,d,image} = scene;
    const bar = (kind,metric) => `<td class="fps ${kind}"><i style="width:${fmt(100*metric/maxFps,3)}%"></i><b>${fmt(metric)}</b></td>`;
    const pair = (metric,p) => `<td><span>${fmt(a[metric],p)}</span><em>→</em>${fmt(b[metric],p)}</td>`;
    const title = image ? `<a href="#${id}">${label} <b>↘</b></a>` : label;
    return `<tr class="${layers.has(id)?'':'extra'}"><th scope="row">${title}</th>${bar('old',a.fps)}${bar('new',b.fps)}
        <td>${delta(d)}</td>${pair('low',1)}${pair('p95',2)}${pair('p99',2)}</tr>`;
}
function gallery(scene) {
    const {id,label,before:a,after:b,d,image:[w,h]} = scene;
    const image = (kind,name) => `<div class="${kind}"><img alt="${label}${name}" width="${w}" height="${h}" decoding="async"
        src="${kind}/screenshots/${id}.png" draggable="false"><small>${name}</small></div>`;
    const links = (kind,name) => `<a href="${kind}/screenshots/${id}.png" target="_blank" rel="noopener">${name}原图 ↗</a>
        <a href="${kind}/screenshots/${id}.png" download="${id}-${kind}.png" aria-label="下载${label}${name}原图">下载</a>`;
    const badge = a ? `<div><span>${fmt(a.fps)}</span><em>→</em>${fmt(b.fps)} FPS　${delta(d)}</div>` : '<span class="sub">仅检查阴影关闭后的画面</span>';
    let camera = '';
    if(havePose){
        const x = poses.before.get(id), y = poses.after.get(id);
        for (const pose of [x,y]) {
            assert(pose && Number(pose.width)===w && Number(pose.height)===h, id+' 机位缺失或截图尺寸与机位记录不一致');
            assert(['x','y','z','yaw','pitch'].every(k=>Number.isFinite(Number(pose[k]))), id+' 相机参数异常');
        }
        const dist = Math.hypot(x.x-y.x,x.y-y.y,x.z-y.z);
        const yaw = angle(x.yaw,y.yaw),pitch = angle(x.pitch,y.pitch);
        const matched = dist<0.0001 && yaw<0.0001 && pitch<0.0001;
        const line = pose => `(${['x','y','z'].map(k=>fmt(Number(pose[k]),2)).join(', ')})　水平 ${fmt(Number(pose.yaw),2)}°　俯仰 ${fmt(Number(pose.pitch),2)}°`;
        if(!matched)console.warn(id,'机位差异',dist,yaw,pitch);
        camera = `<div class="pose sub">${matched ? '相机位置与朝向一致　'+line(x) :
            `<span class="loss">机位存在差异</span>　位置相差 ${fmt(dist,4)} 格，水平相差 ${fmt(yaw,4)}°，俯仰相差 ${fmt(pitch,4)}°<br>优化前　${line(x)}<br>优化后　${line(y)}`}</div>`;
    }
    return `<article id="${id}" data-shot><div class="shot-title"><h3>${label}</h3>${badge}</div>
        <div class="stage">
            ${image('after','优化后')}${image('before','优化前')}
            <div class="line" aria-hidden="true"></div>
            <input type="range" min="0" max="100" value="50" aria-label="${label}优化前画面占比">
        </div>
        <div class="downloads"><span>${w} × ${h} PNG</span>${links('before','优化前')}${links('after','优化后')}</div>
        ${camera}${textNotes(config.scenes?.[id])}</article>`;
}
const postValue = ms => ms===''?'—':fmt(ms,3);
const filePair = (file,desc) => groups.map((g,i)=>`<a href="${g}/${file}.csv" download="${file}-${g}.csv">${desc}（${i?'优化后':'优化前'}） ↓</a>`).join('');
const postSection = havePost ? `<section id="gpu"><div class="heading"><h2>VHS 后处理耗时</h2><span class="sub">GPU 采样　 ·　 耗时越低越好</span></div>
    <div class="scroll"><table><thead><tr><th>场景</th><th>优化前 (ms)</th><th>优化后 (ms)</th><th>耗时变化</th><th>采样次数（前 → 后）</th></tr></thead>
    <tbody>${scenes.map(({label,before:a,after:b})=>`<tr><th scope="row">${label}</th><td>${postValue(a.post_ms)}</td><td>${postValue(b.post_ms)}</td>
        <td>${a.post_ms && b.post_ms ? `<span class="${signClass(-change(a.post_ms,b.post_ms))}">${pct(change(a.post_ms,b.post_ms))}</span>`:'—'}</td>
        <td>${a.post_samples}<em>→</em>${b.post_samples}</td></tr>`).join('')}</tbody></table></div>
    <p class="caption">使用异步 GPU 时间戳，对每八帧中的一帧抽样，按回收的样本数加权。范围为 Veil 的 VHS 后处理阶段，整帧耗时还受地形、灯光、阴影与其他任务影响。</p></section>` : '';
const roundRows = rounds.map(r=>`<tr><th scope="row">${scenes.find(s=>s.id===r.id).label}</th>
    <td>${r.group==='before'?'优化前':'优化后'}</td><td>${r.round}</td><td>${r.frames}</td><td>${fmt(r.seconds,2)}</td>
    <td>${fmt(r.fps)}</td><td>${fmt(r.low)}</td><td>${fmt(r.p95,2)}</td><td>${fmt(r.p99,2)}</td>${havePost?'<td>'+postValue(r.post_ms)+'</td>':''}</tr>`).join('');
// 若原版另有未锁定相机的预跑，只列作补充材料，不能混入固定机位统计。
const initialFiles = ['frames.csv','post.csv','poses.csv','screenshots/level324.png','screenshots/overworld.png'];
const extraControl = initialFiles.every(file => fs.existsSync(path.join(root,'initial',file))) ?
    '<details><summary>首次原版预跑 · 第 324 层与主世界的差异</summary>' +
    '<p class="caption">以下截图仍有手持晃动，用于复核换层时的雾色差异。预跑数据单独保存，不计入上面的统计。</p><div class="data">' +
    initialFiles.map((file,i) => '<a href="initial/'+file+'">'+['预跑逐帧记录','预跑 GPU 记录','预跑机位','第 324 层原图','主世界原图'][i]+' ↗</a>').join('') +
    '</div></details>' : '';
const vars = {total,extraControl,summary:delta(geo),htmlrows:scenes.map(statsRow).join(''),links,settings,
    shadowLinks,postSection,postHeading:havePost?'<th>后处理 (ms)</th>':'',
    extraFiles:(havePost?filePair('post','后处理数据'):'')+(havePose?filePair('poses','机位记录'):''),
    gallery:[...images,...shadows].map(gallery).join(''),roundRows,notes:textNotes(config.notes),
    dimensions:[...new Set(images.map(s=>s.image.join(' × ')))].join(' / ')};
const html = source.replace(/{{(\w+)}}/g, (m,k) => {assert(Object.hasOwn(vars,k),'未知模板字段 '+k);return vars[k];});
function writeCSV(file,items) {
    const header = Object.keys(items[0]);
    const rows = [header.join(','),...items.map(r=>header.map(k=>typeof r[k]==='number'?Number(r[k].toFixed(6)):r[k]).join(','))];
    fs.writeFileSync(path.join(root,file),rows.join('\r\n')+'\r\n','utf8');
}
const summaryRows = scenes.map(({id,before:a,after:b})=>{
    const v = {scene:id};
    const keys = ['fps','low','p95','p99','frames','seconds','rounds'];
    if(havePost) keys.push('post_ms','post_samples');
    for(const key of keys) {
        v['before_'+key] = a[key];
        v['after_'+key] = b[key];
        if(['fps','low','p95','p99'].includes(key)) v[key+'_change_pct'] = change(a[key],b[key]);
        if(key==='post_ms') v.post_change_pct = a[key] && b[key] ? change(a[key],b[key]) : '';
    }
    return v;
});
writeCSV('summary.csv',summaryRows);
writeCSV('rounds.csv',rounds.map(({id,...rest})=>({scene:id,...rest})));
fs.writeFileSync(path.join(root,'index.html'),html,'utf8');
console.table(scenes.map(s=>({scene:s.id, before:fmt(s.before.fps), after:fmt(s.after.fps), ratio:pct(s.d),
    lowBefore:fmt(s.before.low), lowAfter:fmt(s.after.low), p99Before:fmt(s.before.p99,2), p99After:fmt(s.after.p99,2)})));
console.log('7 个固定机位的帧率比值几何平均变化', pct(geo), '· 共',total,'帧');
console.log(path.join(root,'index.html'));
