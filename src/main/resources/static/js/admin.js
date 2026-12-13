// Guardamos los grupos recibidos del backend.
let gruposActuales = {};

// Guardamos el filtro seleccionado.
let grupoSeleccionado = "todas";

// Identificador de la última consulta.
let numeroConsulta = 0;

// Control de actualización automática.
let actualizando = false;

// Guardamos el ID de la cita que estamos cancelando.
let citaCancelando = null;

// Consultar las citas del backend.
async function cargarCitas(grupo = "todas", pagina = 1) {

    // Identificamos esta solicitud.
    numeroConsulta++;
    const consultaActual = numeroConsulta;

    const q = document.getElementById("allSearch").value.trim();

    const fecha = document.getElementById("allDate").value;

    const parametros = new URLSearchParams();

    parametros.set("grupo", grupo);
    parametros.set("pagina", pagina);

    if (q !== "") {
        parametros.set("q", q);
    }

    if (fecha !== "") {
        parametros.set("fecha", fecha);
    }

    const respuesta = await fetch(
        "/api/admin/citas?" + parametros.toString()
    );

    if (!respuesta.ok) {
        console.error("Error al consultar las citas");
        return false;
    }

    const datos = await respuesta.json();

    // Ignoramos la respuesta si existe una consulta más reciente.
    if (consultaActual !== numeroConsulta) {
        return false;
    }

    actualizarTotales(datos.totales);

    for (const nombre in datos.grupos) {

        gruposActuales[nombre] = datos.grupos[nombre];
    }

    mostrarCitas(gruposActuales);

    mostrarPanel();

    return true;
}

// Actualizar los indicadores del tablero.
function actualizarTotales(totales) {

    document.getElementById("m-total").textContent =
        totales.total;

    document.getElementById("m-active").textContent =
        totales.activas;

    document.getElementById("m-cancel").textContent =
        totales.canceladas;
}

// Mostrar el panel administrativo.
function mostrarPanel() {

    document.getElementById("adminLoginSection").style.display =
        "none";

    document.getElementById("adminMainPanel").style.display =
        "block";
}

// Mostrar las citas de los grupos.
function mostrarCitas(grupos) {

    const tbody = document.getElementById("tbody");

    // Limpiamos las filas anteriores.
    tbody.innerHTML = "";

    const nombresGrupos = [
        "activas",
        "completadas",
        "canceladas"
    ];

    for (const nombre of nombresGrupos) {

        // Mostramos únicamente el grupo seleccionado.
        if (grupoSeleccionado !== "todas"
            && grupoSeleccionado !== nombre) {
            continue;
        }

        const grupo = grupos[nombre];

        if (grupo) {

            // Creamos el encabezado.
            crearEncabezado(nombre, grupo.totalFilas);

            // Mostramos las citas correspondientes.
            for (const cita of grupo.filas) {

                crearFila(cita);
            }

            // Creamos la paginación del grupo.
            crearPaginacion(nombre, grupo);
        }
    }

    document.getElementById("empty").style.display = "none";
}

// Crear una fila utilizando la plantilla del HTML.
function crearFila(cita) {

    const plantilla =
        document.getElementById("appointmentRowTemplate");

    const fila = plantilla.content.cloneNode(true);

    // Guardamos el ID real de la cita.
    fila.querySelector("tr").dataset.id = cita.id;

    fila.querySelector('[data-label="Cliente"]').textContent =
        cita.cliente.nombre;

    fila.querySelector('[data-label="Correo"]').textContent =
        cita.cliente.correo;

    fila.querySelector('[data-label="Servicio"]').textContent =
        cita.servicios.join(", ");

    fila.querySelector('[data-label="Fecha"]').textContent =
        cita.fecha;

    fila.querySelector('[data-label="Hora"]').textContent =
        cita.horaInicio + " - " + cita.horaFin;

    fila.querySelector(".badge").textContent =
        cita.estado;

    // Obtenemos los botones de la cita.
    const botones = fila.querySelectorAll(".actions button");

    const reagendar = botones[0];
    const cancelar = botones[1];

    // Guardamos el ID real en cada botón.
    reagendar.dataset.id = cita.id;
    cancelar.dataset.id = cita.id;

    // Identificamos la acción de cada botón.
    reagendar.dataset.accion = "reagendar";
    cancelar.dataset.accion = "cancelar";

    // Tarea 3: Comprobar si la cita se puede cancelar.
    const puedeCancelar =
        cita.estado === "pendiente" ||
        cita.estado === "confirmada";

    // Habilitamos el botón según el estado.
    cancelar.disabled =
        !puedeCancelar || citaCancelando !== null;

    // Conectamos el botón con la función de cancelación.
    cancelar.addEventListener("click", function () {

        cancelarCita(cita.id, cancelar);
    });

    // D-04: El reagendamiento usa el formulario de reagendamiento-admin.js.
    reagendar.disabled =
        !puedeCancelar || citaCancelando !== null;

    reagendar.addEventListener("click", function () {

        if (typeof window.abrirReagendamiento === "function") {
            window.abrirReagendamiento(cita);
        }
    });

    // Finalmente, agregamos la fila a la tabla.
    document.getElementById("tbody").appendChild(fila);
}

