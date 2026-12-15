/* Inicio de sesión con JWT. POST /api/sesion devuelve el token; api.js lo guarda en la
 * memoria de la pestaña y lo envía como Authorization: Bearer en cada petición.
 * Recargar o cerrar la pestaña, o pulsar «Cerrar sesión», descarta el token.
 */
(() => {
  const admin = document.getElementById('adminLoginForm');
  const rol = admin ? 'admin' : 'barbero';
  const form = admin || document.getElementById('loginForm');
  const entrada = document.getElementById(admin ? 'adminLoginSection' : 'loginSection');
  const panel = document.getElementById(admin ? 'adminMainPanel' : 'barberDashboard');
  const saludo = document.getElementById(admin ? 'adminGreeting' : 'barberGreeting');
  const nombre = admin ? saludo : document.getElementById('barberNameText');
  const entrar = form.querySelector('button[type=submit]');
  const mensaje = document.getElementById('loginError');
  const clave = form.querySelector('input[type=password]');
  const correo = form.querySelector('input[type=email]');
  const salir = document.getElementById('logoutBtn');
  let usuario;
  let revision = 0;
  let ocupada = false;

  function aplicar(perfil) {
    const visible = perfil?.rol === rol;
    if (usuario !== undefined && (!visible || usuario !== perfil.usuarioId)) {
      document.dispatchEvent(new Event('barberia:sesion-invalidada'));
      panel.style.display = 'none';
      location.reload();
      return;
    }

    const nueva = visible && usuario === undefined;
    usuario = visible ? perfil.usuarioId : undefined;
    entrada.style.display = visible ? 'none' : '';
    panel.style.display = visible ? '' : 'none';
    saludo.style.display = salir.style.display = visible ? '' : 'none';
    nombre.textContent = visible ? perfil.nombre : '';
    // Avisa a los módulos del panel para que carguen sus datos.
    if (nueva) document.dispatchEvent(new CustomEvent('barberia:sesion-iniciada', { detail: perfil }));
    if (visible) document.dispatchEvent(new CustomEvent('barberia:sesion-verificada', { detail: perfil }));
  }

  // Comprueba que el token siga vigente. Un 401 significa que caducó o no es válido:
  // se descarta y el panel vuelve al formulario de acceso.
  async function consultar() {
    if (ocupada) return;
    const solicitud = ++revision;
    if (!api.tieneToken()) {
      aplicar(null);
      return;
    }
    try {
      const respuesta = await fetch('/api/sesion', { headers: api.autorizacion(), cache: 'no-store' });
      if (solicitud !== revision) return;
      if (respuesta.status === 401) api.olvidarToken();
      // Sin conexión o error del servidor no se cierra la sesión: se reintenta en la próxima consulta.
      if (respuesta.ok || respuesta.status === 401 || respuesta.status === 403) {
        aplicar(respuesta.ok ? await respuesta.json() : null);
      }
    } catch {
      // Sin conexión: se mantiene el panel y se reintenta más tarde.
    }
  }

  form.addEventListener('submit', async evento => {
    evento.preventDefault();
    if (ocupada) return;
    ++revision;
    ocupada = entrar.disabled = true;
    mensaje.textContent = '';
    try {
      const respuesta = await fetch('/api/sesion', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        cache: 'no-store',
        body: JSON.stringify({ correo: correo.value.trim(), contrasena: clave.value, panel: rol })
      });
      if (respuesta.status === 401) throw new Error('Correo o contraseña incorrectos.');
      if (respuesta.status === 403) throw new Error('La cuenta no tiene acceso a este panel.');
      if (respuesta.status === 400) throw new Error('Revisa el correo y la contraseña.');
      if (!respuesta.ok) throw new Error('No se pudo iniciar sesión.');
      const sesion = await respuesta.json();
      api.usarToken(sesion.accessToken);
      aplicar(sesion.perfil);
    } catch (error) {
      mensaje.textContent = error.message;
    } finally {
      clave.value = '';
      ocupada = entrar.disabled = false;
    }
  });

  // Sin sesión en el servidor: cerrar sesión es descartar el token de esta pestaña.
  salir.addEventListener('click', () => {
    if (ocupada) return;
    ++revision;
    api.olvidarToken();
    aplicar(null);
  });

  window.addEventListener('focus', consultar);
  window.addEventListener('pageshow', evento => {
    if (evento.persisted) consultar();
  });
  document.addEventListener('visibilitychange', () => {
    if (!document.hidden) consultar();
  });
  setInterval(consultar, 15_000);
  consultar();
  entrar.disabled = false;
})();
