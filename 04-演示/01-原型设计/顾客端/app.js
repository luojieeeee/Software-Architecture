/* =========================================================
   剪爱 · 顾客端原型 · 单页路由与页面渲染
   纯原生 JS，无依赖，可直接在浏览器打开 index.html
   ========================================================= */

/* ---------------- 模拟数据 ---------------- */
const DB = {
  stores: [
    { id: 1, name: '剪爱沙龙·国贸店', dist: '1.2km', score: 4.9, tags: ['可预约', '连锁直营'],
      addr: '朝阳区建国门外大街1号 国贸商城 B1-08', hours: '10:00 - 22:00', phone: '010-8888-1234',
      cover: 'linear-gradient(135deg,#FF6B35,#FF9F68)' },
    { id: 2, name: '剪爱沙龙·三里屯店', dist: '2.8km', score: 4.7, tags: ['可预约'],
      addr: '朝阳区三里屯路19号院 通盈中心 3F', hours: '10:00 - 23:00', phone: '010-8888-5678',
      cover: 'linear-gradient(135deg,#7C3AED,#A78BFA)' },
    { id: 3, name: '剪爱沙龙·望京店', dist: '4.1km', score: 4.8, tags: ['可预约', '新店'],
      addr: '朝阳区望京SOHO T3 商业裙楼 2F', hours: '10:00 - 21:30', phone: '010-8888-9012',
      cover: 'linear-gradient(135deg,#0EA5E9,#38BDF8)' }
  ],
  barbers: [
    { id: 11, name: '陈默', years: 8, score: 4.9, served: 3260, skills: ['精剪', '造型设计', '男士短发'], initial: '陈' },
    { id: 12, name: '林悦', years: 6, score: 4.8, served: 2140, skills: ['烫染', '色彩', '女士长发'], initial: '林' },
    { id: 13, name: '王铮', years: 12, score: 5.0, served: 4800, skills: ['精剪', '头皮护理', '总监级'], initial: '王' }
  ],
  services: [
    { id: 21, name: '洗剪吹', dur: 45, price: 88 },
    { id: 22, name: '精剪（设计款）', dur: 60, price: 168 },
    { id: 23, name: '烫发', dur: 150, price: 588 },
    { id: 24, name: '染发', dur: 120, price: 468 },
    { id: 25, name: '头皮护理', dur: 60, price: 288 }
  ],
  appointments: [
    { id: 301, store: '剪爱沙龙·国贸店', barber: '陈默', service: '精剪（设计款）',
      time: '2026-10-12 14:00', status: 'PENDING', amount: 168 },
    { id: 302, store: '剪爱沙龙·三里屯店', barber: '林悦', service: '烫发',
      time: '2026-10-10 10:00', status: 'CONFIRMED', amount: 588 },
    { id: 303, store: '剪爱沙龙·国贸店', barber: '王铮', service: '洗剪吹',
      time: '2026-10-05 16:30', status: 'COMPLETED', amount: 88 },
    { id: 304, store: '剪爱沙龙·望京店', barber: '陈默', service: '染发',
      time: '2026-09-28 15:00', status: 'CANCELED', amount: 468 }
  ],
  member: { name: '张小剪', level: '金卡会员', balance: 328.00, points: 1860, discount: 0.88,
            nextLevel: 500, totalRecharge: 1500 },
  recharge: [ {amt:200,bonus:20},{amt:500,bonus:80},{amt:1000,bonus:200},{amt:2000,bonus:500} ],
  records: [
    { t: '2026-10-05 16:32', d: '洗剪吹 - 国贸店', amt: -88.00 },
    { t: '2026-09-20 11:05', d: '会员充值', amt: 520.00 },
    { t: '2026-09-12 14:20', d: '烫发 - 三里屯店', amt: -588.00 }
  ]
};

const STATUS_MAP = {
  PENDING:   { text: '待确认', cls: 'warn' },
  CONFIRMED: { text: '已确认', cls: 'info' },
  IN_SERVICE:{ text: '服务中', cls: 'ok' },
  COMPLETED: { text: '已完成', cls: 'gray' },
  CANCELED:  { text: '已取消', cls: 'gray' },
  NO_SHOW:   { text: '已爽约', cls: 'dang' }
};

/* ---------------- 状态 ---------------- */
const State = {
  stack: ['home'],
  booking: { barberId: null, serviceId: null, dateOffset: 1, slot: null },
  order: { payMethod: 'balance' }
};

const app = document.getElementById('app');

