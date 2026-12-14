/* A-06: adaptador fetch común para la API local de Spring Boot.
 *
 *   const lista = await api.get('/api/admin/accesos');
 *   await api.post('/api/admin/barberos/1/acceso', { correo, contrasena });
 *
 * Solo admite rutas locales que empiezan por /api/. Las operaciones que modifican datos
 * envían el token CSRF de la sesión. Un error lanza ApiError con status, codigo, mensaje
 * y errores por campo, el mismo formato que devuelve ErroresApi en el servidor.
 */
(() => {
  'use strict';

  const MENSAJES = {
    0: 'No hay conexión con el servidor local.',
    400: 'Revisa los datos enviados.',
    401: 'Inicia sesión para continuar.',
    403: 'No tienes permiso para esta operación.',
    404: 'El recurso no existe.',
    409: 'La operación entra en conflicto con el estado actual.'
  };

  class ApiError extends Error {
    constructor(status, datos = {}) {
      super(datos.mensaje || MENSAJES[status] || 'No se pudo completar la solicitud.');
      this.name = 'ApiError';
      this.status = status;
      this.codigo = datos.codigo || 'ERROR';
      this.errores = datos.errores || {};
      this.datos = datos;
    }
  }

  async function csrf(signal) {
    let respuesta;
    try {
      respuesta = await fetch('/api/sesion/csrf', { credentials: 'same-origin', cache: 'no-store', signal });
    } catch {
      throw new ApiError(0);
    }
    if (!respuesta.ok) throw new ApiError(respuesta.status);
    const { headerName, token } = await respuesta.json();
    return { [headerName]: token };
  }

  async function pedir(metodo, ruta, cuerpo, { signal, proteccionSesion, ifMatch } = {}) {
    if (!/^\/api\//.test(ruta)) throw new Error('api.js solo consume la API local: ' + ruta);
    const cabeceras = { Accept: 'application/json' };
    if (metodo !== 'GET') Object.assign(cabeceras, proteccionSesion || await csrf(signal));
    if (ifMatch !== undefined) cabeceras['If-Match'] = ifMatch;
    if (cuerpo !== undefined) cabeceras['Content-Type'] = 'application/json';

    let respuesta;
    try {
      respuesta = await fetch(ruta, {
        method: metodo, headers: cabeceras, credentials: 'same-origin', cache: 'no-store', signal,
        body: cuerpo === undefined ? undefined : JSON.stringify(cuerpo)
      });
    } catch {
      throw new ApiError(0);
    }
    if (respuesta.status === 204) return null;
    const datos = await respuesta.json().catch(() => ({}));
    if (!respuesta.ok) throw new ApiError(respuesta.status, datos);
    return datos;
  }

  window.api = Object.freeze({
    ApiError,
    // Capturar el token una vez para una sesión de panel. Un token de la sesión anterior no
    // autoriza escrituras después de que el servidor invalida esa sesión.
    proteccionSesion: ({ signal } = {}) => csrf(signal),
    get: (ruta, opciones) => pedir('GET', ruta, undefined, opciones),
    post: (ruta, cuerpo, opciones) => pedir('POST', ruta, cuerpo, opciones),
    put: (ruta, cuerpo, opciones) => pedir('PUT', ruta, cuerpo, opciones),
    patch: (ruta, cuerpo, opciones) => pedir('PATCH', ruta, cuerpo, opciones),
    delete: (ruta, opciones) => pedir('DELETE', ruta, undefined, opciones)
  });
})();