// Volver a consultar todos los grupos e indicadores (usado también por D-04).
async function recargarTablero() {

    gruposActuales = {};

    return cargarCitas(grupoSeleccionado);
}

// Tarea 3: Cancelar una cita.
async function cancelarCita(id, boton) {

    // Evitamos realizar varias cancelaciones al mismo tiempo.
    if (citaCancelando !== null) {
        return;
    }

    // Solicitamos confirmación al administrador.
    const confirmar = window.confirm(
        "¿Está seguro de cancelar esta cita?"
    );

    if (!confirmar) {
        return;
    }

    // Guardamos el ID y bloqueamos el botón.
    citaCancelando = id;

    boton.disabled = true;
    boton.textContent = "Cancelando...";

    try {

        // Solicitamos el token CSRF.
        const respuestaToken = await fetch("/api/admin/csrf");

        if (!respuestaToken.ok) {

            alert("No se pudo obtener el token de seguridad");

            return;
        }

        const csrf = await respuestaToken.json();

        // Enviamos la petición para cancelar la cita.
        const respuesta = await fetch(
            "/api/admin/citas/" + id + "/cancelacion",
            {
                method: "POST",
                headers: {
                    [csrf.headerName]: csrf.token
                }
            }
        );

        // Cancelación exitosa.
        if (respuesta.ok) {

            alert("La cita fue cancelada correctamente");

        } else if (respuesta.status === 404) {

            alert("La cita ya no existe");

        } else if (respuesta.status === 409) {

            alert("La cita cambió de estado y ya no se puede cancelar");

        } else if (respuesta.status === 403) {

            alert("No tiene permisos o la petición no fue autorizada");

        } else if (respuesta.status === 401) {

            alert("Debe iniciar sesión como administrador");

        } else {

            alert("Error al cancelar la cita");
        }

    } catch (error) {

        console.error(error);

        alert("Error de conexión con el servidor");

    } finally {

        try {

            // Actualizamos todos los grupos e indicadores.
            gruposActuales = {};

            const actualizado = await cargarCitas(grupoSeleccionado);

            if (!actualizado) {

                alert("No se pudo actualizar la tabla");
            }

        } catch (error) {

            console.error(error);

        } finally {

            // Liberamos el control de cancelación.
            citaCancelando = null;

            // Volvemos a mostrar las citas con sus estados actuales.
            mostrarCitas(gruposActuales);
        }
    }
}

// Crear el encabezado de cada grupo.
function crearEncabezado(nombre, totalFilas) {

    const fila = document.createElement("tr");

    const celda = document.createElement("td");

    // El encabezado ocupa las siete columnas.
    celda.colSpan = 7;

    celda.textContent =
        nombre.toUpperCase() + " (" + totalFilas + ")";

    celda.style.fontWeight = "bold";
    celda.style.textAlign = "left";
    celda.style.backgroundColor = "#222";

    fila.appendChild(celda);

    document.getElementById("tbody").appendChild(fila);
}

// Conectar los botones Todas, Activas y Canceladas.
function conectarFiltros() {

    const botones = document.querySelectorAll("[data-filter]");

    for (const boton of botones) {

        boton.addEventListener("click", function () {

            const filtro = boton.dataset.filter;

            let grupo = "todas";

            if (filtro === "active") {
                grupo = "activas";
            }

            if (filtro === "cancelled") {
                grupo = "canceladas";
            }

            // Quitamos la selección anterior.
            for (const otroBoton of botones) {

                otroBoton.classList.remove("is-active");
            }

            // Marcamos el botón seleccionado.
            boton.classList.add("is-active");

            // Guardamos el grupo seleccionado.
            grupoSeleccionado = grupo;

            // Reiniciamos los grupos anteriores.
            gruposActuales = {};

            // Consultamos desde la primera página.
            cargarCitas(grupo);
        });
    }
}

