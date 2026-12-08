package co.edu.poligran.rrhh.datos;

/**
 * Indica que una operación no cumple una regla del negocio de Recursos Humanos;
 * por ejemplo, retirar a un empleado que ya está retirado o asignar un sueldo fuera
 * del rango de su cargo.
 * <p>
 * Cuando se lanza dentro de una transacción, el repositorio hace {@code ROLLBACK}
 * y el mensaje se le devuelve al cliente tal cual.
 * </p>
 *
 * @author SubGrupo 3 - Grupo B02
 * @version 1.0.0
 */
public class ReglaNegocioException extends Exception {

    private static final long serialVersionUID = 1L;

    /**
     * Crea la excepción con un mensaje para el usuario.
     *
     * @param mensaje explicación en español de la regla incumplida
     */
    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}
