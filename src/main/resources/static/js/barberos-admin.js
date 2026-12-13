(() => {
  'use strict';
  const $ = id => document.getElementById(id);
  const form = $('barberForm'), tbody = $('barbersTbody'), save = $('barberFormSave');
  if (!form || !tbody) return;
  const ruta = '/api/admin/barberos';
  let lista = [], id = null, ocupado = false;
  const editor = $('barberHorario'), campoHorario = $('f-barber-horario');
  const dias = ['Do','Lu','Ma','Mi','Ju','Vi','Sá'];
  let base = new Map();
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
  function errorHorario(mensaje = '') {
    campoHorario.classList.toggle('has-error', !!mensaje);
    campoHorario.querySelector('.field__error').textContent = mensaje;
  }
  function horaEditor(hora) {
    return /^\d{2}:\d{2}:00$/.test(hora) ? hora.slice(0,5) : hora;
  }
  function leerDia(fila) {
    return {dia:Number(fila.dataset.dia), activo:fila.querySelector('.dia input').checked,
      bloques:Array.from(fila.querySelectorAll('.horario-bloque'), b => ({
        inicio:b.querySelectorAll('input')[0].value.trim(), fin:b.querySelectorAll('input')[1].value.trim()
      }))};
  }
  function resumen(fila) {
    const bloques = leerDia(fila).bloques;
    const inicios = bloques.map(b => b.inicio).sort();
    const fines = bloques.map(b => b.fin).sort();
    fila.querySelector('.horario-resumen').textContent =
      bloques.length ? inicios[0] + '–' + fines.at(-1) + ' · ' + bloques.length + ' bloque(s)' : 'Sin bloques';
  }
  function bloque(fila, inicio, fin, editable) {
    const nodo = document.createElement('div');
    nodo.className = 'horario-row horario-bloque';
    nodo.innerHTML = '<input type="text" aria-label="Entrada" placeholder="HH:mm"><span class="horario-row__sep">a</span><input type="text" aria-label="Salida" placeholder="HH:mm"><button type="button" class="btn btn--ghost btn--sm" aria-label="Retirar bloque">Retirar</button>';
    const [a,b] = nodo.querySelectorAll('input');
    a.value = inicio; b.value = fin;
    for (const input of [a,b]) {
      input.disabled = !editable;
      input.addEventListener('input', () => { resumen(fila); errorHorario(); });
    }
    const quitar = nodo.querySelector('button');
    quitar.disabled = !editable;
    quitar.addEventListener('click', () => {
      if (fila.querySelectorAll('.horario-bloque').length <= 1) {
        errorHorario('Conserva al menos un bloque; desmarca el día para desactivarlo.'); return;
      }
      if (!confirm('¿Retirar este bloque de atención?')) return;
      nodo.remove(); resumen(fila);
    });
    fila.querySelector('.horario-bloques').append(nodo);
  }
  function cargarHorario(horarios, nuevo = false) {
    editor.replaceChildren();
    base = new Map();
    for (const dia of [1,2,3,4,5,6,0]) {
      const guardados = horarios.filter(h => h.diaSemana === dia);
      if (dia === 0 && !guardados.length) continue;
      const fila = document.createElement('div');
      fila.dataset.dia = String(dia);
      fila.innerHTML = '<label class="dia"><input type="checkbox"><span></span></label> <span class="horario-resumen"></span><div class="horario-bloques"></div><button type="button" class="btn btn--ghost btn--sm">Añadir bloque</button>';
      const check = fila.querySelector('input');
      fila.querySelector('.dia span').textContent = dias[dia];
      check.checked = guardados.length ? guardados.some(h => h.activo) : nuevo;
      check.disabled = dia === 0;
      const añadir = fila.querySelector('button');
      añadir.disabled = dia === 0;
      if (guardados.length) {
        guardados.forEach(h => bloque(fila, horaEditor(h.horaInicio), horaEditor(h.horaFin), dia !== 0));
        if (guardados.some(h => h.activo !== guardados[0].activo)) {
          const nota = document.createElement('p');
          nota.className = 'form-note';
          nota.textContent = 'Estados históricos mixtos: al editar este día se aplicará el estado del día a todos sus bloques.';
          fila.append(nota);
          fila.dataset.mixto = 'true';
        }
      } else {
        bloque(fila, '09:00', '19:00', true);
      }
      añadir.addEventListener('click', () => { bloque(fila, '', '', true); resumen(fila); });
      check.addEventListener('change', () => errorHorario());
      editor.append(fila);
      resumen(fila);
      if (!nuevo || dia === 0) base.set(dia, JSON.stringify(leerDia(fila)));
    }
    errorHorario();
  }
  function diasEditados() {
    return Array.from(editor.children).filter(fila => Number(fila.dataset.dia) !== 0)
      .map(fila => ({fila, datos:leerDia(fila)}))
      .filter(({datos}) => base.get(datos.dia) !== JSON.stringify(datos));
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

  }
  async function cargar(notificar = false) {
    try { lista = await api.get(ruta); pintar();
      if (notificar === true) document.dispatchEvent(new Event('barberia:barberos-actualizados'));
    }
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
    errores(); cargarHorario(b.horarios);
  }
  function limpiar() {
    id = null; form.reset(); errores(); cargarHorario([], true);
    $('barberFormTitle').textContent = 'Nuevo barbero';
    save.textContent = 'Agregar barbero';
  }
  $('newBarberBtn').addEventListener('click', () => { if (!ocupado) limpiar(); });
  $('barberFormReset').addEventListener('click', () => { if (!ocupado) limpiar(); });
  $('openBarbersBtn').addEventListener('click', () => cargar());
  save.disabled = false;
  save.removeAttribute('title');
  form.addEventListener('submit', async e => {
    e.preventDefault();
    if (ocupado) return;
    const cambios = diasEditados();
    if (cambios.some(({fila}) => fila.dataset.mixto === 'true') &&
        !confirm('Se aplicará un estado común a los bloques de los días históricos editados. ¿Continuar?')) return;
    ocupado = save.disabled = true;
    const controles = [...form.querySelectorAll('input, button'), $('newBarberBtn')];
    const estados = controles.map(n => n.disabled);
    controles.forEach(n => n.disabled = true);
    errores(); errorHorario();
    let barberoGuardado = false;
    try {
      const datos = {nombre:$('barberNombre').value, telefono:$('barberTelefono').value,
        activo:$('barberActivo').checked};
      const b = id === null ? await api.post(ruta, datos) : await api.put(ruta + '/' + id, datos);
      // No reconstruir el editor: sus datos deben sobrevivir a un PUT fallido.
      id = b.id;
      barberoGuardado = true;
      $('barberFormTitle').textContent = 'Editar barbero';
      save.textContent = 'Guardar cambios';
      if (cambios.length) {
        b.horarios = await api.put(ruta + '/' + id + '/horario', cambios.map(c => c.datos));
      }
      aviso('Barbero y jornada guardados.');
      editar(b);
    } catch (e) {
      if (barberoGuardado) {
        errorHorario('Barbero guardado (ID ' + id + '), jornada no guardada: ' + e.message);
        aviso('Corrige la jornada y reintenta con el mismo barbero.', true);
      } else { errores(e.errores); aviso(e.message, true); }
    } finally {
      controles.forEach((n,i) => n.disabled = estados[i]);
      ocupado = save.disabled = false;
      if (barberoGuardado) await cargar(true);
    }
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
    finally { ocupado = false; await cargar(true); }
  });
})();
