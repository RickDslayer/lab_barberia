(() => {
  'use strict';
  const $ = id => document.getElementById(id);
  const form = $('vacForm');
  if (!form) return;
  const ruta = '/api/barbero/vacaciones';
  const tbody = $('vacTbody'), empty = $('vacEmpty'), save = $('vacSave'), mensaje = $('vacMensaje');
  const campos = { fechaInicio: $('vacInicio'), fechaFin: $('vacFin'), motivo: $('vacMotivo') };
  const estados = { pendiente: ['Pendiente', 'badge--pending'], aprobado: ['Aprobado', 'badge--done'],
    rechazado: ['Rechazado', 'badge--cancel'] };
  let sesion = null, ocupada = false;

  function vigente(s) { return s !== null && s === sesion && !s.abort.signal.aborted; }
  function informar(texto) { mensaje.textContent = texto; }
  function errores(datos = {}) {
    for (const [nombre, input] of Object.entries(campos)) {
      const campo = input.closest('.field'), texto = datos[nombre] || '';
      campo.classList.toggle('has-error', Boolean(texto));
      campo.querySelector('.field__error').textContent = texto;
      input.setAttribute('aria-invalid', String(Boolean(texto)));
    }
  }
  function controles(bloquear) {
    ocupada = bloquear;
    save.disabled = bloquear || !sesion;
    for (const boton of tbody.querySelectorAll('button')) {
      boton.disabled = bloquear || !sesion || boton.dataset.estado !== 'pendiente';
    }
  }
  function invalidar() {
    if (sesion) sesion.abort.abort();
    sesion = null;
    tbody.replaceChildren();
    form.reset();
    errores();
    informar('');
    empty.hidden = false;
    empty.textContent = 'Inicia sesión para consultar tus solicitudes.';
    controles(false);
  }
  function fechaCivil(fecha) {
    const [anio, mes, dia] = fecha.split('-');
    return dia + '/' + mes + '/' + anio;
  }
  function rango(v) {
    return fechaCivil(v.fechaInicio) + (v.fechaInicio === v.fechaFin ? '' : ' – ' + fechaCivil(v.fechaFin));
  }
  function pintar(filas) {
    tbody.replaceChildren();
    for (const v of filas) {
      const fila = $('vacationRowTemplate').content.cloneNode(true);
      const celdas = fila.querySelectorAll('td');
      celdas[0].textContent = rango(v);
      celdas[1].textContent = v.motivo || '—';
      const estado = estados[v.estado], badge = fila.querySelector('.badge');
      badge.textContent = estado ? estado[0] : 'Desconocido';
      if (estado) badge.classList.add(estado[1]);
      const boton = fila.querySelector('button');
      boton.dataset.estado = v.estado;
      boton.disabled = ocupada || v.estado !== 'pendiente';
      boton.addEventListener('click', () => retirar(v));
      tbody.appendChild(fila);
    }
    empty.hidden = filas.length > 0;
    empty.textContent = 'No hay solicitudes.';
  }
  function fallo(s, error) {
    if (!vigente(s)) return;
    if (error.status === 401 || error.status === 403) {
      invalidar();
      informar(error.status === 401 ? 'La sesión expiró. Inicia sesión de nuevo.' : 'No se pudo autorizar la operación. Comprueba tu sesión.');
      return;
    }
    errores(error.errores);
    informar(error.message || 'No se pudo completar la operación.');
  }
  async function cargar(s) {
    if (!vigente(s)) return;
    const revision = (s.revision || 0) + 1;
    s.revision = revision;
    const actual = () => vigente(s) && s.revision === revision;
    if (!tbody.children.length) { empty.hidden = false; empty.textContent = 'Cargando solicitudes…'; }
    try {
      const opciones = { signal: s.abort.signal };
      const filas = await api.get(ruta, opciones);
      if (!actual()) return;
      // La sesión puede cambiar en otra pestaña mientras llega una respuesta privada.
      const perfil = await api.get('/api/sesion', opciones);
      if (!actual()) return;
      if (perfil?.rol !== 'barbero' || perfil.usuarioId !== s.usuarioId) { invalidar(); return; }
      pintar(filas);
    } catch (error) {
      if (!actual()) return;
      tbody.replaceChildren();
      empty.hidden = false;
      empty.textContent = 'No se pudieron cargar las solicitudes.';
      fallo(s, error);
    }
  }
  async function iniciar(perfil) {
    if (perfil?.rol !== 'barbero' || perfil.usuarioId == null || sesion?.usuarioId === perfil.usuarioId) return;
    invalidar();
    const s = sesion = { usuarioId: perfil.usuarioId, abort: new AbortController() };
    controles(true);
    try {
      s.proteccionSesion = await api.proteccionSesion({ signal: s.abort.signal });
      if (vigente(s)) await cargar(s);
    } catch (error) {
      fallo(s, error);
      if (vigente(s)) { const texto = mensaje.textContent; invalidar(); informar(texto); }
    } finally { if (vigente(s)) controles(false); }
  }
  form.addEventListener('submit', async evento => {
    evento.preventDefault();
    const s = sesion;
    if (!vigente(s) || ocupada) return;
    s.revision = (s.revision || 0) + 1;
    errores(); informar(''); controles(true);
    try {
      await api.post(ruta, {
        fechaInicio: campos.fechaInicio.value || null,
        fechaFin: campos.fechaFin.value || null,
        motivo: campos.motivo.value || null
      }, { signal: s.abort.signal, proteccionSesion: s.proteccionSesion });
      if (!vigente(s)) return;
      form.reset();
      informar('Solicitud enviada. El administrador la revisará.');
      await cargar(s);
    } catch (error) {
      fallo(s, error);
      if (vigente(s) && error.status === 409) await cargar(s);
    } finally { if (vigente(s)) controles(false); }
  });
  async function retirar(v) {
    const s = sesion;
    if (!vigente(s) || ocupada || v.estado !== 'pendiente') return;
    if (!window.confirm('¿Retirar tu solicitud (' + rango(v) + ')?')) return;
    if (!vigente(s)) return;
    s.revision = (s.revision || 0) + 1;
    controles(true); errores(); informar('');
    try {
      await api.delete(ruta + '/' + encodeURIComponent(v.id), { signal: s.abort.signal, proteccionSesion: s.proteccionSesion });
      if (!vigente(s)) return;
      informar('Solicitud retirada.');
      await cargar(s);
    } catch (error) {
      fallo(s, error);
      if (vigente(s) && (error.status === 409 || error.status === 404)) await cargar(s);
    } finally { if (vigente(s)) controles(false); }
  }
  document.addEventListener('barberia:sesion-iniciada', e => iniciar(e.detail));
  // sesion.js verifica la sesión al recuperar foco y cada 15 segundos.
  // No reiniciar el formulario ni iniciar lecturas paralelas.
  async function refrescar(perfil) {
    if (sesion?.usuarioId !== perfil?.usuarioId || perfil?.rol !== 'barbero') {
      if (perfil?.rol !== 'barbero') { invalidar(); return; }
      return iniciar(perfil);
    }
    const s = sesion;
    if (!vigente(s) || ocupada || s.refrescando || document.hidden) return;
    s.refrescando = true;
    try { await cargar(s); } finally { s.refrescando = false; }
  }
  document.addEventListener('barberia:sesion-verificada', e => refrescar(e.detail));
  document.addEventListener('barberia:sesion-invalidada', invalidar);
  invalidar();
})();
