package co.edu.poligran.rrhh.protocolo;

/**
 * Constantes del protocolo de comunicación entre el socket cliente y el socket servidor.
 * <p>
 * El protocolo es de texto en UTF-8 y cada petición ocupa una sola línea:
 * </p>
 * <pre>
 *   COMANDO;campo1=valor1;campo2=valor2
 *   RETIRAR_EMPLEADO;id=6;fechaRetiro=2026-12-07
 * </pre>
 * <p>
 * Los valores van codificados como en una URL ({@code %XX}), así que pueden contener
 * espacios, tildes, punto y coma o signos igual sin romper la línea. Ver {@link Peticion}.
 * </p>
 * <p>
 * La respuesta empieza con un encabezado {@code ESTADO|lineas|mensaje} y sigue con
 * {@code lineas} líneas de datos: la primera trae los nombres de las columnas y las
 * demás las filas, con las columnas separadas por tabulador. Ver {@link Respuesta}.
 * </p>
 *
 * @author SubGrupo 3 - Grupo B02
 * @version 1.0.0
 */
public final class Protocolo {

    /** Puerto TCP por defecto del socket servidor (el mismo de la guía y de la entrega 1). */
    public static final int PUERTO_POR_DEFECTO = 59420;

    /** IP por defecto del servidor: el mismo equipo (localhost). */
    public static final String IP_POR_DEFECTO = "127.0.0.1";

    /** Valores válidos del campo {@link Campo#TABLA} en el comando {@link Comando#LISTAR}. */
    public static final String TABLA_PAISES = "paises";
    public static final String TABLA_CIUDADES = "ciudades";
    public static final String TABLA_LOCALIZACIONES = "localizaciones";
    public static final String TABLA_DEPARTAMENTOS = "departamentos";
    public static final String TABLA_CARGOS = "cargos";
    public static final String TABLA_EMPLEADOS = "empleados";

    private Protocolo() {
    }
}
