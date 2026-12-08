package co.edu.poligran.rrhh.protocolo;

import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Respuesta que el socket servidor le devuelve al socket cliente.
 * <p>
 * Tiene un estado ({@link Estado#OK} o {@link Estado#ERROR}), un mensaje y, opcionalmente,
 * una tabla de resultados (columnas y filas). El servidor solo produce los datos; es el
 * cliente el que los muestra en pantalla, como pide la guía.
 * </p>
 * <p>
 * Formato en el socket:
 * </p>
 * <pre>
 *   OK|3|Empleado 6 consultado.      encabezado: estado | líneas que siguen | mensaje
 *   Campo   Valor                    nombres de las columnas (separados por tabulador)
 *   ID      6                        una línea por fila
 *   Estado  Activo
 * </pre>
 *
 * @author SubGrupo 3 - Grupo B02
 * @version 1.0.0
 */
public final class Respuesta {

    /** Resultado de la operación. */
    public enum Estado {
        /** La operación se ejecutó (y, si era transaccional, se confirmó con COMMIT). */
        OK,
        /** La operación falló (y, si era transaccional, se deshizo con ROLLBACK). */
        ERROR
    }

    private static final String SEPARADOR_ENCABEZADO = "|";
    private static final String SEPARADOR_COLUMNAS = "\t";
    private final Estado estado;
    private final String mensaje;

    /** Nombres de las columnas; vacía si la respuesta no trae tabla. */
    private final List<String> columnas;
    private final List<List<String>> filas = new ArrayList<>();

    private Respuesta(Estado estado, String mensaje, List<String> columnas) {
        this.estado = Objects.requireNonNull(estado, "estado");
        this.mensaje = mensaje == null ? "" : limpiar(mensaje);
        this.columnas = columnas;
    }

    /**
     * Crea una respuesta exitosa sin tabla.
     *
     * @param mensaje mensaje para el usuario
     * @return la respuesta
     */
    public static Respuesta ok(String mensaje) {
        return new Respuesta(Estado.OK, mensaje, List.of());
    }

    /**
     * Crea una respuesta de error.
     *
     * @param mensaje explicación del error para el usuario
     * @return la respuesta
     */
    public static Respuesta error(String mensaje) {
        return new Respuesta(Estado.ERROR, mensaje, List.of());
    }

    /**
     * Crea una respuesta exitosa con una tabla vacía; las filas se agregan con {@link #agregarFila(Object...)}.
     *
     * @param mensaje  mensaje para el usuario
     * @param columnas nombres de las columnas
     * @return la respuesta
     */
    public static Respuesta tabla(String mensaje, String... columnas) {
        if (columnas.length == 0) {
            throw new IllegalArgumentException("Una tabla necesita al menos una columna.");
        }
        return new Respuesta(Estado.OK, mensaje, List.of(columnas));
    }

    /**
     * Agrega una fila a la tabla. Los valores {@code null} se muestran vacíos y los
     * decimales se escriben sin notación científica.
     *
     * @param valores un valor por columna
     * @return esta misma respuesta, para encadenar llamadas
     * @throws IllegalArgumentException si la cantidad de valores no coincide con la de columnas
     */
    public Respuesta agregarFila(Object... valores) {
        if (valores.length != columnas.size()) {
            throw new IllegalArgumentException("Se esperaban " + columnas.size() + " valores y llegaron " + valores.length + ".");
        }
        List<String> fila = new ArrayList<>(valores.length);
        for (Object valor : valores) {
            fila.add(celda(valor));
        }
        filas.add(fila);
        return this;
    }

    /**
     * Convierte la respuesta en las líneas que viajan por el socket.
     *
     * @return encabezado, columnas y filas
     */
    public List<String> codificar() {
        List<String> lineas = new ArrayList<>();
        int lineasDeDatos = columnas.isEmpty() ? 0 : filas.size() + 1;
        lineas.add(estado + SEPARADOR_ENCABEZADO + lineasDeDatos + SEPARADOR_ENCABEZADO + mensaje);
        if (lineasDeDatos > 0) {
            lineas.add(String.join(SEPARADOR_COLUMNAS, columnas));
            filas.forEach(fila -> lineas.add(String.join(SEPARADOR_COLUMNAS, fila)));
        }
        return lineas;
    }

    /**
     * Lee una respuesta completa del socket.
     *
     * @param entrada canal de lectura conectado con el servidor
     * @return la respuesta leída
     * @throws IOException si el servidor cerró la conexión o la respuesta está mal formada
     */
    public static Respuesta leer(BufferedReader entrada) throws IOException {
        String encabezado = leerLinea(entrada);
        String[] partes = encabezado.split("\\|", 3);
        if (partes.length < 3) {
            throw new IOException("Respuesta mal formada: " + encabezado);
        }
        Estado estado;
        int lineasDeDatos;
        try {
            estado = Estado.valueOf(partes[0]);
            lineasDeDatos = Integer.parseInt(partes[1]);
        } catch (IllegalArgumentException e) {
            throw new IOException("Respuesta mal formada: " + encabezado, e);
        }
        List<String> columnas = lineasDeDatos == 0
                ? List.of()
                : Arrays.asList(leerLinea(entrada).split(SEPARADOR_COLUMNAS, -1));
        Respuesta respuesta = new Respuesta(estado, partes[2], columnas);
        for (int i = 1; i < lineasDeDatos; i++) {
            respuesta.filas.add(Arrays.asList(leerLinea(entrada).split(SEPARADOR_COLUMNAS, -1)));
        }
        return respuesta;
    }

    /**
     * Lee una línea y falla si el servidor cerró la conexión.
     *
     * @param entrada canal de lectura
     * @return la línea leída
     * @throws IOException si la conexión se cerró
     */
    private static String leerLinea(BufferedReader entrada) throws IOException {
        String linea = entrada.readLine();
        if (linea == null) {
            throw new EOFException("El servidor cerró la conexión.");
        }
        return linea;
    }

    /**
     * Convierte un valor de la base de datos en el texto de una celda.
     *
     * @param valor valor leído
     * @return texto de la celda
     */
    private static String celda(Object valor) {
        if (valor == null) {
            return "";
        }
        String texto = valor instanceof BigDecimal ? ((BigDecimal) valor).toPlainString() : valor.toString();
        return limpiar(texto);
    }

    /**
     * Reemplaza tabuladores y saltos de línea por espacios, porque romperían el formato.
     *
     * @param texto texto original
     * @return texto en una sola línea
     */
    private static String limpiar(String texto) {
        return texto.replaceAll("[\\t\\r\\n]+", " ");
    }

    public boolean esExitosa() {
        return estado == Estado.OK;
    }

    public Estado getEstado() {
        return estado;
    }

    public String getMensaje() {
        return mensaje;
    }

    public List<String> getColumnas() {
        return Collections.unmodifiableList(columnas);
    }

    public List<List<String>> getFilas() {
        return Collections.unmodifiableList(filas);
    }

    /**
     * Busca en una tabla de dos columnas (Campo, Valor) el valor de un campo.
     *
     * @param campo texto de la primera columna
     * @return el valor de la segunda columna, o {@code null} si el campo no está
     */
    public String valorDe(String campo) {
        return filas.stream()
                .filter(fila -> fila.size() >= 2 && fila.get(0).equals(campo))
                .map(fila -> fila.get(1))
                .findFirst()
                .orElse(null);
    }
}
