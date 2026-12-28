/* =========================================================
   剪爱 · 管理员 PC 后台原型
   RBAC 角色：admin（系统管理员）/ manager（门店店长）
   ========================================================= */

/* ---------------- 模拟数据 ---------------- */
const DB = {
  kpi: {
    admin: [
      { label: '今日预约', value: 128, delta: '+12.5%', up: true, color: '#FF6B35' },
      { label: '今日营业额', value: '¥18,640', delta: '+8.2%', up: true, color: '#22C55E' },
      { label: '在店会员', value: '2,847', delta: '+3.1%', up: true, color: '#3B82F6' },
      { label: '待处理预约', value: 23, delta: '-5.4%', up: false, color: '#F59E0B' }
    ],
    manager: [
      { label: '本店今日预约', value: 46, delta: '+6.2%', up: true, color: '#FF6B35' },
      { label: '本店今日营业额', value: '¥7,280', delta: '+4.5%', up: true, color: '#22C55E' },
      { label: '本店会员', value: '912', delta: '+2.0%', up: true, color: '#3B82F6' },
      { label: '待处理预约', value: 8, delta: '-12.0%', up: false, color: '#F59E0B' }
    ]
  },
  appointments: [
    { id: 'A20261012001', member: '张小剪', phone: '138****8866', store: '国贸店', barber: '陈默', service: '精剪（设计款）', time: '2026-10-12 14:00', status: 'PENDING', amount: 168 },
    { id: 'A20261012002', member: '李思',   phone: '139****2201', store: '国贸店', barber: '林悦', service: '烫发',         time: '2026-10-12 10:00', status: 'CONFIRMED', amount: 588 },
    { id: 'A20261012003', member: '王强',   phone: '137****9911', store: '三里屯店', barber: '王铮', service: '洗剪吹',      time: '2026-10-12 09:30', status: 'IN_SERVICE', amount: 88 },
    { id: 'A20261012004', member: '赵敏',   phone: '136****3344', store: '国贸店', barber: '陈默', service: '染发',         time: '2026-10-12 16:00', status: 'COMPLETED', amount: 468 },
    { id: 'A20261012005', member: '孙悦',   phone: '135****7788', store: '望京店', barber: '林悦', service: '头皮护理',    time: '2026-10-12 11:00', status: 'CANCELED', amount: 288 },
    { id: 'A20261012006', member: '周杰',   phone: '134****1122', store: '国贸店', barber: '王铮', service: '精剪（设计款）', time: '2026-10-12 15:30', status: 'NO_SHOW', amount: 168 },
    { id: 'A20261012007', member: '吴迪',   phone: '133****5566', store: '三里屯店', barber: '陈默', service: '洗剪吹',      time: '2026-10-12 13:00', status: 'CONFIRMED', amount: 88 },
    { id: 'A20261012008', member: '郑爽',   phone: '132****9900', store: '望京店', barber: '林悦', service: '烫发',         time: '2026-10-12 14:30', status: 'PENDING', amount: 588 }
  ],
  barbers: [
    { id: 11, name: '陈默', store: '国贸店', level: '高级', years: 8, score: 4.9, served: 3260, status: 'ON', today: 5, revenue: 1240, skills: '精剪/造型设计/男士短发' },
    { id: 12, name: '林悦', store: '国贸店', level: '中级', years: 6, score: 4.8, served: 2140, status: 'ON', today: 3, revenue: 1764, skills: '烫染/色彩/女士长发' },
    { id: 13, name: '王铮', store: '三里屯店', level: '总监', years: 12, score: 5.0, served: 4800, status: 'ON', today: 6, revenue: 2100, skills: '精剪/头皮护理/总监级' },
    { id: 14, name: '刘洋', store: '望京店', level: '初级', years: 2, score: 4.6, served: 680, status: 'OFF', today: 0, revenue: 0, skills: '洗剪吹' }
  ],
  members: [
    { id: 'M0001', name: '张小剪', phone: '138****8866', level: '金卡', balance: 328.00, points: 1860, total: 4200, join: '2025-03-12', status: '正常' },
    { id: 'M0002', name: '李思',   phone: '139****2201', level: '银卡', balance: 156.50, points: 720,  total: 1980, join: '2025-08-20', status: '正常' },
    { id: 'M0003', name: '王强',   phone: '137****9911', level: '普通', balance: 0.00,   points: 120,  total: 320,  join: '2026-01-05', status: '正常' },
    { id: 'M0004', name: '赵敏',   phone: '136****3344', level: '钻石', balance: 1280.00, points: 5400, total: 12000, join: '2024-06-18', status: '正常' },
    { id: 'M0005', name: '孙悦',   phone: '135****7788', level: '银卡', balance: 45.00,  points: 560,  total: 1500, join: '2025-11-11', status: '冻结' }
  ],
  stores: [
    { id: 1, name: '剪爱沙龙·国贸店',   addr: '朝阳区建国门外大街1号国贸商城B1-08', hours: '10:00-22:00', barbers: 8, score: 4.9, status: '营业中' },
    { id: 2, name: '剪爱沙龙·三里屯店', addr: '朝阳区三里屯路19号通盈中心3F',       hours: '10:00-23:00', barbers: 6, score: 4.7, status: '营业中' },
    { id: 3, name: '剪爱沙龙·望京店',   addr: '朝阳区望京SOHO T3商业裙楼2F',        hours: '10:00-21:30', barbers: 5, score: 4.8, status: '营业中' },
    { id: 4, name: '剪爱沙龙·中关村店', addr: '海淀区中关村大街1号',               hours: '10:00-21:00', barbers: 0, score: 0,   status: '筹备中' }
  ],
  services: [
    { id: 21, name: '洗剪吹',         dur: 45,  price: 88,  cat: '剪发', status: '上架' },
    { id: 22, name: '精剪（设计款）', dur: 60,  price: 168, cat: '剪发', status: '上架' },
    { id: 23, name: '烫发',           dur: 150, price: 588, cat: '烫染', status: '上架' },
    { id: 24, name: '染发',           dur: 120, price: 468, cat: '烫染', status: '上架' },
    { id: 25, name: '头皮护理',       dur: 60,  price: 288, cat: '护理', status: '下架' }
  ],
  queue: [
    { no: 'A001', member: '张小剪', barber: '陈默', service: '精剪', wait: 0,  status: 'calling' },
    { no: 'A002', member: '李思',   barber: '陈默', service: '洗剪吹', wait: 12, status: 'waiting' },
    { no: 'A003', member: '王强',   barber: '林悦', service: '烫发',   wait: 25, status: 'waiting' },
    { no: 'B001', member: '赵敏',   barber: '王铮', service: '染发',   wait: 8,  status: 'waiting' }
  ],
  revenue: { labels: ['周一','周二','周三','周四','周五','周六','周日'], values: [12400, 13800, 11200, 15600, 18900, 22400, 18640] },
  serviceMix: [
    { name: '剪发', pct: 45, color: '#FF6B35' },
    { name: '烫染', pct: 27, color: '#3B82F6' },
    { name: '护理', pct: 16, color: '#8B5CF6' },
    { name: '其他', pct: 12, color: '#06B6D4' }
  ],
  roles: [
    { name: '系统管理员', code: 'admin',   members: 2, perms: '全部权限', desc: '管理全部门店、账号、角色与系统配置' },
    { name: '门店店长',   code: 'manager', members: 4, perms: '本店数据', desc: '管理本店预约、技师、会员与报表' },
    { name: '技师',       code: 'barber',  members: 19, perms: '个人档期', desc: '查看本人排班与预约，更新服务状态' },
    { name: '顾客',       code: 'customer',members: 2847, perms: 'C端功能', desc: '预约、查看会员信息（移动端）' }
  ]
};

