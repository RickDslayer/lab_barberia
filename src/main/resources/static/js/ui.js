/* Barbería Royal — interacción estrictamente visual. Sin datos ni reglas de negocio. */
(function () {
  'use strict';
  const $ = id => document.getElementById(id);
  const on = (id, event, handler) => $(id)?.addEventListener(event, handler);
  const ICONS = ICONOS;
    function buildTrain(box, names) {
      var track = box && box.querySelector('.hero__train-track'); if (!track) return;
      var reduce = window.matchMedia('(prefers-reduced-motion: reduce)').matches, lastW = 0;
      var one = names.map(function (n) { return '<span class="car">' + ICONS[n] + '<i></i><i></i></span>'; }).join('');
      function make() {
        lastW = box.clientWidth;
        track.style.animation = 'none';
        track.innerHTML = '<div class="train__grp">' + one + '</div>';
        var w = track.firstChild.getBoundingClientRect().width || 1;
        var need = Math.max(1, Math.ceil((box.clientWidth + 20) / w)), html = '';
        for (var i = 0; i < need; i++) html += one;
        track.innerHTML = '<div class="train__grp">' + html + '</div><div class="train__grp">' + html + '</div>';
        var gw = track.firstChild.getBoundingClientRect().width;
        track.style.setProperty('--train-w', gw + 'px');
        track.style.animation = reduce ? 'none' : 'train ' + (gw / 55).toFixed(1) + 's linear infinite';
      }
      make();
      var t; window.addEventListener('resize', function () { clearTimeout(t); t = setTimeout(function () { if (box.clientWidth !== lastW) make(); }, 150); });
    }
  
    /* ---------- Marco LED ---------- */
    function LedFrame(frame, stage, segs) {
      if (!frame || !stage) return;
      var base = [];
      segs.forEach(function (s) { s[0].split('').forEach(function (ch) { base.push({ ch: ch, c: s[1] }); }); });
      var reduce = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
      var chars = [], per = 0, sp = 0, W = 0, H = 0, c = 0, R = 0, A = 0, B = 0, Q = 0;
      var offset = 0, last = 0, running = false, visible = true, SPEED = 70, lw = 0, lh = 0;
  
      function build() {
        W = frame.clientWidth; H = frame.clientHeight; if (!W || !H) return;
        lw = W; lh = H;
        var band = parseFloat(getComputedStyle(frame).getPropertyValue('--band')) || 58;
        c = band * 0.54; R = band * 0.5;
        A = Math.max(0, W - 2 * c - 2 * R); B = Math.max(0, H - 2 * c - 2 * R); Q = Math.PI * R / 2;
        per = 2 * A + 2 * B + 4 * Q;
        var k = Math.max(1, Math.round(per / (base.length * band * 0.42)));
        var total = k * base.length; sp = per / total;
        var fs = Math.min(sp * 1.4, band * 0.5);
        stage.innerHTML = ''; chars = [];
        var frag = document.createDocumentFragment();
        for (var i = 0; i < total; i++) {
          var it = base[i % base.length]; if (it.ch === ' ') continue;
          var el = document.createElement('span');
          el.className = 'led__char led__char--' + it.c; el.textContent = it.ch; el.style.fontSize = fs.toFixed(1) + 'px';
          el.style.animationDelay = (-Math.random() * 9).toFixed(2) + 's';
          frag.appendChild(el); chars.push({ el: el, i: i });
        }
        stage.appendChild(frag); draw();
      }
      function place(s) {
        var x, y, g, t, a;
        if (s < A) { x = c + R + s; y = c; g = 0; }
        else if ((s -= A) < Q) { t = s / R; a = -Math.PI / 2 + t; x = W - c - R + R * Math.cos(a); y = c + R + R * Math.sin(a); g = a + Math.PI / 2; }
        else if ((s -= Q) < B) { x = W - c; y = c + R + s; g = Math.PI / 2; }
        else if ((s -= B) < Q) { t = s / R; a = t; x = W - c - R + R * Math.cos(a); y = H - c - R + R * Math.sin(a); g = a + Math.PI / 2; }
        else if ((s -= Q) < A) { x = W - c - R - s; y = H - c; g = Math.PI; }
        else if ((s -= A) < Q) { t = s / R; a = Math.PI / 2 + t; x = c + R + R * Math.cos(a); y = H - c - R + R * Math.sin(a); g = a + Math.PI / 2; }
        else if ((s -= Q) < B) { x = c; y = H - c - R - s; g = 1.5 * Math.PI; }
        else { s -= B; t = s / R; a = Math.PI + t; x = c + R + R * Math.cos(a); y = c + R + R * Math.sin(a); g = a + Math.PI / 2; }
        return [x, y, g];
      }
      function draw() {
        for (var n = 0; n < chars.length; n++) {
          var p = place((chars[n].i * sp + offset) % per);
          chars[n].el.style.transform = 'translate(' + p[0].toFixed(1) + 'px,' + p[1].toFixed(1) + 'px) translate(-50%,-50%) rotate(' + p[2].toFixed(3) + 'rad)';
        }
      }
      function frameStep(ts) {
        if (!running) return;
        if (!last) last = ts;
        offset = (offset + SPEED * Math.min((ts - last) / 1000, 0.1)) % per; last = ts;
        draw(); requestAnimationFrame(frameStep);
      }
      function start() { if (!running && visible && !reduce) { running = true; last = 0; requestAnimationFrame(frameStep); } }
      function stop() { running = false; }
  
      build(); start();
      if ('IntersectionObserver' in window) new IntersectionObserver(function (e) { visible = e[0].isIntersecting; visible ? start() : stop(); }).observe(frame);
      var rt; function changed() { clearTimeout(rt); rt = setTimeout(function () { if (Math.abs(frame.clientWidth - lw) > 1 || Math.abs(frame.clientHeight - lh) > 1) build(); }, 120); }
      if ('ResizeObserver' in window) new ResizeObserver(changed).observe(frame); else window.addEventListener('resize', changed);
    }
  

  function setFilterOpen(open) {
    if (!$('allFilter')) return;
    $('allFilter').hidden = !open;
    $('allFilterBtn')?.setAttribute('aria-expanded', String(open));
  }
  function modal(id, open) {
    const el = $(id);
    if (!el) return;
    el.classList.toggle('is-open', open);
    el.setAttribute('aria-hidden', String(!open));
    if (open) el.querySelector('button:not([disabled])')?.focus();
  }
  function preview(loginId, panelId, open) {
    $(loginId).style.display = open ? 'none' : '';
    $(panelId).style.display = open ? 'block' : 'none';
    if ($('previewBack')) $('previewBack').hidden = !open;
    if (!open) document.querySelectorAll('.modal.is-open').forEach(el => modal(el.id, false));
  }
  document.querySelectorAll('[data-icon]').forEach(el => {
    const svg = ICONS[el.dataset.icon];
    if (svg) el.innerHTML = svg;
  });
  // Intercepta únicamente la navegación del formulario. No lee ni valida sus datos.
  document.querySelectorAll('form').forEach(form => form.addEventListener('submit', event => event.preventDefault()));
  on('navToggle', 'click', () => {
    const open = $('navLinks').classList.toggle('is-open');
    $('navToggle').setAttribute('aria-expanded', String(open));
  });
  $('navLinks')?.addEventListener('click', event => {
    if (event.target.closest('a')) {
      $('navLinks').classList.remove('is-open');
      $('navToggle').setAttribute('aria-expanded', 'false');
    }
  });
  on('heroCta', 'click', () => $('agendar')?.scrollIntoView({behavior: 'smooth'}));
  if ($('year')) $('year').textContent = new Date().getFullYear();
  if ($('heroTrain')) buildTrain($('heroTrain'), ['scissors','razor','pole','bottle','comb','mustache','crown','cup']);
  if ($('bookingFrame')) LedFrame($('bookingFrame'), $('bookingStage'), [['AGENDA','red'],[' ','dim'],['TU','white'],[' ','dim'],['CITA','blue'],[' • ','dim']]);
  if ($('ledFrame')) LedFrame($('ledFrame'), $('ledStage'), [['BARBERÍA','red'],[' ','dim'],['ROYAL','white'],[' • ','dim']]);
  if ($('previewOpen')) {
    const loginId = $('adminLoginSection') ? 'adminLoginSection' : 'loginSection';
    const panelId = $('adminMainPanel') ? 'adminMainPanel' : 'barberDashboard';
    on('previewOpen','click', () => preview(loginId,panelId,true));
    on('previewBack','click', () => preview(loginId,panelId,false));
  }
  document.querySelectorAll('.filters .chip[data-filter]').forEach(button => {
    button.addEventListener('click', () => {
      document.querySelectorAll('.filters .chip[data-filter]').forEach(el => {
        const active = el === button;
        el.classList.toggle('is-active', active);
        el.setAttribute('aria-pressed', String(active));
      });
      if ($('allFilterBtn')) $('allFilterBtn').hidden = button.dataset.filter !== 'all';
      if (button.dataset.filter !== 'all') setFilterOpen(false);
    });
  });
  on('allFilterBtn','click', () => setFilterOpen($('allFilter').hidden));
  on('allClear','click', () => {
    if ($('allSearch')) $('allSearch').value = '';
    if ($('allDate')) $('allDate').value = '';
  });
  document.querySelectorAll('.modal').forEach(el => {
    el.setAttribute('aria-hidden','true');
    el.addEventListener('click', event => { if (event.target === el) modal(el.id,false); });
  });
  document.addEventListener('keydown', event => {
    if (event.key === 'Escape') document.querySelectorAll('.modal.is-open').forEach(el => modal(el.id,false));
  });
  [['openServicesBtn','servicesModal'],['openBarbersBtn','barbersModal'],['previewReschedule','modal']].forEach(([button,id]) => on(button,'click', () => modal(id,true)));
  [['servicesClose','servicesModal'],['barbersClose','barbersModal'],['modalCancel','modal']].forEach(([button,id]) => on(button,'click', () => modal(id,false)));
  document.querySelectorAll('.modal-tabs [data-tab]').forEach(button => {
    button.addEventListener('click', () => {
      document.querySelectorAll('.modal-tabs [data-tab]').forEach(tab => {
        const active = tab === button;
        tab.classList.toggle('is-active',active);
        tab.setAttribute('aria-selected',String(active));
        $(tab.dataset.tab).hidden = !active;
      });
    });
  });
  function toggleForm(formId, buttonId, label, open) {
    const form = $(formId), button = $(buttonId);
    if (!form || !button) return;
    form.hidden = !open;
    button.setAttribute('aria-expanded',String(open));
    button.classList.toggle('is-open',open);
    if ($(buttonId+'Text')) $(buttonId+'Text').textContent = open ? 'Cerrar formulario' : label;
    if (open) form.querySelector('input')?.focus();
  }
  [['serviceForm','newServiceBtn','serviceFormReset','Agregar servicio'],['barberForm','newBarberBtn','barberFormReset','Agregar barbero'],['accessForm','previewAccess','accessCancel','Ver formulario de acceso']].forEach(([form,button,reset,label]) => {
    on(button,'click', () => toggleForm(form,button,label,$(form).hidden));
    on(reset,'click', () => { $(form).reset(); toggleForm(form,button,label,false); });
  });
  on('vacFormReset','click', () => $('vacForm').reset());
  // El calendario sólo representa días del mes. No calcula disponibilidad.
  if ($('calGrid')) {
    const today = new Date();
    let month = new Date(today.getFullYear(),today.getMonth(),1);
    let selected = '';
    const fmt = new Intl.DateTimeFormat('es-CO',{dateStyle:'full'});
    function renderCalendar() {
      $('calTitle').textContent = month.toLocaleDateString('es-CO',{month:'long',year:'numeric'});
      const grid = $('calGrid');
      grid.replaceChildren();
      ['Lu','Ma','Mi','Ju','Vi','Sá','Do'].forEach(day => {
        const node = document.createElement('div'); node.className='cal__dow'; node.textContent=day; grid.append(node);
      });
      for (let i=0;i<(month.getDay()+6)%7;i++) grid.append(document.createElement('div'));
      const days = new Date(month.getFullYear(),month.getMonth()+1,0).getDate();
      for (let day=1;day<=days;day++) {
        const date = new Date(month.getFullYear(),month.getMonth(),day);
        const label = fmt.format(date);
        const button = document.createElement('button');
        button.type='button'; button.className='cal__day'; button.textContent=day;
        button.setAttribute('aria-label',label);
        button.setAttribute('aria-pressed',String(selected===label));
        button.classList.toggle('is-today',date.toDateString()===today.toDateString());
        button.classList.toggle('is-selected',selected===label);
        button.addEventListener('click', () => {
          selected=label; $('sum-date').textContent=label; renderCalendar();
          grid.querySelector('.is-selected')?.focus();
        });
        grid.append(button);
      }
    }
    on('calPrev','click', () => { month = new Date(month.getFullYear(),month.getMonth()-1,1); renderCalendar(); });
    on('calNext','click', () => { month = new Date(month.getFullYear(),month.getMonth()+1,1); renderCalendar(); });
    renderCalendar();
  }
  // Selector de iconos: catálogo visual, no validación de valores.
  if ($('servIconos')) ICONOS_SERVICIO.forEach(icon => {
    const label=document.createElement('label');
    label.className='icon-pick'; label.title=icon.nombre;
    label.innerHTML='<input type="radio" name="servIcono"><span class="icon-pick__box"><span class="service__icon" aria-hidden="true">'+ICONS[icon.id]+'</span><span class="icon-pick__name"></span></span>';
    label.querySelector('input').value=icon.id;
    label.querySelector('.icon-pick__name').textContent=icon.nombre;
    $('servIconos').append(label);
  });
  // Controles de edición visual. Sin días laborales, límites ni horarios preasignados.
  if ($('barberHorario')) ['Do','Lu','Ma','Mi','Ju','Vi','Sá'].forEach((day,i) => {
    const row=document.createElement('div'); row.className='horario-row'; row.dataset.dia=String(i);
    row.innerHTML='<label class="dia"><input type="checkbox"><span>'+day+'</span></label><input type="text" aria-label="Entrada '+day+'" placeholder="HH:mm"><span class="horario-row__sep">a</span><input type="text" aria-label="Salida '+day+'" placeholder="HH:mm">';
    $('barberHorario').append(row);
  });
  on('previewTicket','click', () => {
    $('bookingForm').style.display='none';
    $('confirmCard').classList.add('is-visible');
    $('confirmCard').focus();
  });
  on('newBooking','click', () => {
    $('confirmCard').classList.remove('is-visible');
    $('bookingForm').style.display='';
  });
})();
