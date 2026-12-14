package cl.tacticaldev.visitas;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "visitas")
public class Visita {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long equipoId;
    private String fecha;
    private String observaciones;
    private String tecnico;
    private boolean sincronizada;
    private String rutaFoto;
    private Double latitud;
    private Double longitud;

    // Usuario de la app que registro la visita (nombre y RUT).
    private String usuarioRegistro;

    private String usuarioRegistroId;

    // Estado del equipo observado en la visita: Operativo, Con falla, Sin conexion.
    private String estadoEquipo;

    // Lugar o local desde donde se registra la visita.
    private String procedencia;

    // Telefono de contacto del lugar visitado.
    private String telefono;

    // Identificador generado por la app (UUID). Permite reenviar una visita
    // creada sin conexion sin que quede duplicada.
    @Column(unique = true, length = 64)
    private String clienteId;

    public Visita() {
    }

    public Visita(Long equipoId, String fecha, String observaciones, String tecnico,
                  boolean sincronizada, String rutaFoto, Double latitud, Double longitud) {
        this.equipoId = equipoId;
        this.fecha = fecha;
        this.observaciones = observaciones;
        this.tecnico = tecnico;
        this.sincronizada = sincronizada;
        this.rutaFoto = rutaFoto;
        this.latitud = latitud;
        this.longitud = longitud;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getEquipoId() {
        return equipoId;
    }

    public void setEquipoId(Long equipoId) {
        this.equipoId = equipoId;
    }

    public String getFecha() {
        return fecha;
    }

    public void setFecha(String fecha) {
        this.fecha = fecha;
    }

    public String getObservaciones() {
        return observaciones;
    }

    public void setObservaciones(String observaciones) {
        this.observaciones = observaciones;
    }

    public String getTecnico() {
        return tecnico;
    }

    public void setTecnico(String tecnico) {
        this.tecnico = tecnico;
    }

    public boolean isSincronizada() {
        return sincronizada;
    }

    public void setSincronizada(boolean sincronizada) {
        this.sincronizada = sincronizada;
    }

    public String getRutaFoto() {
        return rutaFoto;
    }

    public void setRutaFoto(String rutaFoto) {
        this.rutaFoto = rutaFoto;
    }

    public Double getLatitud() {
        return latitud;
    }

    public void setLatitud(Double latitud) {
        this.latitud = latitud;
    }

    public Double getLongitud() {
        return longitud;
    }

    public void setLongitud(Double longitud) {
        this.longitud = longitud;
    }

    public String getUsuarioRegistro() {
        return usuarioRegistro;
    }

    public void setUsuarioRegistro(String usuarioRegistro) {
        this.usuarioRegistro = usuarioRegistro;
    }

    public String getUsuarioRegistroId() {
        return usuarioRegistroId;
    }

    public void setUsuarioRegistroId(String usuarioRegistroId) {
        this.usuarioRegistroId = usuarioRegistroId;
    }

    public String getEstadoEquipo() {
        return estadoEquipo;
    }

    public void setEstadoEquipo(String estadoEquipo) {
        this.estadoEquipo = estadoEquipo;
    }

    public String getProcedencia() {
        return procedencia;
    }

    public void setProcedencia(String procedencia) {
        this.procedencia = procedencia;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }

    public String getClienteId() {
        return clienteId;
    }

    public void setClienteId(String clienteId) {
        this.clienteId = clienteId;
    }
}