const STATUS = {
  PENDING:   { t: '待确认', c: 'warn' },
  CONFIRMED: { t: '已确认', c: 'info' },
  IN_SERVICE:{ t: '服务中', c: 'ok' },
  COMPLETED: { t: '已完成', c: 'gray' },
  CANCELED:  { t: '已取消', c: 'gray' },
  NO_SHOW:   { t: '已爽约', c: 'dang' }
};

/* ---------------- 菜单（含 RBAC 权限） ---------------- */
const MENUS = [
  { key: 'dashboard',    name: '数据看板',   ico: '📊', roles: ['admin','manager'] },
  { group: '运营管理' },
  { key: 'appointments', name: '预约管理',   ico: '📅', roles: ['admin','manager'], badge: 8 },
  { key: 'queue',        name: '排队叫号',   ico: '🔔', roles: ['admin','manager'], badge: 4 },
  { key: 'barbers',      name: '技师管理',   ico: '💇', roles: ['admin','manager'] },
  { key: 'members',      name: '会员管理',   ico: '💳', roles: ['admin','manager'] },
  { group: '资源配置' },
  { key: 'stores',       name: '门店管理',   ico: '🏪', roles: ['admin'] },
  { key: 'services',     name: '服务项目',   ico: '✂️', roles: ['admin','manager'] },
  { group: '数据分析' },
  { key: 'report',       name: '经营报表',   ico: '📈', roles: ['admin','manager'] },
  { group: '系统管理' },
  { key: 'settings',     name: '系统设置',   ico: '⚙️', roles: ['admin'] }
];

/* ---------------- 状态 ---------------- */
const State = { role: 'admin', page: 'dashboard', apptTab: '', apptQuery: '', storeFilter: '' };

/* ---------------- 工具 ---------------- */
function toast(msg) {
  const t = document.getElementById('toast');
  t.textContent = msg; t.classList.add('show');
  clearTimeout(t._t); t._t = setTimeout(() => t.classList.remove('show'), 1800);
}
function hasPerm(item) { return !item.roles || item.roles.includes(State.role); }
function $(id) { return document.getElementById(id); }
function money(n) { return '¥' + Number(n).toLocaleString('zh-CN', { minimumFractionDigits: 2 }); }

