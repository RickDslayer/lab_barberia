/* Issue #13: transporte HTTP y presentación; las reglas viven en Spring. */
(() => {
  'use strict';
  const $ = id => document.getElementById(id);
  const form = $('serviceForm');
  if (!form) return;
  const base = '/api/admin/servicios';
  const save = $('serviceFormSave');
  const message = $('servicesMessage');
  let editing = null, authorized = false, busy = false, loading = false, revision = 0, rows = [], loadError = "";
  const fields = {nombre:'f-serv-nombre', precio:'f-serv-precio', duracionMinutos:'f-serv-duracion', descripcion:'f-serv-desc', icono:'f-serv-icono', activo:'f-serv-activo'};
  function notify(text) { message.textContent = text || ''; }
  function controls() {
    save.disabled = !authorized || busy || loading;
    $('newServiceBtn').disabled = !authorized || busy || loading;
    $('servicesTbody').querySelectorAll('button').forEach(b => b.disabled = !authorized || busy || loading);
  }
  async function request(path = '', method = 'GET', body) {
    try {
      return await window.api[method.toLowerCase()](base + path, body);
    } catch (error) {
      // api.js ya traduce errores HTTP y la mayoría de errores de red; esto cubre
      // cualquier TypeError restante antes de que se realice la petición.
      if (error instanceof TypeError) throw new window.api.ApiError(0);
      throw error;
    }
  }
  function errors(error) {
    notify(error.message);
    if (error.status === 401 || error.status === 403) {
      authorized = false; rows = []; loadError = error.message; render();
    }
    Object.entries(error.errores || {}).forEach(([key, value]) => {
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
    $('servNombre').value = s.nombre; $('servPrecio').value = s.precioExacto ?? s.precio;
    $('servDuracion').value = s.duracionMinutos; $('servDescripcion').value = s.descripcion ?? '';
    $('servActivo').checked = s.activo;
    form.querySelectorAll('[name="servIcono"]').forEach(el => el.checked = el.value === (s.icono ?? ''));
    $('servNombre').focus();
  }
  function render() {
    const tbody = $('servicesTbody'); tbody.replaceChildren();
    $('servicesEmpty').hidden = rows.length > 0;
    $('servicesEmpty').textContent = loading ? 'Cargando servicios…' : loadError || (authorized ? 'No hay servicios registrados.' : 'Inicia sesión como administrador para consultar servicios.');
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
    const current = ++revision;
    loading = true; authorized = false; rows = []; loadError = ''; render();
    try {
      const result = await request();
      if (current !== revision) return false;
      if (!Array.isArray(result)) throw new Error('Respuesta de catálogo inválida.');
      rows = result; authorized = true;
      return true;
    } catch (error) {
      if (current !== revision) return false;
      loadError = error.message; errors(error);
      return false;
    } finally {
      if (current === revision) { loading = false; render(); }
    }
  }
  async function mutate(action) {
    if (busy || loading || !authorized) return;
    busy = true; clearErrors(); controls();
    try {
      await action();
      reset();
      const refreshed = await load();
      notify(refreshed ? 'Cambios guardados.' : 'Cambios guardados, pero no se pudo recargar el catálogo: ' + loadError);
      document.dispatchEvent(new CustomEvent('servicios:actualizados'));
    } catch (error) { errors(error); }
    finally { busy = false; controls(); }
  }
  // Alterna el formulario: si está oculto lo abre vacío; si está abierto lo cierra.
  $('newServiceBtn').addEventListener('click', () => {
    if (busy) return;
    const abrir = form.hidden;
    reset(abrir);
    if (abrir) $('servNombre').focus();
  });
  $('serviceFormReset').addEventListener('click', () => { if (!busy) reset(); });
  $('openServicesBtn').addEventListener('click', () => { if (!busy) { reset(); load(); } });
  $('servicesClose').addEventListener('click', () => { if (!busy) reset(); });
  $('servIconos').insertAdjacentHTML('afterbegin','<label class="icon-pick"><input type="radio" name="servIcono" value="" checked><span class="icon-pick__box">Sin icono</span></label>');
  form.addEventListener('submit', event => {
    event.preventDefault();
    const body = {nombre:$('servNombre').value, precio:$('servPrecio').value === '' ? null : $('servPrecio').value,
      duracionMinutos:$('servDuracion').value === '' ? null : Number($('servDuracion').value),
      descripcion:$('servDescripcion').value || null, icono:form.querySelector('[name="servIcono"]:checked')?.value || null, activo:$('servActivo').checked};
    const id = editing;
    mutate(() => request(id === null ? '' : `/${id}`, id === null ? 'POST' : 'PUT', body));
  });
  controls();
})();
