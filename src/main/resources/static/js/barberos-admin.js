(() => {
  'use strict';
  const $ = id => document.getElementById(id);
  const form = $('barberForm'), tbody = $('barbersTbody'), save = $('barberFormSave');
  if (!form || !tbody) return;
  const ruta = '/api/admin/barberos';
  let lista = [], id = null, ocupado = false;
  const campos = {nombre:'f-barber-nombre', telefono:'f-barber-tel'};
  function aviso(mensaje, error = false) {
    const nodo = document.createElement('div');
    nodo.className = 'toast toast--' + (error ? 'error' : 'ok');
    nodo.setAttribute('role', error ? 'alert' : 'status');
    nodo.textContent = mensaje;
    $('toasts')?.append(nodo);
    setTimeout(() => nodo.remove(), 5000);
  }
  function errores(datos = {}) {
    Object.entries(campos).forEach(([campo, contenedor]) => {
      const nodo = $(contenedor);
      nodo.classList.toggle('has-error', !!datos[campo]);
      nodo.querySelector('.field__error').textContent = datos[campo] || '';
    });
  }
  function horario(b) {
    return b.horarios.filter(h => h.activo).map(h =>
      ['Do','Lu','Ma','Mi','Ju','Vi','Sá'][h.diaSemana] + ' ' +
      h.horaInicio.slice(0,5) + '–' + h.horaFin.slice(0,5)).join(' · ') || 'Sin horario';
  }
  function pintar() {
    tbody.replaceChildren(...lista.map(b => {
      const fila = $('barberRowTemplate').content.firstElementChild.cloneNode(true);
      fila.dataset.id = b.id;
      fila.dataset.origen = 'barberos';
      fila.querySelector('[data-label="Nombre"]').textContent = b.nombre;
      fila.querySelector('[data-label="Teléfono"]').textContent = b.telefono || '—';
      fila.querySelector('[data-label="Horario"]').textContent = horario(b);
      const estado = fila.querySelector('.badge');
      estado.textContent = b.activo ? 'Activo' : 'Inactivo';
      estado.classList.add(b.activo ? 'badge--active' : 'badge--cancel');
      const botones = fila.querySelectorAll('.actions button');
      botones[0].dataset.accion = 'editar';
      botones[2].dataset.accion = 'eliminar';
      botones[0].disabled = botones[2].disabled = ocupado;
      return fila;
    }));
    $('barbersEmpty').hidden = lista.length > 0;
    $('barbersEmpty').style.display = lista.length ? 'none' : '';
    const select = $('vacBarbero');
    if (select) {
      const anterior = select.value;
      select.replaceChildren(...lista.map(b => {
        const opcion = document.createElement('option');
        opcion.value = b.id; opcion.textContent = b.nombre; return opcion;
      }));
      select.value = anterior;
    }
    document.dispatchEvent(new Event('barberia:barberos-actualizados'));
  }
  async function cargar() {
    try { lista = await api.get(ruta); pintar(); }
    catch (e) { aviso(e.message, true); }
  }
  function editar(b) {
    id = b.id;
    $('barberNombre').value = b.nombre;
    $('barberTelefono').value = b.telefono || '';
    $('barberActivo').checked = b.activo;
    $('barberFormTitle').textContent = 'Editar barbero';
    save.textContent = 'Guardar cambios';
    form.hidden = false;
    $('newBarberBtn').setAttribute('aria-expanded','true');
    errores();
  }
  function limpiar() {
    id = null; form.reset(); errores();
    $('barberFormTitle').textContent = 'Nuevo barbero';
    save.textContent = 'Agregar barbero';
  }
  $('newBarberBtn').addEventListener('click', () => { if (!ocupado) limpiar(); });
  $('barberFormReset').addEventListener('click', () => { if (!ocupado) limpiar(); });
  $('openBarbersBtn').addEventListener('click', cargar);
  save.disabled = false;
  save.removeAttribute('title');
  form.addEventListener('submit', async e => {
    e.preventDefault();
    if (ocupado) return;
    ocupado = save.disabled = true;
    errores();
    try {
      const datos = {nombre:$('barberNombre').value, telefono:$('barberTelefono').value,
        activo:$('barberActivo').checked};
      const b = id === null ? await api.post(ruta, datos) : await api.put(ruta + '/' + id, datos);
      // Mantener el ID antes de cualquier operación de jornada del issue #15.
      editar(b);
      aviso('Barbero guardado. La edición de jornada corresponde al issue #15.');
      await cargar();
    } catch (e) { errores(e.errores); aviso(e.message, true); }
    finally { ocupado = save.disabled = false; pintar(); }
  });
  tbody.addEventListener('click', async e => {
    const boton = e.target.closest('button[data-accion]');
    if (!boton || ocupado) return;
    const b = lista.find(b => b.id === Number(boton.closest('tr').dataset.id));
    if (!b) return;
    if (boton.dataset.accion === 'editar') editar(b);
    if (boton.dataset.accion !== 'eliminar') return;
    if (!confirm('¿Eliminar a ' + b.nombre + '?')) return;
    ocupado = true;
    try { await api.delete(ruta + '/' + b.id); if (id === b.id) { limpiar(); form.hidden = true; } aviso('Barbero eliminado.'); }
    catch (e) { aviso(e.message, true); if (e.status === 409) editar(b); }
    finally { ocupado = false; await cargar(); }
  });
})();