// Conectar el buscador y el filtro de fecha.
function conectarBuscador() {

    const buscador = document.getElementById("allSearch");

    const fecha = document.getElementById("allDate");

    const limpiar = document.getElementById("allClear");

    // Consultamos cuando cambia el texto.
    buscador.addEventListener("input", function () {

        gruposActuales = {};

        cargarCitas(grupoSeleccionado);
    });

    // Consultamos cuando cambia la fecha.
    fecha.addEventListener("change", function () {

        gruposActuales = {};

        cargarCitas(grupoSeleccionado);
    });

    // Limpiamos los filtros.
    limpiar.addEventListener("click", function () {

        buscador.value = "";

        fecha.value = "";

        gruposActuales = {};

        cargarCitas(grupoSeleccionado);
    });
}

// Crear la paginación independiente de cada grupo.
function crearPaginacion(nombre, grupo) {

    // Calculamos la cantidad de páginas.
    const totalPaginas = Math.max(
        1, Math.ceil(grupo.totalFilas / 5)
    );

    const fila = document.createElement("tr");

    const celda = document.createElement("td");

    celda.colSpan = 7;

    celda.style.textAlign = "center";

    // Creamos el botón Anterior.
    const anterior = document.createElement("button");

    anterior.type = "button";

    anterior.textContent = "Anterior";

    anterior.className = "btn btn--ghost btn--sm";

    // Deshabilitamos si estamos en la primera página.
    anterior.disabled = grupo.pagina <= 1;

    anterior.addEventListener("click", function () {

        cargarCitas(nombre, grupo.pagina - 1);
    });

    // Mostramos la información de la página actual.
    const informacion = document.createElement("span");

    informacion.textContent =
        " Página " + grupo.pagina + " de " + totalPaginas + " ";

    // Creamos el botón Siguiente.
    const siguiente = document.createElement("button");

    siguiente.type = "button";

    siguiente.textContent = "Siguiente";

    siguiente.className = "btn btn--ghost btn--sm";

    // Deshabilitamos si estamos en la última página.
    siguiente.disabled = grupo.pagina >= totalPaginas;

    siguiente.addEventListener("click", function () {

        cargarCitas(nombre, grupo.pagina + 1);
    });

    // Agregamos los elementos a la celda.
    celda.appendChild(anterior);

    celda.appendChild(informacion);

    celda.appendChild(siguiente);

    // Agregamos la celda a la fila.
    fila.appendChild(celda);

    // Agregamos la fila a la tabla.
    document.getElementById("tbody").appendChild(fila);
}

// Actualizar automáticamente las citas.
async function actualizarAutomaticamente() {

    // Evitamos actualizar mientras se cancela una cita.
    if (document.hidden || actualizando
        || citaCancelando !== null) {
        return;
    }

    const panel = document.getElementById("adminMainPanel");

    if (panel.style.display === "none") {
        return;
    }

    actualizando = true;

    try {

        for (const nombre in gruposActuales) {

            // Detenemos el recorrido si comienza una cancelación.
            if (document.hidden || citaCancelando !== null) {
                break;
            }

            const pagina = gruposActuales[nombre].pagina;

            const resultado = await cargarCitas(nombre, pagina);

            if (!resultado) {
                break;
            }
        }

    } finally {

        actualizando = false;
    }
}

// Conectamos los eventos.
conectarFiltros();

conectarBuscador();

// Realizamos la primera consulta.
cargarCitas();

// Actualizamos cada 10 segundos.
setInterval(actualizarAutomaticamente, 10000);

// Actualizamos cuando regresamos a la pestaña.
document.addEventListener(
    "visibilitychange",
    actualizarAutomaticamente
);

// Cargar el tablero en cuanto sesion.js abre el panel del administrador.
document.addEventListener("barberia:sesion-iniciada", function () {

    recargarTablero();
});

// C-01 (#13): refrescar la agenda cuando cambia el catálogo de servicios.
document.addEventListener("servicios:actualizados", function () {

    recargarTablero().catch(error => {
        console.error("Error al actualizar las citas tras un cambio de servicios", error);
    });
});

// C-02/C-03: refrescar solo después de una escritura administrativa confirmada.
document.addEventListener("barberia:barberos-actualizados", function () {
    recargarTablero().catch(error => console.error("Error al recargar agenda tras cambiar barberos", error));
});
