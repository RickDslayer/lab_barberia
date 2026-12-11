/* Issue #13: transporte HTTP y presentación; las reglas viven en Spring. */
(() => {
  'use strict';
  const $ = id => document.getElementById(id);
  const form = $('serviceForm');
  if (!form) return;
  const base = '/api/admin/servicios';
  const save = $('serviceFormSave');
  const message = $('servicesMessage');
  let editing = null, authorized = false, busy = false, rows = [];
  const fields = {nombre:'f-serv-nombre', precio:'f-serv-precio', duracionMinutos:'f-serv-duracion', descripcion:'f-serv-desc', icono:'f-serv-icono', activo:'f-serv-activo'};
  function notify(text) { message.textContent = text || ''; }
  function controls() {
    save.disabled = !authorized || busy;
    $('newServiceBtn').disabled = !authorized || busy;
    $('servicesTbody').querySelectorAll('button').forEach(b => b.disabled = !authorized || busy);
  }
  async function request(path = '', method = 'GET', body) {
    const headers = {Accept:'application/json'};
    if (method !== 'GET') {
      const res = await fetch(base + '/csrf', {credentials:'same-origin', cache:'no-store'});
      if (!res.ok) throw Object.assign(new Error('No se pudo autorizar la operación'), {status:res.status});
      const token = await res.json();
      headers[token.headerName] = token.token;
      headers['Content-Type'] = 'application/json';
    }
    const res = await fetch(base + path, {method, headers, credentials:'same-origin', cache:'no-store', body:body === undefined ? undefined : JSON.stringify(body)});
    if (res.status === 204) return null;
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw Object.assign(new Error(data.mensaje || (res.status === 401 || res.status === 403 ? 'Acceso exclusivo para administradores' : 'No se pudo completar la solicitud')), {status:res.status, data});
    return data;
  }
  function errors(error) {
    notify(error.message);
    if (error.status === 401 || error.status === 403) {
      authorized = false; rows = []; render();
    }
    Object.entries(error.data?.errores || {}).forEach(([key, value]) => {
      const field = $(fields[key]);
      if (field) { field.classList.add('has-error'); field.querySelector('.field__error').textContent = value; }
    });
    controls();
  }
  function clearErrors() {
    Object.values(fields).forEach(id => { const el = $(id); el.classList.remove('has-error'); el.querySelector('.field__error').textContent = ''; });
    notify('');
  }
  function openForm(open) {
    form.hidden = !open;
    $('newServiceBtn').setAttribute('aria-expanded', String(open));
    $('newServiceBtn').classList.toggle('is-open', open);
    $('newServiceBtnText').textContent = open ? 'Cerrar formulario' : 'Agregar servicio';
  }
  function reset(open = false) {
    editing = null; form.reset(); clearErrors();
    $('serviceFormTitle').textContent = 'Nuevo servicio'; save.textContent = 'Agregar servicio';
    openForm(open);
  }
  function edit(s) {
    reset(true); editing = s.id;
    $('serviceFormTitle').textContent = 'Editar servicio'; save.textContent = 'Guardar cambios';
    $('servNombre').value = s.nombre; $('servPrecio').value = s.precio;
    $('servDuracion').value = s.duracionMinutos; $('servDescripcion').value = s.descripcion ?? '';
    $('servActivo').checked = s.activo;
    form.querySelectorAll('[name="servIcono"]').forEach(el => el.checked = el.value === (s.icono ?? ''));
    $('servNombre').focus();
  }
  function render() {
    const tbody = $('servicesTbody'); tbody.replaceChildren();
    $('servicesEmpty').hidden = rows.length > 0;
    $('servicesEmpty').textContent = authorized ? 'No hay servicios registrados.' : 'Inicia sesión como administrador para consultar servicios.';
    for (const s of rows) {
      const tr = $('serviceRowTemplate').content.firstElementChild.cloneNode(true);
      tr.dataset.id = s.id;
      const cells = tr.cells;
      cells[0].querySelector('.cell-serv > span:last-child').textContent = s.nombre;
      cells[0].querySelector('.service__icon').innerHTML = ICONOS[ICONOS_SERVICIO.some(i => i.id === s.icono) ? s.icono : 'scissors'];
      cells[1].textContent = new Intl.NumberFormat('es-CO',{style:'currency',currency:'COP'}).format(s.precio);
      cells[2].textContent = `${s.duracionMinutos} min`; cells[3].textContent = s.descripcion ?? '—';
      const badge = cells[4].querySelector('.badge'); badge.textContent = s.activo ? 'Activo' : 'Inactivo';
      badge.classList.add(s.activo ? 'badge--active' : 'badge--cancel');
      const [editBtn,toggleBtn,deleteBtn] = tr.querySelectorAll('button');
      editBtn.onclick = () => edit(s);
      toggleBtn.textContent = s.activo ? 'Desactivar' : 'Activar';
      toggleBtn.onclick = () => mutate(() => request(`/${s.id}/activo`, 'PATCH', {activo:!s.activo}));
      deleteBtn.onclick = () => {
        if (!confirm(`¿Eliminar ${s.nombre}?`)) return;
        mutate(async () => {
          try { await request(`/${s.id}`, 'DELETE'); }
          catch (e) {
            if (e.status === 409 && s.activo && confirm(`${e.message}\n¿Desactivarlo en su lugar?`)) {
              await request(`/${s.id}/activo`, 'PATCH', {activo:false}); return;
            }
            throw e;
          }
        });
      };
      tbody.append(tr);
    }
    controls();
  }
  async function load() {
    try { rows = await request(); authorized = true; render(); }
    catch (e) { authorized = false; rows = []; render(); errors(e); }
  }
  async function mutate(action) {
    if (busy || !authorized) return;
    busy = true; clearErrors(); controls();
    try {
      await action(); reset(); await load();
      if (authorized) notify('Cambios guardados.');
      document.dispatchEvent(new CustomEvent('servicios:actualizados'));
    } catch (e) { errors(e); }
    finally { busy = false; controls(); }
  }
  $('newServiceBtn').addEventListener('click', () => reset(!form.hidden));
  $('serviceFormReset').addEventListener('click', () => reset());
  $('openServicesBtn').addEventListener('click', () => { reset(); load(); });
  $('servicesClose').addEventListener('click', () => reset());
  $('servIconos').insertAdjacentHTML('afterbegin','<label class="icon-pick"><input type="radio" name="servIcono" value="" checked><span class="icon-pick__box">Sin icono</span></label>');
  form.addEventListener('submit', event => {
    event.preventDefault();
    const body = {nombre:$('servNombre').value, precio:$('servPrecio').value === '' ? null : Number($('servPrecio').value),
      duracionMinutos:$('servDuracion').value === '' ? null : Number($('servDuracion').value),
      descripcion:$('servDescripcion').value || null, icono:form.querySelector('[name="servIcono"]:checked')?.value || null, activo:$('servActivo').checked};
    mutate(() => request(editing === null ? '' : `/${editing}`, editing === null ? 'POST' : 'PUT', body));
  });
  controls();
})();