/* ---------------- 工具 ---------------- */
function toast(msg) {
  const t = document.getElementById('toast');
  t.textContent = msg; t.classList.add('show');
  clearTimeout(t._timer);
  t._timer = setTimeout(() => t.classList.remove('show'), 1500);
}
function go(route, push = true) {
  if (push) State.stack.push(route);
  render();
  const sc = document.querySelector('.screen'); if (sc) sc.scrollTop = 0;
}
function back() { if (State.stack.length > 1) { State.stack.pop(); render(); } }
function cur() { return State.stack[State.stack.length - 1]; }

/* 简易路由解析：home / store:1 / barber:11 / booking:11 / order / appointments / member / profile */
function base(r) { return r.split(':')[0]; }
function param(r) { const p = r.split(':'); return p[1] ? Number(p[1]) : null; }

/* ---------------- 共享片段 ---------------- */
function statusBarNav(title, showBack = true, rightHtml = '') {
  return `<div class="navbar">
    ${showBack ? '<div class="back" onclick="back()">‹</div>' : '<div style="width:28px"></div>'}
    <div class="title">${title}</div>
    ${rightHtml || '<div style="width:28px"></div>'}
  </div>`;
}
function tabbar(active) {
  const tabs = [['home','首页','⌂'],['appointments','预约','▤'],['member','会员','▣'],['profile','我的','☺']];
  return `<div class="tabbar">${tabs.map(([r,n,i]) =>
    `<div class="tab ${active===r?'active':''}" onclick="go('${r}')">
       <span class="ico">${i}</span><span>${n}</span></div>`).join('')}</div>`;
}
function qs(sel, idx) { return document.querySelectorAll(sel)[idx]; }

/* =========================================================
   页面渲染
   ========================================================= */
