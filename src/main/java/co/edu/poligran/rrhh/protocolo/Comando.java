package co.edu.poligran.rrhh.protocolo;

import java.util.Locale;

/**
 * Operaciones que el socket cliente puede pedirle al socket servidor.
 * <p>
 * Cada comando indica si modifica la base de datos ({@link #esTransaccional()}).
 * Los comandos transaccionales se ejecutan en el servidor dentro de una transacción
 * que termina en {@code COMMIT} si todo sale bien o en {@code ROLLBACK} si algo falla.
 * </p>
 *
 * @author SubGrupo 3 - Grupo B02
 * @version 1.0.0
 */
public enum Comando {

    /** Identifica al usuario del cliente ante el servidor. */
    CONECTAR(false),
    /** INSERT de un país. */
    CREAR_PAIS(true),
    /** INSERT de una ciudad de un país. */
    CREAR_CIUDAD(true),
    /** INSERT de una localización (dirección) en una ciudad. */
    CREAR_LOCALIZACION(true),
    /** INSERT de un departamento con sede en una localización. */
    CREAR_DEPARTAMENTO(true),
    /** INSERT de un cargo con su rango salarial. */
    CREAR_CARGO(true),
    /** Insert: inserta un empleado en la base de datos. */
    INSERTAR_EMPLEADO(true),
    /** Select: consulta la ficha completa de un empleado. */
    CONSULTAR_EMPLEADO(false),
    /** Update: actualiza los datos de un empleado. */
    ACTUALIZAR_EMPLEADO(true),
    /** Update: cambia la dirección y la ciudad del domicilio de un empleado. */
    CAMBIAR_DOMICILIO(true),
    /** Delete: retiro lógico de un empleado, previa inserción en la tabla HISTORICO. */
    RETIRAR_EMPLEADO(true),
    /** Lista los registros de una tabla, para que el usuario pueda elegir los ID. */
    LISTAR(false),
    /** Cierra la sesión del cliente. */
    CHAO(false);

    /** {@code true} si el comando escribe en la base de datos. */
    private final boolean transaccional;

    Comando(boolean transaccional) {
        this.transaccional = transaccional;
    }

    public boolean esTransaccional() {
        return transaccional;
    }

    /**
     * Convierte el texto recibido por el socket en un comando, sin distinguir mayúsculas.
     *
     * @param texto nombre del comando
     * @return el comando correspondiente
     * @throws IllegalArgumentException si el comando no existe
     */
    public static Comando desde(String texto) {
        try {
            return valueOf(texto.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Comando desconocido: \"" + texto + "\".", e);
        }
    }
}
