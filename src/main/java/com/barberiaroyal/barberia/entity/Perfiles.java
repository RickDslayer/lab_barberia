package com.barberiaroyal.barberia.entity;

import jakarta.persistence.*;

// Perfil de la cuenta: comparte el id con su usuario. barbero queda vacío para el admin.
@Entity
@Table(name = "perfiles")
public class Perfiles {

    @Id
    private Long id;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id")
    private Usuarios usuario;

    @Column(nullable = false, length = 80)
    private String nombre;

    @Column(nullable = false, columnDefinition = "enum('admin','barbero')")
    private String rol;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "barbero_id", unique = true)
    private Barberos barbero;

    protected Perfiles() {
    }

    public boolean esBarbero() {
        return "barbero".equals(rol);
    }

    // El barbero se muestra con el nombre vigente de su ficha, no con el copiado al crear la cuenta.
    public String nombreVisible() {
        return esBarbero() && barbero != null ? barbero.getNombre() : nombre;
    }

    public Long getId() {
        return id;
    }

    public Usuarios getUsuario() {
        return usuario;
    }

    public String getRol() {
        return rol;
    }

    public Barberos getBarbero() {
        return barbero;
    }
}
