package com.barberiaroyal.barberia.repository;

import com.barberiaroyal.barberia.entity.Clientes;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClienteRepository extends JpaRepository<Clientes, Long> {

    // Alta atómica: la clave única correo_normalizado evita dos clientes con el mismo correo,
    // incluso con reservas simultáneas. Si ya existe, LAST_INSERT_ID devuelve su id sin cambiarlo.
    @Modifying
    @Query(value = """
            INSERT INTO clientes(nombre, correo) VALUES (:nombre, :correo)
            ON DUPLICATE KEY UPDATE id = LAST_INSERT_ID(id)
            """, nativeQuery = true)
    void guardarOReutilizar(@Param("nombre") String nombre, @Param("correo") String correo);

    @Query(value = "SELECT LAST_INSERT_ID()", nativeQuery = true)
    Number ultimoIdInsertado();

    default long guardar(String nombre, String correo) {
        guardarOReutilizar(nombre, correo);
        return ultimoIdInsertado().longValue();
    }
}