const Pages = {

  /* ---------- P1 首页 ---------- */
  home() {
    const quick = [['预约','📅','appointments'],['洗剪吹','✂️','store:1'],
                   ['烫染','🎨','store:2'],['会员','💳','member']];
    return `
      <div class="screen">
        <div style="background:var(--bg-card);padding:0 var(--sp-4) var(--sp-4);">
          <div class="between" style="padding:var(--sp-2) 0;">
            <div class="row" style="gap:6px;font-size:var(--fs-md);font-weight:600;">
              <span>📍</span><span>北京 · 国贸</span><span style="font-size:var(--fs-xs);color:var(--t-3)">▾</span>
            </div>
            <div style="width:26px;height:26px;background:var(--c-primary-light);border-radius:50%;
              display:flex;align-items:center;justify-content:center;font-size:14px;">🔔</div>
          </div>
          <div onclick="toast('搜索：门店 / 技师 / 服务')" style="height:40px;background:var(--bg-page);
            border-radius:20px;display:flex;align-items:center;padding:0 16px;color:var(--t-3);
            font-size:var(--fs-sm);gap:8px;">🔍 搜索门店 / 技师 / 服务项目</div>
          <div style="background:linear-gradient(135deg,var(--c-primary),#FF9F68);border-radius:var(--r-m);
            padding:var(--sp-4);margin-top:var(--sp-4);color:#fff;">
            <div style="font-size:var(--fs-lg);font-weight:700;">新客首单 8 折</div>
            <div style="font-size:var(--fs-sm);opacity:.9;margin-top:4px;">在线预约免排队，到店即享服务</div>
            <div onclick="go('store:1')" style="display:inline-flex;margin-top:10px;background:#fff;
              color:var(--c-primary);padding:6px 16px;border-radius:14px;font-size:var(--fs-sm);
              font-weight:600;">立即预约 ›</div>
          </div>
        </div>

        <div style="display:grid;grid-template-columns:repeat(4,1fr);gap:var(--sp-2);
          padding:var(--sp-4);">
          ${quick.map(([t,i,r]) => `
            <div onclick="go('${r}')" style="background:var(--bg-card);border-radius:var(--r-m);
              padding:var(--sp-3) 0;display:flex;flex-direction:column;align-items:center;gap:6px;
              box-shadow:var(--sh-1);cursor:pointer;">
              <span style="font-size:22px;">${i}</span>
              <span style="font-size:var(--fs-xs);color:var(--t-2);">${t}</span>
            </div>`).join('')}
        </div>

        <div style="padding:var(--sp-2) var(--sp-4) var(--sp-2);font-size:var(--fs-md);
          font-weight:600;" class="between"><span>附近门店</span>
          <span class="muted" style="font-weight:400">综合排序 ▾</span></div>

        ${DB.stores.map(s => `
          <div class="card" style="padding:0;overflow:hidden;cursor:pointer;" onclick="go('store:${s.id}')">
            <div style="height:110px;background:${s.cover};position:relative;">
              <div style="position:absolute;left:12px;bottom:10px;color:#fff;font-size:var(--fs-lg);
                font-weight:700;text-shadow:0 1px 4px rgba(0,0,0,.3);">${s.name}</div>
            </div>
            <div style="padding:var(--sp-3) var(--sp-4);">
              <div class="row" style="gap:8px;margin-bottom:8px;">
                <span style="color:#F59E0B;font-weight:600;font-size:var(--fs-sm);">★ ${s.score}</span>
                <span class="muted">${s.dist}</span>
                ${s.tags.map(t => `<span class="tag info">${t}</span>`).join('')}
              </div>
              <div class="muted" style="font-size:var(--fs-xs);">${s.addr}</div>
            </div>
          </div>`).join('')}
        <div style="height:12px"></div>
      </div>
      ${tabbar('home')}`;
  },

  /* ---------- P2 门店详情 ---------- */
  store() {
    const s = DB.stores.find(x => x.id === param(cur())) || DB.stores[0];
    const tab = State.storeTab || 'service';
    const body = tab === 'service'
      ? DB.services.map(v => `
          <div class="between" style="padding:var(--sp-3) 0;border-bottom:1px solid var(--bg-line);">
            <div><div style="font-size:var(--fs-md);font-weight:500;">${v.name}</div>
              <div class="muted" style="font-size:var(--fs-xs);margin-top:2px;">约 ${v.dur} 分钟</div></div>
            <div class="row" style="gap:12px;">
              <span class="price">¥${v.price}</span>
              <span class="btn-sm pri" onclick="startBooking(${v.id})">预约</span>
            </div>
          </div>`).join('')
      : tab === 'barber'
      ? DB.barbers.map(b => `
          <div class="row" style="gap:12px;padding:var(--sp-3) 0;border-bottom:1px solid var(--bg-line);
            cursor:pointer;" onclick="go('barber:${b.id}')">
            <div style="width:48px;height:48px;border-radius:50%;background:var(--c-primary-light);
              color:var(--c-primary);display:flex;align-items:center;justify-content:center;
              font-weight:700;font-size:var(--fs-lg);flex-shrink:0;">${b.initial}</div>
            <div style="flex:1;">
              <div class="row" style="gap:8px;"><strong>${b.name}</strong>
                <span class="muted" style="font-size:var(--fs-xs);">${b.years}年经验 · 服务${b.served}人次</span></div>
              <div class="row" style="gap:6px;margin-top:6px;flex-wrap:wrap;">
                ${b.skills.map(k => `<span class="tag gray">${k}</span>`).join('')}</div>
            </div>
            <span style="color:#F59E0B;font-size:var(--fs-sm);font-weight:600;">★${b.score}</span>
          </div>`).join('')
      : `<div class="muted" style="text-align:center;padding:40px 0;font-size:var(--fs-sm);">
          暂无评价，快去体验后评价吧～</div>`;

    return `
      ${statusBarNav('门店详情')}
      <div class="screen">
        <div style="height:160px;background:${s.cover};"></div>
        <div class="card" style="margin-top:-24px;position:relative;">
          <div class="between">
            <div style="font-size:var(--fs-xl);font-weight:700;">${s.name}</div>
            <div style="color:#F59E0B;font-weight:700;">★ ${s.score}</div>
          </div>
          <div class="divider"></div>
          <div class="row" style="gap:8px;font-size:var(--fs-sm);color:var(--t-2);margin-bottom:10px;">
            <span>🕙 ${s.hours}</span>
          </div>
          <div class="row" style="gap:8px;font-size:var(--fs-sm);color:var(--t-2);align-items:flex-start;">
            <span>📍</span><span style="flex:1;">${s.addr}</span>
            <span class="btn-sm line" onclick="toast('已唤起地图导航')">导航</span>
          </div>
          <div class="row" style="gap:8px;margin-top:10px;">
            <span class="btn-sm line" style="flex:1" onclick="toast('拨号 ${s.phone}')">📞 电话咨询</span>
            <span class="btn-sm pri" style="flex:1" onclick="go('barber:11')">选技师预约</span>
          </div>
        </div>

        <div class="card">
          <div class="row" style="gap:0;border-bottom:1px solid var(--bg-line);">
            ${[['service','服务项目'],['barber','技师团队'],['review','评价']].map(([k,t]) => `
              <div onclick="State.storeTab='${k}';render()" style="flex:1;text-align:center;padding:10px 0;
                font-size:var(--fs-md);font-weight:${tab===k?'700':'400'};
                color:${tab===k?'var(--c-primary)':'var(--t-2)'};
                border-bottom:2px solid ${tab===k?'var(--c-primary)':'transparent'};
                cursor:pointer;">${t}</div>`).join('')}
          </div>
          <div style="margin-top:var(--sp-2);">${body}</div>
        </div>
        <div style="height:16px"></div>
      </div>`;
  },

  /* ---------- P3 技师详情 ---------- */
  barber() {
    const b = DB.barbers.find(x => x.id === param(cur())) || DB.barbers[0];
    const days = ['今天','明天','10-13','10-14','10-15','10-16','10-17'];
    const off = State.booking.dateOffset;
    const slots = ['10:00','11:00','13:00','14:00','15:00','16:00','17:00','18:00','19:00','20:00'];
    const busy = [1,4,7]; // 模拟已占用
    return `
      ${statusBarNav('技师详情')}
      <div class="screen">
        <div class="card">
          <div class="row" style="gap:14px;">
            <div style="width:64px;height:64px;border-radius:50%;background:var(--c-primary-light);
              color:var(--c-primary);display:flex;align-items:center;justify-content:center;
              font-weight:700;font-size:26px;">${b.initial}</div>
            <div style="flex:1;">
              <div class="row" style="gap:8px;"><span style="font-size:var(--fs-xl);font-weight:700;">${b.name}</span>
                <span class="tag ok">已认证</span></div>
              <div class="muted" style="margin-top:4px;font-size:var(--fs-sm);">
                ${b.years}年经验 · 服务 ${b.served} 人次</div>
              <div class="row" style="gap:6px;margin-top:8px;flex-wrap:wrap;">
                ${b.skills.map(k => `<span class="tag gray">${k}</span>`).join('')}</div>
            </div>
          </div>
        </div>

        <div class="card">
          <div class="between" style="margin-bottom:var(--sp-3);">
            <strong style="font-size:var(--fs-md);">选择日期</strong>
            <span class="muted">★ ${b.score} 分</span>
          </div>
          <div style="display:flex;gap:8px;overflow-x:auto;padding-bottom:6px;">
            ${days.map((d,i) => `
              <div onclick="State.booking.dateOffset=${i};render()"
                style="flex-shrink:0;width:56px;padding:8px 0;border-radius:var(--r-s);text-align:center;
                cursor:pointer;background:${off===i?'var(--c-primary)':'var(--bg-page)'};
                color:${off===i?'#fff':'var(--t-2)'};">
                <div style="font-size:var(--fs-sm);font-weight:600;">${d}</div>
                <div style="font-size:10px;opacity:.8;margin-top:2px;">${busy.length}个可约</div>
              </div>`).join('')}
          </div>
          <div class="divider"></div>
          <strong style="font-size:var(--fs-md);">可约时段</strong>
          <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:8px;margin-top:var(--sp-3);">
            ${slots.map((s,i) => {
              const disabled = busy.includes(i);
              return `<div ${disabled?'':'onclick="startBooking(null, s)"'}
                style="text-align:center;padding:9px 0;border-radius:var(--r-s);font-size:var(--fs-sm);
                ${disabled?'background:var(--bg-line);color:var(--t-4);cursor:not-allowed;'
                :'border:1px solid var(--c-primary);color:var(--c-primary);cursor:pointer;'}">${s}</div>`;
            }).join('')}
          </div>
          <div class="muted" style="font-size:var(--fs-xs);margin-top:10px;">
            灰色为已被预约；选择时段后进入预约确认</div>
        </div>
        <div style="height:16px"></div>
      </div>`;
  },

  /* ---------- P4 预约选时 ---------- */
  booking() {
    const bId = param(cur()) || State.booking.barberId || 11;
    const b = DB.barbers.find(x => x.id === bId) || DB.barbers[0];
    State.booking.barberId = b.id;
    const svc = State.booking.serviceId;
    const sel = DB.services.find(v => v.id === svc);
    const slot = State.booking.slot;
    const days = ['今天','明天','10-13','10-14'];
    const off = State.booking.dateOffset;
    const slots = ['10:00','11:00','13:00','14:00','15:00','16:00','17:00','18:00'];
    const busy = [0,3,6];
    const total = sel ? sel.price : 0;
    const dur = sel ? sel.dur : 0;
    const canNext = sel && slot;
    return `
      ${statusBarNav('预约')}
      <div class="screen" style="padding-bottom:70px;">
        <div class="card">
          <div class="row" style="gap:10px;">
            <div style="width:40px;height:40px;border-radius:50%;background:var(--c-primary-light);
              color:var(--c-primary);display:flex;align-items:center;justify-content:center;
              font-weight:700;">${b.initial}</div>
            <div><strong>${b.name}</strong>
              <div class="muted" style="font-size:var(--fs-xs);">剪爱沙龙·国贸店 · ${b.years}年经验</div></div>
          </div>
        </div>

        <div class="card">
          <strong style="font-size:var(--fs-md);">1. 选择服务项目</strong>
          <div style="margin-top:var(--sp-3);">
            ${DB.services.map(v => `
              <div onclick="State.booking.serviceId=${v.id};render()"
                style="display:flex;align-items:center;gap:10px;padding:10px;border-radius:var(--r-s);
                margin-bottom:8px;cursor:pointer;border:1.5px solid ${svc===v.id?'var(--c-primary)':'var(--bg-line)'};
                background:${svc===v.id?'var(--c-primary-light)':'#fff'};">
                <div style="width:18px;height:18px;border-radius:50%;flex-shrink:0;
                  border:2px solid ${svc===v.id?'var(--c-primary)':'var(--t-4)'};
                  background:${svc===v.id?'var(--c-primary)':'#fff'};"></div>
                <div style="flex:1;"><div style="font-size:var(--fs-md);">${v.name}</div>
                  <div class="muted" style="font-size:var(--fs-xs);">约 ${v.dur} 分钟</div></div>
                <span class="price">¥${v.price}</span>
              </div>`).join('')}
          </div>
        </div>

        <div class="card">
          <strong style="font-size:var(--fs-md);">2. 选择到店时间</strong>
          <div style="display:flex;gap:8px;overflow-x:auto;padding:var(--sp-3) 0 6px;">
            ${days.map((d,i) => `
              <div onclick="State.booking.dateOffset=${i};State.booking.slot=null;render()"
                style="flex-shrink:0;padding:7px 16px;border-radius:14px;font-size:var(--fs-sm);cursor:pointer;
                background:${off===i?'var(--c-primary)':'var(--bg-page)'};
                color:${off===i?'#fff':'var(--t-2)'};">${d}</div>`).join('')}
          </div>
          <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:8px;margin-top:var(--sp-2);">
            ${slots.map((s,i) => {
              const disabled = busy.includes(i);
              const active = slot === s;
              return `<div ${disabled?'':`onclick="State.booking.slot='${s}';render()"`}
                style="text-align:center;padding:9px 0;border-radius:var(--r-s);font-size:var(--fs-sm);
                ${disabled?'background:var(--bg-line);color:var(--t-4);cursor:not-allowed;'
                : active ? 'background:var(--c-primary);color:#fff;cursor:pointer;'
                : 'border:1px solid var(--c-primary);color:var(--c-primary);cursor:pointer;'}">${s}</div>`;
            }).join('')}
          </div>
        </div>
        <div style="height:16px"></div>
      </div>
      <div class="actionbar">
        <div style="flex:1;">
          <div class="muted" style="font-size:var(--fs-xs);">合计 ${dur} 分钟</div>
          <div class="price" style="font-size:var(--fs-xl);">¥${total}</div>
        </div>
        <div class="btn ${canNext?'':'disabled'}" style="width:140px;"
          onclick="${canNext?`State.order.payMethod='balance';go('order')`:`toast('请先选择服务与时段')`}">下一步</div>
      </div>`;
  },

  /* ---------- P5 确认订单 ---------- */
  order() {
    const b = DB.barbers.find(x => x.id === State.booking.barberId) || DB.barbers[0];
    const svc = DB.services.find(v => v.id === State.booking.serviceId) || DB.services[1];
    const slot = State.booking.slot || '14:00';
    const days = ['今天','明天','10-13','10-14'];
    const dateStr = days[State.booking.dateOffset] || '明天';
    const orig = svc.price;
    const discount = DB.member.discount;
    const pay = Math.round(orig * discount * 100) / 100;
    const save = Math.round((orig - pay) * 100) / 100;
    const enough = DB.member.balance >= pay;
    const pm = State.order.payMethod;
    const methods = [
      ['balance', '储值余额', `¥${DB.member.balance.toFixed(2)}`, enough],
      ['wechat', '微信支付', '', true],
      ['alipay', '支付宝', '', true]
    ];
    return `
      ${statusBarNav('确认订单')}
      <div class="screen" style="padding-bottom:80px;">
        <div class="card">
          <div class="between" style="margin-bottom:var(--sp-3);">
            <strong style="font-size:var(--fs-md);">预约信息</strong>
            <span class="tag ok">可预约</span>
          </div>
          ${[['门店','剪爱沙龙·国贸店'],['技师',b.name],['服务项目',svc.name],
             ['服务时长',`${svc.dur} 分钟`],['到店时间',`${dateStr} ${slot}`]]
            .map(([k,v]) => `<div class="between" style="padding:6px 0;font-size:var(--fs-sm);">
              <span class="muted">${k}</span><span style="color:var(--t-1);">${v}</span></div>`).join('')}
        </div>

        <div class="card">
          <strong style="font-size:var(--fs-md);">支付方式</strong>
          <div style="margin-top:var(--sp-3);">
            ${methods.map(([k, name, extra, ok]) => `
              <div onclick="${ok?`State.order.payMethod='${k}';render()`:`toast('余额不足，请先充值')`}"
                style="display:flex;align-items:center;gap:10px;padding:12px;border-radius:var(--r-s);
                margin-bottom:8px;cursor:${ok?'pointer':'not-allowed'};
                border:1.5px solid ${pm===k&&ok?'var(--c-primary)':'var(--bg-line)'};
                background:${!ok?'#FAFAFA':pm===k?'var(--c-primary-light)':'#fff'};
                opacity:${ok?1:.55};">
                <div style="width:18px;height:18px;border-radius:50%;flex-shrink:0;
                  border:2px solid ${pm===k&&ok?'var(--c-primary)':'var(--t-4)'};
                  background:${pm===k&&ok?'var(--c-primary)':'#fff'};"></div>
                <span style="flex:1;font-size:var(--fs-md);">${name}</span>
                <span class="muted" style="font-size:var(--fs-sm);">${extra}${!ok?'（不足）':''}</span>
              </div>`).join('')}
          </div>
          ${!enough ? `<div class="tag dang" style="margin-top:4px;"
            onclick="go('member')">余额不足，去充值 ›</div>` : ''}
        </div>

        <div class="card">
          <div class="between" style="font-size:var(--fs-sm);padding:4px 0;">
            <span class="muted">服务原价</span><span>¥${orig.toFixed(2)}</span></div>
          <div class="between" style="font-size:var(--fs-sm);padding:4px 0;">
            <span class="muted">会员折扣（${(discount*10).toFixed(1)}折）</span>
            <span style="color:var(--c-primary);">-¥${save.toFixed(2)}</span></div>
          <div class="divider"></div>
          <div class="between"><strong>实付金额</strong>
            <span class="price" style="font-size:var(--fs-xl);">¥${pay.toFixed(2)}</span></div>
        </div>
        <div style="height:16px"></div>
      </div>
      <div class="actionbar">
        <div style="flex:1;"><div class="muted" style="font-size:var(--fs-xs);">实付</div>
          <div class="price" style="font-size:var(--fs-xl);">¥${pay.toFixed(2)}</div></div>
        <div class="btn" style="width:140px;"
          onclick="toast('支付成功，已生成预约');setTimeout(()=>{State.stack=['appointments'];render()},900)">
          确认支付</div>
      </div>`;
  },

  /* ---------- P6 我的预约 ---------- */
  appointments() {
    const tab = State.apptTab || 'all';
    const filters = [['all','全部'],['PENDING','待确认'],['CONFIRMED','已确认'],['COMPLETED','已完成']];
    const list = tab === 'all' ? DB.appointments : DB.appointments.filter(a => a.status === tab);
    const body = list.length ? list.map(a => {
      const st = STATUS_MAP[a.status];
      let actions = '';
      if (a.status === 'PENDING') actions = `<span class="btn-sm gray" onclick="toast('已取消预约')">取消预约</span>`;
      else if (a.status === 'CONFIRMED') actions = `<span class="btn-sm line" onclick="toast('当前前方 2 位，预计等待 25 分钟')">查看排队</span>
        <span class="btn-sm gray" onclick="toast('已取消预约')">取消</span>`;
      else if (a.status === 'COMPLETED') actions = `<span class="btn-sm line" onclick="toast('评价功能开发中')">评价</span>
        <span class="btn-sm pri" onclick="go('store:1')">再次预约</span>`;
      else actions = `<span class="btn-sm pri" onclick="go('store:1')">再次预约</span>`;
      return `
        <div class="card">
          <div class="between" style="margin-bottom:10px;">
            <strong style="font-size:var(--fs-md);">${a.store}</strong>
            <span class="tag ${st.cls}">${st.text}</span>
          </div>
          <div class="muted" style="font-size:var(--fs-sm);line-height:1.9;">
            <div>💇 技师：${a.barber}</div>
            <div>✂️ 项目：${a.service}</div>
            <div>🕐 时间：${a.time}</div>
          </div>
          <div class="divider" style="margin:var(--sp-3) 0;"></div>
          <div class="between">
            <span class="price">¥${a.amount}</span>
            <div class="row" style="gap:8px;">${actions}</div>
          </div>
        </div>`;
    }).join('')
    : `<div style="text-align:center;padding:70px 0;">
         <div style="font-size:44px;">📋</div>
         <div class="muted" style="margin-top:12px;">暂无相关预约</div>
         <div class="btn-sm pri" style="margin-top:14px;display:inline-flex;" onclick="go('home')">去预约</div>
       </div>`;
    return `
      <div style="background:var(--bg-card);padding:0 var(--sp-4);">
        <div style="font-size:var(--fs-xl);font-weight:700;padding:6px 0 12px;">我的预约</div>
        <div class="row" style="gap:0;border-bottom:1px solid var(--bg-line);">
          ${filters.map(([k,t]) => `
            <div onclick="State.apptTab='${k}';render()" style="flex:1;text-align:center;padding:10px 0;
              font-size:var(--fs-sm);font-weight:${tab===k?'700':'400'};
              color:${tab===k?'var(--c-primary)':'var(--t-2)'};
              border-bottom:2px solid ${tab===k?'var(--c-primary)':'transparent'};
              cursor:pointer;">${t}</div>`).join('')}
        </div>
      </div>
      <div class="screen">${body}<div style="height:12px"></div></div>
      ${tabbar('appointments')}`;
  },

  /* ---------- P7 会员中心 ---------- */
  member() {
    const m = DB.member;
    const pct = Math.min(100, Math.round(m.totalRecharge / m.nextLevel * 100));
    return `
      <div class="screen" style="background:var(--bg-page);">
        <div style="background:linear-gradient(135deg,#1F2937,#374151);padding:var(--sp-4);
          color:#fff;border-radius:0 0 var(--r-l) var(--r-l);">
          <div class="between">
            <div class="row" style="gap:10px;">
              <div style="width:44px;height:44px;border-radius:50%;background:var(--c-primary);
                display:flex;align-items:center;justify-content:center;font-weight:700;">张</div>
              <div><div style="font-size:var(--fs-lg);font-weight:600;">${m.name}</div>
                <div style="font-size:var(--fs-xs);color:#FCD34D;margin-top:2px;">👑 ${m.level}</div></div>
            </div>
            <span class="btn-sm" style="background:rgba(255,255,255,.2);color:#fff;"
              onclick="toast('会员权益说明')">权益说明</span>
          </div>
          <div class="row" style="gap:0;margin-top:var(--sp-4);text-align:center;">
            <div style="flex:1;"><div style="font-size:var(--fs-2xl);font-weight:700;">
              ${m.balance.toFixed(2)}</div><div style="font-size:var(--fs-xs);opacity:.75;margin-top:2px;">储值余额(元)</div></div>
            <div style="width:1px;background:rgba(255,255,255,.2);height:36px;"></div>
            <div style="flex:1;"><div style="font-size:var(--fs-2xl);font-weight:700;">${m.points}</div>
              <div style="font-size:var(--fs-xs);opacity:.75;margin-top:2px;">积分</div></div>
          </div>
          <div style="margin-top:var(--sp-4);">
            <div class="between" style="font-size:var(--fs-xs);opacity:.8;">
              <span>距升级还差 ¥${m.nextLevel - m.totalRecharge}</span><span>${pct}%</span></div>
            <div style="height:6px;background:rgba(255,255,255,.2);border-radius:3px;margin-top:6px;">
              <div style="width:${pct}%;height:100%;background:var(--c-primary);border-radius:3px;"></div></div>
          </div>
        </div>

        <div class="card">
          <strong style="font-size:var(--fs-md);">充值优惠</strong>
          <div style="display:grid;grid-template-columns:repeat(2,1fr);gap:10px;margin-top:var(--sp-3);">
            ${DB.recharge.map(r => `
              <div onclick="toast('充值 ¥${r.amt} 送 ¥${r.bonus}')"
                style="border:1.5px solid var(--c-primary-light);border-radius:var(--r-s);padding:12px;
                text-align:center;cursor:pointer;background:#FFFBF9;">
                <div class="price" style="font-size:var(--fs-lg);">¥${r.amt}</div>
                <div style="font-size:var(--fs-xs);color:var(--c-primary);margin-top:4px;">送 ¥${r.bonus}</div>
              </div>`).join('')}
          </div>
        </div>

        <div class="card">
          <div class="between"><strong style="font-size:var(--fs-md);">消费记录</strong>
            <span class="muted" style="font-size:var(--fs-xs);">全部 ›</span></div>
          <div style="margin-top:var(--sp-2);">
            ${DB.records.map(r => `
              <div class="between" style="padding:10px 0;border-bottom:1px solid var(--bg-line);">
                <div><div style="font-size:var(--fs-sm);">${r.d}</div>
                  <div class="muted" style="font-size:var(--fs-xs);margin-top:2px;">${r.t}</div></div>
                <span style="font-weight:600;color:${r.amt>0?'var(--c-success)':'var(--t-1)'};">
                  ${r.amt>0?'+':''}${r.amt.toFixed(2)}</span>
              </div>`).join('')}
          </div>
        </div>
        <div style="height:12px"></div>
      </div>
      ${tabbar('member')}`;
  },

  /* ---------- P8 我的 ---------- */
  profile() {
    const m = DB.member;
    const orders = [['我的预约','appointments'],['待付款','appointments'],['服务中','appointments']];
    const funcs = [['💳','会员中心','member'],['🎫','优惠券','toast'],['📍','收货地址','toast'],['⚙️','设置','toast']];
    return `
      <div class="screen">
        <div style="background:linear-gradient(135deg,var(--c-primary),#FF9F68);padding:var(--sp-5) var(--sp-4);
          color:#fff;border-radius:0 0 var(--r-l) var(--r-l);">
          <div class="row" style="gap:14px;">
            <div style="width:56px;height:56px;border-radius:50%;background:rgba(255,255,255,.25);
              display:flex;align-items:center;justify-content:center;font-size:26px;">👤</div>
            <div style="flex:1;">
              <div style="font-size:var(--fs-xl);font-weight:700;">${m.name}</div>
              <div style="font-size:var(--fs-xs);opacity:.9;margin-top:4px;">👑 ${m.level} · 积分 ${m.points}</div>
            </div>
            <span style="font-size:20px;opacity:.8;">›</span>
          </div>
        </div>

        <div class="card">
          <div class="row" style="gap:0;text-align:center;">
            ${orders.map(([t,r]) => `
              <div onclick="go('${r}')" style="flex:1;cursor:pointer;">
                <div style="font-size:var(--fs-lg);font-weight:700;color:var(--t-1);">
                  ${t==='我的预约'?DB.appointments.length:t==='待付款'?1:1}</div>
                <div class="muted" style="font-size:var(--fs-xs);margin-top:4px;">${t}</div>
              </div>`).join('')}
          </div>
        </div>

        <div class="card" style="padding:0;">
          ${funcs.map(([i,t,r],idx) => `
            <div onclick="${r==='toast'?`toast('${t}')`:`go('${r}')`}"
              style="display:flex;align-items:center;gap:12px;padding:14px var(--sp-4);
              ${idx<funcs.length-1?'border-bottom:1px solid var(--bg-line);':''}cursor:pointer;">
              <span style="font-size:18px;">${i}</span>
              <span style="flex:1;font-size:var(--fs-md);">${t}</span>
              <span style="color:var(--t-4);">›</span>
            </div>`).join('')}
        </div>

        <div class="card" style="text-align:center;color:var(--c-danger);font-weight:500;"
          onclick="toast('已退出登录')">退出登录</div>
        <div style="height:12px"></div>
      </div>
      ${tabbar('profile')}`;
  }
};

/* =========================================================
   预约流程入口
   ========================================================= */
function startBooking(serviceId, slot) {
  if (serviceId) State.booking.serviceId = serviceId;
  if (slot) State.booking.slot = slot;
  State.booking.barberId = State.booking.barberId || 11;
  // 若从技师详情直接选时段，跳过到 P4 让用户补选服务
  go('booking:' + State.booking.barberId);
}

/* =========================================================
   渲染
   ========================================================= */
function render() {
  const r = cur();
  const fn = Pages[base(r)];
  app.innerHTML = fn ? fn() : `<div style="padding:40px;text-align:center;">页面未找到</div>`;
}

/* 初始 */
render();
