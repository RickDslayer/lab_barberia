(function () {

    "use strict";

    const tbody = document.getElementById("barberTbody");
    const template = document.getElementById("appointmentRowTemplate");
    const empty = document.getElementById("barberEmpty");

    const buscador = document.getElementById("allSearch");
    const filtroFecha = document.getElementById("allDate");
    const limpiar = document.getElementById("allClear");

    let vista = "hoy";

    let paginas = {
        pendientes: 1,
        completadas: 1,
        canceladas: 1
    };

    let numeroSolicitud = 0;

    // D-06: Guardar los IDs de las citas en proceso.
    const citasEnProceso = new Set();

    // Consultar la agenda personal desde Spring Boot.
    async function cargarAgenda() {

        const solicitud = ++numeroSolicitud;

        const parametros = new URLSearchParams();

        parametros.set("vista", vista);

        parametros.set("paginaPendientes", paginas.pendientes);
        parametros.set("paginaCompletadas", paginas.completadas);
        parametros.set("paginaCanceladas", paginas.canceladas);

        // Agregar los filtros únicamente en la vista Todas.
        if (vista === "todas") {

            if (buscador.value.trim() !== "") {
                parametros.set("texto", buscador.value.trim());
            }

            if (filtroFecha.value !== "") {
                parametros.set("fecha", filtroFecha.value);
            }
        }

        try {

            const respuesta = await fetch(
                "/api/barbero/citas?" + parametros.toString(),
                {
                    credentials: "same-origin",
                    cache: "no-store"
                }
            );

            if (!respuesta.ok) {
                throw new Error("Error HTTP " + respuesta.status);
            }

            const datos = await respuesta.json();

            // Evitar mostrar resultados de búsquedas anteriores.
            if (solicitud !== numeroSolicitud) {
                return;
            }

            mostrarMetricas(datos.metricasHoy);
            mostrarAgenda(datos.grupos);

        } catch (error) {

            if (solicitud !== numeroSolicitud) {
                return;
            }

            tbody.replaceChildren();

            document.getElementById("stat-today").textContent = "—";
            document.getElementById("stat-pending").textContent = "—";
            document.getElementById("stat-completed").textContent = "—";

            empty.hidden = false;
            empty.textContent = "No se pudo consultar la agenda.";

            console.error(error);
        }
    }

    // Mostrar las estadísticas de hoy.
    function mostrarMetricas(metricas) {

        document.getElementById("stat-today").textContent =
            metricas.total;

        document.getElementById("stat-pending").textContent =
            metricas.pendientes;

        document.getElementById("stat-completed").textContent =
            metricas.completadas;
    }

    // Mostrar los tres grupos de citas.
    function mostrarAgenda(grupos) {

        tbody.replaceChildren();

        mostrarGrupo(
            "pendientes",
            "Pendientes",
            grupos.pendientes
        );

        mostrarGrupo(
            "completadas",
            "Completadas",
            grupos.completadas
        );

        mostrarGrupo(
            "canceladas",
            "Canceladas",
            grupos.canceladas
        );

        const total =
            grupos.pendientes.total +
            grupos.completadas.total +
            grupos.canceladas.total;

        empty.hidden = total > 0;

        if (total === 0) {
            empty.textContent = "No hay citas para mostrar.";
        }
    }

    // Crear la sección correspondiente a cada grupo.
    function mostrarGrupo(nombre, titulo, grupo) {

        paginas[nombre] = grupo.pagina;

        if (grupo.total === 0) {
            return;
        }

        const claseGrupo = {
            pendientes: "active",
            completadas: "completed",
            canceladas: "cancelled"
        };

        const filaTitulo = document.createElement("tr");

        filaTitulo.className =
            "table-group table-group--" + claseGrupo[nombre];

        const celda = document.createElement("td");
        celda.colSpan = 6;

        const texto = document.createElement("span");
        texto.className = "table-group__title";
        texto.textContent = titulo;

        const cantidad = document.createElement("span");
        cantidad.className = "table-group__count";
        cantidad.textContent = grupo.total;

        celda.append(texto, cantidad);

        filaTitulo.appendChild(celda);
        tbody.appendChild(filaTitulo);

        for (const cita of grupo.filas) {
            mostrarCita(cita);
        }

        if (grupo.totalPaginas > 1) {
            mostrarPaginacion(nombre, grupo);
        }
    }

    // Crear una fila usando el template del HTML.
    function mostrarCita(cita) {

        const fila =
            template.content.cloneNode(true);

        const horaInicio = cita.horaInicio.substring(0, 5);
        const horaFin = cita.horaFin.substring(0, 5);

        fila.querySelector('[data-label="Hora"]').textContent =
            horaInicio + " - " + horaFin;

        fila.querySelector('[data-label="Cliente"]').textContent =
            cita.cliente.nombre;

        fila.querySelector('[data-label="Servicio"]').textContent =
            cita.servicios.join(", ");

        fila.querySelector('[data-label="Fecha"]').textContent =
            cita.fecha.split("-").reverse().join("/");

        const estado = fila.querySelector(".badge");

        estado.textContent =
            cita.estado.charAt(0).toUpperCase() +
            cita.estado.slice(1);

        // Conservar el estado original de MySQL.
        if (cita.estado === "completada") {

            estado.classList.add("badge--done");

        } else if (cita.estado === "cancelada") {

            estado.classList.add("badge--cancel");

        } else {

            estado.classList.add("badge--active");
        }

        // Completar citas corresponde a otra funcionalidad.
        // D-06: Habilitar el botón para citas operables.
        const botonCompletar = fila.querySelector(".cell-actions button");

        if (botonCompletar) {

            const operable =
                cita.estado === "pendiente" ||
                cita.estado === "confirmada";

            botonCompletar.hidden = !operable;

            botonCompletar.disabled =
                !operable || citasEnProceso.has(cita.id);

            botonCompletar.addEventListener("click", function () {

                completarCita(cita.id, botonCompletar);
            });
        }

        tbody.appendChild(fila);
    }

    // D-06: Completar una cita del barbero autenticado.
    async function completarCita(id, boton) {

        // 1. Evitar solicitudes repetidas.
        if (citasEnProceso.has(id)) {
            return;
        }

        citasEnProceso.add(id);

        boton.disabled = true;
        boton.textContent = "Completando...";

        try {

            // 2. Obtener el token CSRF.
            const respuestaToken = await fetch(
                "/api/barbero/csrf",
                {
                    credentials: "same-origin",
                    cache: "no-store"
                }
            );

            if (!respuestaToken.ok) {
                throw new Error("No se pudo obtener el token");
            }

            const csrf = await respuestaToken.json();

            // 3. Enviar la solicitud de finalización.
            const respuesta = await fetch(
                "/api/barbero/citas/" + id + "/finalizacion",
                {
                    method: "POST",
                    credentials: "same-origin",
                    headers: {
                        [csrf.headerName]: csrf.token
                    }
                }
            );

            // 4. Controlar conflictos de concurrencia.
            if (respuesta.status === 409) {

                alert(
                    "La cita ya cambió de estado. " +
                    "Se actualizará la agenda."
                );

            } else if (respuesta.status === 404) {

                alert("La cita no está disponible.");

            } else if (!respuesta.ok) {

                throw new Error(
                    "Error HTTP " + respuesta.status
                );

            } else {

                const resultado = await respuesta.json();

                console.log("Cita completada:", resultado);
            }

        } catch (error) {

            console.error(error);

            alert("No se pudo confirmar la finalización.");

        } finally {

            // 5. Liberar la cita y actualizar la agenda.
            citasEnProceso.delete(id);

            await cargarAgenda();
        }
    }

    // Crear la paginación independiente de cada grupo.
    function mostrarPaginacion(nombre, grupo) {

        const fila = document.createElement("tr");
        fila.className = "table-pager";

        const celda = document.createElement("td");
        celda.colSpan = 6;

        const anterior = document.createElement("button");

        anterior.type = "button";
        anterior.className = "btn btn--ghost btn--sm";
        anterior.textContent = "Anterior";
        anterior.disabled = grupo.pagina === 1;

        anterior.addEventListener("click", function () {

            paginas[nombre] = grupo.pagina - 1;

            cargarAgenda();
        });

        const informacion = document.createElement("span");

        informacion.textContent =
            " Página " + grupo.pagina +
            " de " + grupo.totalPaginas + " ";

        const siguiente = document.createElement("button");

        siguiente.type = "button";
        siguiente.className = "btn btn--ghost btn--sm";
        siguiente.textContent = "Siguiente";

        siguiente.disabled =
            grupo.pagina >= grupo.totalPaginas;

        siguiente.addEventListener("click", function () {

            paginas[nombre] = grupo.pagina + 1;

            cargarAgenda();
        });

        celda.append(anterior, informacion, siguiente);

        fila.appendChild(celda);
        tbody.appendChild(fila);
    }

    // Reiniciar la paginación cuando cambia un filtro.
    function reiniciarPaginas() {

        paginas.pendientes = 1;
        paginas.completadas = 1;
        paginas.canceladas = 1;
    }

    // Conectar los botones Hoy, Próximas y Todas.
    const botones = document.querySelectorAll(
        ".filters .chip[data-filter]"
    );

    botones.forEach(function (boton) {

        boton.addEventListener("click", function () {

            const vistas = {
                today: "hoy",
                upcoming: "proximas",
                all: "todas"
            };

            vista = vistas[boton.dataset.filter];

            reiniciarPaginas();

            cargarAgenda();
        });
    });

    // Aplicar los filtros de búsqueda.
    function aplicarFiltros() {

        limpiar.hidden =
            buscador.value.trim() === "" &&
            filtroFecha.value === "";

        reiniciarPaginas();

        if (vista === "todas") {
            cargarAgenda();
        }
    }

    buscador.addEventListener("input", aplicarFiltros);

    filtroFecha.addEventListener("change", aplicarFiltros);

    limpiar.addEventListener("click", function () {

        buscador.value = "";
        filtroFecha.value = "";

        aplicarFiltros();
    });

    // Cargar la agenda al abrir el panel de prueba.
    document.getElementById("previewOpen")
        .addEventListener("click", function () {

            vista = "hoy";

            botones.forEach(function (boton) {

                const activo = boton.dataset.filter === "today";

                boton.classList.toggle("is-active", activo);

                boton.setAttribute(
                    "aria-pressed",
                    String(activo)
                );
            });

            document.getElementById("allFilter").hidden = true;
            document.getElementById("allFilterBtn").hidden = true;

            reiniciarPaginas();

            cargarAgenda();
        });

})();