function doLogin() {
  const role = $('lg-role').value;
  State.role = role;
  $('u-name').textContent = role === 'admin' ? '超级管理员' : '国贸店店长';
  $('u-role').textContent = role === 'admin' ? '系统管理员' : '门店店长';
  $('u-avatar').textContent = role === 'admin' ? '管' : '店';
  $('login').classList.add('hide');
  $('admin').classList.add('show');
  State.page = 'dashboard';
  renderMenu(); render();
  toast(role === 'admin' ? '已登录：系统管理员（全部权限）' : '已登录：门店店长（仅本店数据）');
}

/* ---------------- 侧边菜单渲染 ---------------- */
function renderMenu() {
  const nav = $('menu');
  nav.innerHTML = MENUS.map(m => {
    if (m.group) {
      // 若该分组下所有项都无权限，则隐藏分组标题
      const rest = MENUS.slice(MENUS.indexOf(m) + 1);
      const beforeNextGroup = [];
      for (const r of rest) { if (r.group) break; beforeNextGroup.push(r); }
      return beforeNextGroup.some(hasPerm) ? `<div class="menu-group">${m.group}</div>` : '';
    }
    if (!hasPerm(m)) return '';
    const badge = m.badge ? `<span style="margin-left:auto;background:var(--c-danger);color:#fff;font-size:10px;padding:1px 6px;border-radius:9px;">${m.badge}</span>` : '';
    return `<div class="menu-item ${State.page===m.key?'active':''}" onclick="switchPage('${m.key}')">
      <span class="ico">${m.ico}</span><span>${m.name}</span>${badge}</div>`;
  }).join('');
}
function switchPage(key) {
  const item = MENUS.find(m => m.key === key);
  if (item && !hasPerm(item)) { toast('当前角色无权限访问该模块'); return; }
  State.page = key; renderMenu(); render();
  document.querySelector('.content').scrollTop = 0;
}

