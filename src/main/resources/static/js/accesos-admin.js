/* A-05: cuentas y contraseñas de los barberos. Las reglas viven en Spring. */
(() => {
  'use strict';
  const $ = id => document.getElementById(id);
  const form = $('accessForm');
  const tbody = $('barbersTbody');
  if (!form || !tbody) return;

  const save = $('accessSave');
  const correo = $('accessCorreo');
  const clave = $('accessPass');
  const nota = $('accessNote');
  const campos = { correo: 'f-access-correo', contrasena: 'f-access-pass' };
  const textos = {
    sin_cuenta: 'Sin cuenta',
    pendiente: 'Pendiente de credenciales',
    sin_ingreso: 'Sin primer ingreso'
  };
  let accesos = new Map();
  let actual = null;
  let ocupado = false;

  async function pedir(ruta, metodo = 'GET', cuerpo) {
    const cabeceras = { Accept: 'application/json' };
    if (metodo !== 'GET') {
      const token = await fetch('/api/admin/csrf', { credentials: 'same-origin', cache: 'no-store' });
      if (!token.ok) throw Object.assign(new Error('Inicia sesión como administrador.'), { status: token.status });
      const { headerName, token: valor } = await token.json();
      cabeceras[headerName] = valor;
      cabeceras['Content-Type'] = 'application/json';
    }
    const respuesta = await fetch('/api/admin' + ruta, {
      method: metodo, headers: cabeceras, credentials: 'same-origin', cache: 'no-store',
      body: cuerpo === undefined ? undefined : JSON.stringify(cuerpo)
    });
    if (respuesta.status === 204) return null;
    const datos = await respuesta.json().catch(() => ({}));
    if (!respuesta.ok) {
      const mensaje = datos.mensaje || (respuesta.status === 401 || respuesta.status === 403
        ? 'Acceso exclusivo para administradores.' : 'No se pudo completar la solicitud.');
      throw Object.assign(new Error(mensaje), { status: respuesta.status, datos });
    }
    return datos;
  }

  function avisar(texto, tipo = 'ok') {
    const caja = $('toasts');
    if (!caja) return;
    const aviso = document.createElement('div');
    aviso.className = 'toast toast--' + tipo;
    aviso.setAttribute('role', tipo === 'error' ? 'alert' : 'status');
    aviso.textContent = texto;
    caja.append(aviso);
    setTimeout(() => aviso.remove(), 4500);
  }

  function textoAcceso(acceso) {
    if (!acceso) return '—';
    if (acceso.estado === 'activa') {
      // usuarios.ultimo_ingreso se guarda en UTC (UTC_TIMESTAMP) y llega sin zona.
      const fecha = new Date(acceso.ultimoIngreso + 'Z');
      return acceso.correo + ' · ' + (isNaN(fecha) ? 'con ingreso' : 'Último ingreso ' + fecha.toLocaleString('es-CO'));
    }
    return acceso.correo ? acceso.correo + ' · ' + textos[acceso.estado] : textos[acceso.estado];
  }

  // Completa la columna Acceso y habilita el botón Acceso de cada fila con data-id (también las de C-02).
  function decorar() {
    tbody.querySelectorAll('tr[data-id]').forEach(fila => {
      const acceso = accesos.get(Number(fila.dataset.id));
      const celda = fila.querySelector('[data-label="Acceso"]');
      if (celda) celda.textContent = textoAcceso(acceso);
      const boton = [...fila.querySelectorAll('.actions button')].find(b => b.textContent.trim() === 'Acceso');
      if (boton) {
        boton.dataset.accion = 'acceso';
        boton.disabled = !acceso || ocupado;
      }
    });
  }

  // Mientras la gestión de barberos (C-02) no dibuje la tabla, se muestran filas básicas.
  function pintarFilasBasicas() {
    const ajenas = [...tbody.querySelectorAll('tr[data-id]')].some(f => f.dataset.origen !== 'accesos');
    if (ajenas) return;
    const plantilla = $('barberRowTemplate');
    tbody.replaceChildren(...[...accesos.values()].map(acceso => {
      const fila = plantilla.content.firstElementChild.cloneNode(true);
      fila.dataset.id = acceso.barberoId;
      fila.dataset.origen = 'accesos';
      fila.querySelector('[data-label="Nombre"]').textContent = acceso.barbero;
      fila.querySelector('[data-label="Teléfono"]').textContent = '—';
      fila.querySelector('[data-label="Horario"]').textContent = '—';
      const estado = fila.querySelector('.badge');
      estado.textContent = acceso.activo ? 'Activo' : 'Inactivo';
      estado.classList.add(acceso.activo ? 'badge--active' : 'badge--cancel');
      return fila;
    }));
    const vacio = $('barbersEmpty');
    if (vacio) vacio.style.display = accesos.size > 0 ? 'none' : '';
  }

  async function cargar() {
    try {
      const lista = await pedir('/accesos');
      accesos = new Map(lista.map(acceso => [acceso.barberoId, acceso]));
      pintarFilasBasicas();
      decorar();
    } catch (error) {
      avisar('No se pudieron cargar los accesos: ' + error.message, 'error');
    }
  }

  function limpiarErrores() {
    Object.values(campos).forEach(id => {
      $(id).classList.remove('has-error');
      $(id).querySelector('.field__error').textContent = '';
    });
  }

  function marcarError(campo, texto) {
    const contenedor = $(campos[campo]);
    contenedor.classList.add('has-error');
    contenedor.querySelector('.field__error').textContent = texto;
  }

  function abrir(barberoId) {
    const acceso = accesos.get(barberoId);
    if (!acceso) return;
    actual = acceso;
    form.reset();
    limpiarErrores();
    const tieneCuenta = acceso.estado === 'sin_ingreso' || acceso.estado === 'activa';
    $('accessTitle').textContent = 'Acceso de ' + acceso.barbero;
    nota.textContent = tieneCuenta
      ? 'Entra a barbero.html con este correo. Escribe una contraseña nueva para cambiarla.'
      : acceso.estado === 'pendiente'
        ? 'El perfil importado aún no tiene credenciales. Asígnale un correo y una contraseña de práctica.'
        : 'Crea el correo y la contraseña de práctica con los que ' + acceso.barbero + ' entrará al panel de barbero.';
    correo.value = acceso.correo || '';
    correo.disabled = tieneCuenta;
    save.textContent = tieneCuenta ? 'Cambiar contraseña' : 'Crear acceso';
    save.disabled = ocupado;
    form.hidden = false;
    form.scrollIntoView({ behavior: 'smooth', block: 'center' });
    (tieneCuenta ? clave : correo).focus();
  }

  function cerrar() {
    actual = null;
    form.reset();
    limpiarErrores();
    form.hidden = true;
  }

  form.addEventListener('submit', async evento => {
    evento.preventDefault();
    if (!actual || ocupado) return;
    limpiarErrores();
    const nueva = !correo.disabled;
    const valorCorreo = correo.value.trim().toLowerCase();
    const okCorreo = !nueva || (valorCorreo.length <= 100 && /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(valorCorreo));
    const okClave = clave.value.length >= 8 && clave.value.length <= 128;
    if (!okCorreo) marcarError('correo', 'Escribe un correo válido de hasta 100 caracteres.');
    if (!okClave) marcarError('contrasena', 'La contraseña debe tener entre 8 y 128 caracteres.');
    if (!okCorreo || !okClave) return;

    ocupado = save.disabled = true;
    decorar();
    try {
      if (nueva) {
        await pedir('/barberos/' + actual.barberoId + '/acceso', 'POST',
          { correo: valorCorreo, contrasena: clave.value });
        avisar('Acceso creado. Ya puede entrar al panel de barbero.');
      } else {
        await pedir('/barberos/' + actual.barberoId + '/acceso/contrasena', 'PUT', { contrasena: clave.value });
        avisar('Contraseña actualizada.');
      }
      cerrar();
    } catch (error) {
      Object.entries(error.datos?.errores || {}).forEach(([campo, texto]) => marcarError(campo, texto));
      nota.textContent = error.message;
      if (error.status === 409 && /correo/i.test(error.message)) marcarError('correo', error.message);
    } finally {
      ocupado = false;
      save.disabled = !actual;
      await cargar();
    }
  });

  $('accessCancel')?.addEventListener('click', cerrar);
  tbody.addEventListener('click', evento => {
    const boton = evento.target.closest('button[data-accion="acceso"]');
    if (boton && !ocupado) abrir(Number(boton.closest('tr').dataset.id));
  });
  // Si otro módulo vuelve a dibujar las filas, se completan de nuevo sus accesos.
  new MutationObserver(decorar).observe(tbody, { childList: true });
  $('openBarbersBtn')?.addEventListener('click', cargar);
})();