/* ---------------- 页面渲染 ---------------- */
const Pages = {

  /* ===== 数据看板 ===== */
  dashboard() {
    const kpis = DB.kpi[State.role].map(k => `
      <div class="kpi">
        <div class="bar" style="background:${k.color}"></div>
        <div class="label">${k.label}</div>
        <div class="value">${k.value}</div>
        <div class="delta ${k.up?'up':'down'}">${k.up?'▲':'▼'} ${k.delta} 较昨日</div>
      </div>`).join('');

    const maxV = Math.max(...DB.revenue.values);
    const chart = DB.revenue.values.map((v, i) => `
      <div class="col">
        <div class="val">${(v/1000).toFixed(1)}k</div>
        <div class="bar" style="height:${Math.round(v/maxV*150)}px"></div>
        <div class="lbl">${DB.revenue.labels[i]}</div>
      </div>`).join('');

    const legend = DB.serviceMix.map(s => `
      <div class="li"><span class="dot" style="background:${s.color}"></span>
        <span style="flex:1">${s.name}</span><strong>${s.pct}%</strong></div>`).join('');

    const recent = DB.appointments.slice(0, 5).map(a => `
      <tr>
        <td>${a.member}</td><td>${a.store}</td><td>${a.barber}</td>
        <td>${a.service}</td><td>${a.time.slice(5)}</td>
        <td><span class="badge ${STATUS[a.status].c}">${STATUS[a.status].t}</span></td>
      </tr>`).join('');

    return `
      <div class="page-head">
        <div><h2>数据看板</h2>
          <div class="desc">${State.role==='admin'?'全部门店运营概览':'本店运营概览'} · 数据更新于 21:55</div></div>
        <div class="row gap8">
          <button class="btn line" onclick="toast('已刷新数据')">↻ 刷新</button>
          <button class="btn pri" onclick="toast('报表导出中…')">⤓ 导出报表</button>
        </div>
      </div>
      <div class="kpis">${kpis}</div>
      <div class="grid2">
        <div class="panel">
          <div class="panel-head"><h3>近 7 日营业额趋势</h3><span class="hint">单位：元</span></div>
          <div class="panel-body"><div class="chart">${chart}</div></div>
        </div>
        <div class="panel">
          <div class="panel-head"><h3>服务项目占比</h3><span class="hint">本月</span></div>
          <div class="panel-body">
            <div class="donut"><div class="ring"></div><div class="legend">${legend}</div></div>
          </div>
        </div>
      </div>
      <div class="panel">
        <div class="panel-head"><h3>最新预约</h3>
          <span class="link" onclick="switchPage('appointments')">查看全部 ›</span></div>
        <div style="overflow-x:auto;">
          <table><thead><tr><th>会员</th><th>门店</th><th>技师</th><th>服务项目</th><th>预约时间</th><th>状态</th></tr></thead>
          <tbody>${recent}</tbody></table>
        </div>
      </div>`;
  },

  /* ===== 预约管理 ===== */
  appointments() {
    const tabs = [['','全部'],['PENDING','待确认'],['CONFIRMED','已确认'],
                  ['IN_SERVICE','服务中'],['COMPLETED','已完成'],['CANCELED','已取消'],['NO_SHOW','已爽约']];
    let list = DB.appointments.filter(a => !State.apptTab || a.status === State.apptTab);
    if (State.apptQuery) {
      const q = State.apptQuery;
      list = list.filter(a => a.member.includes(q) || a.barber.includes(q) || a.id.includes(q) || a.phone.includes(q));
    }
    if (State.role === 'manager') list = list.filter(a => a.store === '国贸店');

    const rows = list.length ? list.map(a => {
      const st = STATUS[a.status];
      let ops = '';
      if (a.status === 'PENDING')   ops = `<span class="link" onclick="toast('预约已确认')">确认</span><span class="link" style="color:var(--c-danger)" onclick="toast('预约已取消')">取消</span>`;
      else if (a.status === 'CONFIRMED') ops = `<span class="link" onclick="openDetail('${a.id}')">详情</span><span class="link" onclick="toast('已标记为到店')">到店签到</span>`;
      else if (a.status === 'IN_SERVICE') ops = `<span class="link" onclick="toast('已标记完成')">完成服务</span>`;
      else ops = `<span class="link" onclick="openDetail('${a.id}')">详情</span>`;
      return `<tr>
        <td style="font-family:monospace;font-size:12px;">${a.id}</td>
        <td><div>${a.member}</div><div class="hint">${a.phone}</div></td>
        <td>${a.store}</td><td>${a.barber}</td><td>${a.service}</td>
        <td>${a.time}</td>
        <td><span class="badge ${st.c}">${st.t}</span></td>
        <td><strong>¥${a.amount}</strong></td>
        <td>${ops}</td>
      </tr>`;
    }).join('') : '';

    return `
      <div class="page-head">
        <div><h2>预约管理</h2>
          <div class="desc">共 ${list.length} 条记录${State.role==='manager'?'（仅本店）':''}</div></div>
        <div class="row gap8">
          <button class="btn line" onclick="toast('导出预约清单')">⤓ 导出</button>
          <button class="btn pri" onclick="toast('新建预约（代客下单）')">＋ 代客预约</button>
        </div>
      </div>
      <div class="panel">
        <div class="panel-body">
          <div class="toolbar">
            <input class="search-input grow" placeholder="搜索会员姓名 / 手机号 / 预约编号"
              value="${State.apptQuery}" oninput="State.apptQuery=this.value;render()">
            <select onchange="toast('已按门店筛选')">
              <option>全部门店</option><option>国贸店</option><option>三里屯店</option><option>望京店</option>
            </select>
            <select onchange="State.apptTab=this.value;render()">
              ${tabs.map(([k,t]) => `<option value="${k}" ${State.apptTab===k?'selected':''}>${t}</option>`).join('')}
            </select>
            <button class="btn line" onclick="State.apptTab='';State.apptQuery='';render()">重置</button>
          </div>
          ${list.length ? `<div style="overflow-x:auto;"><table>
            <thead><tr><th>预约编号</th><th>会员</th><th>门店</th><th>技师</th><th>服务项目</th>
              <th>预约时间</th><th>状态</th><th>金额</th><th>操作</th></tr></thead>
            <tbody>${rows}</tbody></table></div>
            <div class="pager"><span class="hint">共 ${list.length} 条</span>
              <span class="pg active">1</span><span class="pg">›</span></div>`
            : `<div class="empty"><div class="ico">📭</div>暂无符合条件的预约</div>`}
        </div>
      </div>`;
  },

  /* ===== 排队叫号 ===== */
  queue() {
    const calling = DB.queue.filter(q => q.status === 'calling').length;
    const waiting = DB.queue.filter(q => q.status === 'waiting').length;
    const cards = DB.queue.map(q => `
      <div class="queue-card ${q.status==='calling'?'calling':''}">
        <div style="display:flex;justify-content:space-between;align-items:center;">
          <div style="font-size:26px;font-weight:800;color:${q.status==='calling'?'var(--c-primary)':'var(--t-1)'}">${q.no}</div>
          <span class="badge ${q.status==='calling'?'ok':'info'}">${q.status==='calling'?'叫号中':'等待中'}</span>
        </div>
        <div style="margin-top:12px;font-size:var(--fs-sm);color:var(--t-2);line-height:1.9;">
          <div>👤 ${q.member}</div><div>💇 ${q.barber} · ${q.service}</div>
          <div>⏱ 已等待 ${q.wait} 分钟</div>
        </div>
        <div class="row gap8 mt16">
          <button class="btn pri sm" style="flex:1" onclick="toast('已叫号：${q.no} ${q.member}')">叫号</button>
          <button class="btn line sm" onclick="toast('已跳过 ${q.no}')">跳过</button>
        </div>
      </div>`).join('');

    return `
      <div class="page-head">
        <div><h2>排队叫号</h2><div class="desc">实时候客队列 · 自动刷新</div></div>
        <div class="row gap8">
          <span class="badge warn">叫号中 ${calling}</span>
          <span class="badge info">等待中 ${waiting}</span>
        </div>
      </div>
      <div class="panel">
        <div class="panel-head"><h3>当前队列</h3>
          <button class="btn line sm" onclick="toast('已刷新队列')">↻ 刷新</button></div>
        <div class="panel-body">
          ${DB.queue.length ? `<div class="queue-grid">${cards}</div>`
            : `<div class="empty"><div class="ico">🎫</div>当前无人排队</div>`}
        </div>
      </div>
      <div class="panel">
        <div class="panel-head"><h3>叫号规则</h3></div>
        <div class="panel-body" style="font-size:var(--fs-sm);color:var(--t-2);line-height:2;">
          <div>• 会员到店签到后自动进入队列，按技师分组排队</div>
          <div>• 系统按签到顺序叫号，叫号后 3 分钟未到自动跳至队尾</div>
          <div>• 支持手动叫号 / 跳过；跳过 2 次自动标记爽约</div>
          <div>• 叫号通知通过站内信 + 短信双通道推送（消息队列异步发送）</div>
        </div>
      </div>`;
  },

  /* ===== 技师管理 ===== */
  barbers() {
    const list = State.role === 'manager' ? DB.barbers.filter(b => b.store === '国贸店') : DB.barbers;
    const rows = list.map(b => `
      <tr>
        <td><div class="row gap8">
          <div style="width:32px;height:32px;border-radius:50%;background:var(--c-primary-light);
            color:var(--c-primary);display:flex;align-items:center;justify-content:center;font-weight:600;">
            ${b.name[0]}</div><strong>${b.name}</strong></div></td>
        <td>${b.store}</td>
        <td><span class="badge purple">${b.level}</span></td>
        <td>${b.years} 年</td>
        <td>★ ${b.score}</td>
        <td>${b.served} 人次</td>
        <td>${b.today} 单</td>
        <td><strong>¥${b.revenue}</strong></td>
        <td><span class="badge ${b.status==='ON'?'ok':'gray'}">${b.status==='ON'?'在岗':'休息'}</span></td>
        <td>
          <span class="link" onclick="toast('查看 ${b.name} 的排班')">排班</span>
          <span class="link" onclick="toast('编辑技师档案')">编辑</span>
        </td>
      </tr>`).join('');
    return `
      <div class="page-head">
        <div><h2>技师管理</h2><div class="desc">共 ${list.length} 名技师</div></div>
        <div class="row gap8">
          <button class="btn line" onclick="toast('批量排班设置')">📆 排班管理</button>
          <button class="btn pri" onclick="toast('新增技师')">＋ 新增技师</button>
        </div>
      </div>
      <div class="panel"><div class="panel-body">
        <div class="toolbar">
          <input class="search-input grow" placeholder="搜索技师姓名 / 技能标签">
          <select><option>全部职级</option><option>总监</option><option>高级</option><option>中级</option><option>初级</option></select>
          <select><option>全部状态</option><option>在岗</option><option>休息</option></select>
        </div>
        <div style="overflow-x:auto;"><table>
          <thead><tr><th>姓名</th><th>所属门店</th><th>职级</th><th>工龄</th><th>评分</th>
            <th>累计服务</th><th>今日单量</th><th>今日业绩</th><th>状态</th><th>操作</th></tr></thead>
          <tbody>${rows}</tbody></table></div>
        <div class="pager"><span class="hint">共 ${list.length} 条</span><span class="pg active">1</span></div>
      </div></div>`;
  },

  /* ===== 会员管理 ===== */
  members() {
    const rows = DB.members.map(m => `
      <tr>
        <td style="font-family:monospace;font-size:12px;">${m.id}</td>
        <td><strong>${m.name}</strong></td>
        <td>${m.phone}</td>
        <td><span class="badge ${m.level==='钻石'?'purple':m.level==='金卡'?'warn':m.level==='银卡'?'info':'gray'}">${m.level}</span></td>
        <td><strong style="color:var(--c-primary)">${money(m.balance)}</strong></td>
        <td>${m.points}</td>
        <td>${money(m.total)}</td>
        <td>${m.join}</td>
        <td><span class="badge ${m.status==='正常'?'ok':'dang'}">${m.status}</span></td>
        <td>
          <span class="link" onclick="toast('查看 ${m.name} 的消费流水')">流水</span>
          <span class="link" onclick="openRecharge('${m.name}')">充值</span>
        </td>
      </tr>`).join('');
    const totalBalance = DB.members.reduce((s, m) => s + m.balance, 0);
    return `
      <div class="page-head">
        <div><h2>会员管理</h2><div class="desc">共 ${DB.members.length} 名会员 · 储值总额 ${money(totalBalance)}</div></div>
        <div class="row gap8">
          <button class="btn line" onclick="toast('导出会员名单')">⤓ 导出</button>
          <button class="btn pri" onclick="toast('新增会员')">＋ 新增会员</button>
        </div>
      </div>
      <div class="kpis" style="grid-template-columns:repeat(3,1fr)">
        <div class="kpi"><div class="bar" style="background:#FF6B35"></div>
          <div class="label">储值总额</div><div class="value" style="font-size:24px">${money(totalBalance)}</div></div>
        <div class="kpi"><div class="bar" style="background:#22C55E"></div>
          <div class="label">本月新增会员</div><div class="value" style="font-size:24px">86</div>
          <div class="delta up">▲ 12.0%</div></div>
        <div class="kpi"><div class="bar" style="background:#8B5CF6"></div>
          <div class="label">会员复购率</div><div class="value" style="font-size:24px">68.5%</div>
          <div class="delta up">▲ 3.2%</div></div>
      </div>
      <div class="panel"><div class="panel-body">
        <div class="toolbar">
          <input class="search-input grow" placeholder="搜索会员姓名 / 手机号 / 会员编号">
          <select><option>全部等级</option><option>钻石</option><option>金卡</option><option>银卡</option><option>普通</option></select>
          <select><option>全部状态</option><option>正常</option><option>冻结</option></select>
        </div>
        <div style="overflow-x:auto;"><table>
          <thead><tr><th>会员编号</th><th>姓名</th><th>手机号</th><th>等级</th><th>储值余额</th>
            <th>积分</th><th>累计消费</th><th>注册日期</th><th>状态</th><th>操作</th></tr></thead>
          <tbody>${rows}</tbody></table></div>
        <div class="pager"><span class="hint">共 ${DB.members.length} 条</span><span class="pg active">1</span></div>
      </div></div>`;
  },

  /* ===== 门店管理 ===== */
  stores() {
    const rows = DB.stores.map(s => `
      <tr>
        <td><strong>${s.name}</strong></td>
        <td>${s.addr}</td>
        <td>${s.hours}</td>
        <td>${s.barbers} 名</td>
        <td>${s.score ? '★ ' + s.score : '—'}</td>
        <td><span class="badge ${s.status==='营业中'?'ok':'warn'}">${s.status}</span></td>
        <td>
          <span class="link" onclick="toast('编辑门店「${s.name}」')">编辑</span>
          <span class="link" onclick="toast('查看门店运营数据')">数据</span>
        </td>
      </tr>`).join('');
    return `
      <div class="page-head">
        <div><h2>门店管理</h2><div class="desc">共 ${DB.stores.length} 家门店 · 仅系统管理员可见</div></div>
        <button class="btn pri" onclick="toast('新增门店')">＋ 新增门店</button>
      </div>
      <div class="panel"><div class="panel-body">
        <div style="overflow-x:auto;"><table>
          <thead><tr><th>门店名称</th><th>地址</th><th>营业时间</th><th>技师数</th><th>评分</th><th>状态</th><th>操作</th></tr></thead>
          <tbody>${rows}</tbody></table></div>
      </div></div>
      <div class="panel">
        <div class="panel-head"><h3>服务项目配置</h3>
          <button class="btn pri sm" onclick="toast('新增服务项目')">＋ 新增</button></div>
        <div class="panel-body" style="padding-top:0;">
          <div style="overflow-x:auto;"><table>
            <thead><tr><th>项目名称</th><th>分类</th><th>时长</th><th>价格</th><th>状态</th><th>操作</th></tr></thead>
            <tbody>${DB.services.map(v => `<tr>
              <td><strong>${v.name}</strong></td><td>${v.cat}</td><td>${v.dur} 分钟</td>
              <td><strong style="color:var(--c-primary)">¥${v.price}</strong></td>
              <td><span class="badge ${v.status==='上架'?'ok':'gray'}">${v.status}</span></td>
              <td><span class="link" onclick="toast('编辑「${v.name}」')">编辑</span>
                <span class="link" onclick="toast('已${v.status==='上架'?'下架':'上架'}「${v.name}」')">${v.status==='上架'?'下架':'上架'}</span></td>
            </tr>`).join('')}</tbody></table></div>
        </div>
      </div>`;
  },

  /* ===== 服务项目（独立页，权限较低的店长也可进入） ===== */
  services() {
    const rows = DB.services.map(v => `
      <tr>
        <td><strong>${v.name}</strong></td><td>${v.cat}</td><td>${v.dur} 分钟</td>
        <td><strong style="color:var(--c-primary)">¥${v.price}</strong></td>
        <td><span class="badge ${v.status==='上架'?'ok':'gray'}">${v.status}</span></td>
        <td><span class="link" onclick="toast('编辑「${v.name}」')">编辑</span></td>
      </tr>`).join('');
    return `
      <div class="page-head">
        <div><h2>服务项目</h2><div class="desc">共 ${DB.services.length} 个项目</div></div>
        <button class="btn pri" onclick="toast('新增服务项目')">＋ 新增项目</button>
      </div>
      <div class="panel"><div class="panel-body">
        <div class="toolbar">
          <input class="search-input grow" placeholder="搜索项目名称">
          <select><option>全部分类</option><option>剪发</option><option>烫染</option><option>护理</option></select>
        </div>
        <div style="overflow-x:auto;"><table>
          <thead><tr><th>项目名称</th><th>分类</th><th>时长</th><th>价格</th><th>状态</th><th>操作</th></tr></thead>
          <tbody>${rows}</tbody></table></div>
      </div></div>`;
  },

  /* ===== 经营报表 ===== */
  report() {
    const maxV = Math.max(...DB.revenue.values);
    const chart = DB.revenue.values.map((v, i) => `
      <div class="col"><div class="val">${(v/1000).toFixed(1)}k</div>
        <div class="bar" style="height:${Math.round(v/maxV*160)}px"></div>
        <div class="lbl">${DB.revenue.labels[i]}</div></div>`).join('');
    const rank = [...DB.barbers].filter(b => b.store !== '望京店' || State.role === 'admin')
      .sort((a, b) => b.revenue - a.revenue);
    const totalRev = DB.revenue.values.reduce((a, b) => a + b, 0);
    return `
      <div class="page-head">
        <div><h2>经营报表</h2><div class="desc">${State.role==='admin'?'全部门店':'本店'} · 统计周期：本周</div></div>
        <div class="row gap8">
          <select class="btn line" style="height:36px" onchange="toast('切换统计周期')">
            <option>本周</option><option>本月</option><option>本季度</option></select>
          <button class="btn pri" onclick="toast('报表生成中，稍后可下载')">⤓ 导出报表</button>
        </div>
      </div>
      <div class="kpis">
        <div class="kpi"><div class="bar" style="background:#FF6B35"></div>
          <div class="label">周营业额</div><div class="value" style="font-size:24px">${money(totalRev)}</div>
          <div class="delta up">▲ 9.8% 环比上周</div></div>
        <div class="kpi"><div class="bar" style="background:#22C55E"></div>
          <div class="label">客单价</div><div class="value" style="font-size:24px">¥146</div>
          <div class="delta up">▲ 4.2%</div></div>
        <div class="kpi"><div class="bar" style="background:#3B82F6"></div>
          <div class="label">订单总量</div><div class="value" style="font-size:24px">886</div>
          <div class="delta up">▲ 6.5%</div></div>
        <div class="kpi"><div class="bar" style="background:#F59E0B"></div>
          <div class="label">爽约率</div><div class="value" style="font-size:24px">2.3%</div>
          <div class="delta down">▼ 0.4%</div></div>
      </div>
      <div class="panel">
        <div class="panel-head"><h3>营业额趋势</h3><span class="hint">单位：元</span></div>
        <div class="panel-body"><div class="chart" style="height:220px;">${chart}</div></div>
      </div>
      <div class="grid2">
        <div class="panel">
          <div class="panel-head"><h3>技师业绩排行</h3></div>
          <div class="panel-body">
            ${rank.map(b => {
              const pct = Math.round(b.revenue / rank[0].revenue * 100) || 0;
              return `<div style="margin-bottom:14px;">
                <div style="display:flex;justify-content:space-between;font-size:var(--fs-sm);margin-bottom:6px;">
                  <span><strong>${b.name}</strong> <span class="hint">${b.store} · ${b.level}</span></span>
                  <strong>¥${b.revenue}</strong></div>
                <div class="bar-track"><div class="bar-fill" style="width:${pct}%"></div></div>
              </div>`;
            }).join('')}
          </div>
        </div>
        <div class="panel">
          <div class="panel-head"><h3>会员成长</h3></div>
          <div class="panel-body">
            ${DB.serviceMix.map(s => `
              <div style="display:flex;justify-content:space-between;padding:10px 0;border-bottom:1px solid var(--bg-line);font-size:var(--fs-sm);">
                <span><span style="display:inline-block;width:10px;height:10px;border-radius:3px;background:${s.color};margin-right:8px;"></span>${s.name}</span>
                <strong>${s.pct}%</strong></div>`).join('')}
            <div class="mt16 hint">数据来源：预计算日报表 + Redis 缓存，避免实时聚合查询</div>
          </div>
        </div>
      </div>`;
  },

  /* ===== 系统设置 ===== */
  settings() {
    const rows = DB.roles.map(r => `
      <tr>
        <td><strong>${r.name}</strong></td>
        <td><code style="background:var(--bg-page);padding:2px 6px;border-radius:4px;font-size:12px;">${r.code}</code></td>
        <td>${r.members} 人</td>
        <td><span class="badge info">${r.perms}</span></td>
        <td class="hint">${r.desc}</td>
        <td><span class="link" onclick="toast('配置「${r.name}」权限')">配置权限</span></td>
      </tr>`).join('');
    return `
      <div class="page-head">
        <div><h2>系统设置</h2><div class="desc">角色权限与账号管理 · 仅系统管理员可见</div></div>
        <button class="btn pri" onclick="toast('新增角色')">＋ 新增角色</button>
      </div>
      <div class="panel">
        <div class="panel-head"><h3>角色与权限（RBAC）</h3></div>
        <div class="panel-body" style="padding-top:0;">
          <div style="overflow-x:auto;"><table>
            <thead><tr><th>角色名称</th><th>角色代码</th><th>成员数</th><th>数据范围</th><th>说明</th><th>操作</th></tr></thead>
            <tbody>${rows}</tbody></table></div>
        </div>
      </div>
      <div class="grid2">
        <div class="panel">
          <div class="panel-head"><h3>权限矩阵</h3></div>
          <div class="panel-body" style="padding-top:0;">
            <div style="overflow-x:auto;"><table>
              <thead><tr><th>功能模块</th><th>管理员</th><th>店长</th><th>技师</th></tr></thead>
              <tbody>
                <tr><td>数据看板</td><td>✓</td><td>✓</td><td>—</td></tr>
                <tr><td>预约管理</td><td>✓</td><td>✓（本店）</td><td>—</td></tr>
                <tr><td>排队叫号</td><td>✓</td><td>✓</td><td>✓</td></tr>
                <tr><td>技师管理</td><td>✓</td><td>✓（本店）</td><td>—</td></tr>
                <tr><td>会员管理</td><td>✓</td><td>✓</td><td>—</td></tr>
                <tr><td>门店管理</td><td>✓</td><td>—</td><td>—</td></tr>
                <tr><td>经营报表</td><td>✓</td><td>✓（本店）</td><td>—</td></tr>
                <tr><td>系统设置</td><td>✓</td><td>—</td><td>—</td></tr>
              </tbody></table></div>
          </div>
        </div>
        <div class="panel">
          <div class="panel-head"><h3>系统参数</h3></div>
          <div class="panel-body" style="font-size:var(--fs-sm);">
            <div style="display:flex;justify-content:space-between;padding:10px 0;border-bottom:1px solid var(--bg-line);">
              <span>预约提前天数</span><strong>7 天</strong></div>
            <div style="display:flex;justify-content:space-between;padding:10px 0;border-bottom:1px solid var(--bg-line);">
              <span>免费取消时限</span><strong>到店前 2 小时</strong></div>
            <div style="display:flex;justify-content:space-between;padding:10px 0;border-bottom:1px solid var(--bg-line);">
              <span>叫号保留时长</span><strong>3 分钟</strong></div>
            <div style="display:flex;justify-content:space-between;padding:10px 0;border-bottom:1px solid var(--bg-line);">
              <span>会员默认折扣</span><strong>9.5 折</strong></div>
            <div style="display:flex;justify-content:space-between;padding:10px 0;">
              <span>叫号通知方式</span><strong>站内信 + 短信</strong></div>
            <button class="btn line mt16" style="width:100%" onclick="toast('参数已保存')">保存设置</button>
          </div>
        </div>
      </div>`;
  }
};

/* ---------------- 弹窗 ---------------- */
function openModal(title, bodyHtml, footHtml) {
  $('modal').innerHTML = `
    <div class="modal-head"><h3>${title}</h3><span class="x" onclick="closeModal()">×</span></div>
    <div class="modal-body">${bodyHtml}</div>
    <div class="modal-foot">${footHtml || '<button class="btn line" onclick="closeModal()">关闭</button>'}</div>`;
  $('modal-mask').classList.add('show');
}
function closeModal() { $('modal-mask').classList.remove('show'); }

function openDetail(id) {
  const a = DB.appointments.find(x => x.id === id);
  if (!a) return;
  openModal('预约详情', `
    <div style="line-height:2.2;font-size:var(--fs-md);">
      <div style="display:flex;justify-content:space-between;"><span class="hint">预约编号</span><span>${a.id}</span></div>
      <div style="display:flex;justify-content:space-between;"><span class="hint">会员</span><span>${a.member}（${a.phone}）</span></div>
      <div style="display:flex;justify-content:space-between;"><span class="hint">门店</span><span>${a.store}</span></div>
      <div style="display:flex;justify-content:space-between;"><span class="hint">技师</span><span>${a.barber}</span></div>
      <div style="display:flex;justify-content:space-between;"><span class="hint">服务项目</span><span>${a.service}</span></div>
      <div style="display:flex;justify-content:space-between;"><span class="hint">预约时间</span><span>${a.time}</span></div>
      <div style="display:flex;justify-content:space-between;"><span class="hint">状态</span>
        <span class="badge ${STATUS[a.status].c}">${STATUS[a.status].t}</span></div>
      <div style="display:flex;justify-content:space-between;"><span class="hint">金额</span>
        <strong style="color:var(--c-primary)">¥${a.amount}</strong></div>
    </div>`,
    `<button class="btn line" onclick="closeModal()">关闭</button>
     <button class="btn pri" onclick="toast('操作成功');closeModal()">确认操作</button>`);
}
function openRecharge(name) {
  openModal('会员充值', `
    <div class="field"><label>会员</label><input value="${name}" disabled></div>
    <div class="field"><label>充值金额</label>
      <select><option>¥200（送 ¥20）</option><option>¥500（送 ¥80）</option>
        <option>¥1000（送 ¥200）</option><option>¥2000（送 ¥500）</option></select></div>
    <div class="field"><label>支付方式</label>
      <select><option>现金</option><option>微信</option><option>支付宝</option><option>POS 刷卡</option></select></div>`,
    `<button class="btn line" onclick="closeModal()">取消</button>
     <button class="btn pri" onclick="toast('充值成功');closeModal()">确认充值</button>`);
}
$('modal-mask').addEventListener('click', e => { if (e.target.id === 'modal-mask') closeModal(); });

/* ---------------- 渲染 ---------------- */
function render() {
  const item = MENUS.find(m => m.key === State.page);
  if (item) {
    $('crumb').innerHTML = `${item.name}${State.role === 'manager' ? '<span class="sub">（门店店长视角）</span>' : ''}`;
  }
  const fn = Pages[State.page];
  $('content').innerHTML = fn ? fn() : `<div class="empty"><div class="ico">🚧</div>页面开发中</div>`;
}
