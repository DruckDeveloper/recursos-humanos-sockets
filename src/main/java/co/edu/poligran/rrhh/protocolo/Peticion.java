package co.edu.poligran.rrhh.protocolo;

import java.math.BigDecimal;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Petición que el socket cliente envía al socket servidor: un {@link Comando} y sus datos.
 * <p>
 * En el socket viaja como una sola línea de texto: {@code COMANDO;campo=valor;campo=valor}.
 * Cada valor se codifica con {@link URLEncoder}, de modo que los caracteres especiales
 * (espacios, tildes, {@code ;}, {@code =}, saltos de línea) no alteran el formato.
 * </p>
 * <p>
 * El servidor lee los datos con métodos que validan el tipo ({@link #entero(String)},
 * {@link #decimal(String)}, {@link #fecha(String)}...). Si un dato falta o tiene un
 * formato inválido, lanzan {@link IllegalArgumentException} con un mensaje en español
 * que el servidor le devuelve al cliente.
 * </p>
 *
 * @author SubGrupo 3 - Grupo B02
 * @version 1.0.0
 */
public final class Peticion {

    /** Separa el comando de los datos, y los datos entre sí. */
    private static final String SEPARADOR = ";";

    /** Separa el nombre del campo de su valor. */
    private static final String ASIGNACION = "=";
    private final Comando comando;

    /** Datos de la petición, en el orden en que se agregaron. */
    private final Map<String, String> datos = new LinkedHashMap<>();

    /**
     * Crea una petición sin datos.
     *
     * @param comando operación pedida
     */
    public Peticion(Comando comando) {
        this.comando = Objects.requireNonNull(comando, "comando");
    }

    /**
     * Agrega un dato a la petición. Si el valor es {@code null}, no se agrega.
     *
     * @param campo nombre del campo (ver {@link Campo})
     * @param valor valor del campo; una cadena vacía significa "dejar el campo vacío"
     * @return esta misma petición, para encadenar llamadas
     */
    public Peticion con(String campo, String valor) {
        if (valor != null) {
            datos.put(campo, valor);
        }
        return this;
    }

    /**
     * Convierte la petición en la línea de texto que viaja por el socket.
     *
     * @return la petición codificada, sin salto de línea
     */
    public String codificar() {
        StringBuilder linea = new StringBuilder(comando.name());
        datos.forEach((campo, valor) -> linea.append(SEPARADOR).append(campo).append(ASIGNACION)
                .append(URLEncoder.encode(valor, StandardCharsets.UTF_8)));
        return linea.toString();
    }

    /**
     * Reconstruye una petición a partir de la línea recibida por el socket.
     *
     * @param linea línea recibida
     * @return la petición decodificada
     * @throws IllegalArgumentException si la línea está vacía, el comando no existe o un dato está mal formado
     */
    public static Peticion decodificar(String linea) {
        if (linea == null || linea.isBlank()) {
            throw new IllegalArgumentException("Petición vacía.");
        }
        String[] partes = linea.trim().split(SEPARADOR, -1);
        Peticion peticion = new Peticion(Comando.desde(partes[0]));
        for (int i = 1; i < partes.length; i++) {
            if (partes[i].isEmpty()) {
                continue;
            }
            int posicion = partes[i].indexOf(ASIGNACION);
            if (posicion <= 0) {
                throw new IllegalArgumentException("Dato mal formado en la petición: \"" + partes[i] + "\".");
            }
            String campo = partes[i].substring(0, posicion);
            String valor = URLDecoder.decode(partes[i].substring(posicion + 1), StandardCharsets.UTF_8);
            peticion.datos.put(campo, valor);
        }
        return peticion;
    }

    public Comando getComando() {
        return comando;
    }

    public Map<String, String> getDatos() {
        return Collections.unmodifiableMap(datos);
    }

    /**
     * Indica si la petición trae el campo, aunque su valor esté vacío.
     * En una actualización, un campo presente y vacío significa "dejarlo en NULL".
     *
     * @param campo nombre del campo
     * @return {@code true} si el campo viene en la petición
     */
    public boolean tiene(String campo) {
        return datos.containsKey(campo);
    }

    /**
     * Devuelve el texto de un campo opcional, sin espacios al inicio ni al final.
     *
     * @param campo nombre del campo
     * @return el texto, o {@code null} si el campo no viene o está vacío
     */
    public String textoOpcional(String campo) {
        String valor = datos.get(campo);
        if (valor == null) {
            return null;
        }
        valor = valor.trim();
        return valor.isEmpty() ? null : valor;
    }

    /**
     * Devuelve el texto de un campo obligatorio.
     *
     * @param campo nombre del campo
     * @return el texto, sin espacios al inicio ni al final
     * @throws IllegalArgumentException si el campo no viene o está vacío
     */
    public String texto(String campo) {
        String valor = textoOpcional(campo);
        if (valor == null) {
            throw new IllegalArgumentException("Falta el dato obligatorio \"" + campo + "\".");
        }
        return valor;
    }

    /**
     * Devuelve un campo opcional como número entero (por ejemplo, un ID).
     *
     * @param campo nombre del campo
     * @return el número, o {@code null} si el campo no viene o está vacío
     * @throws IllegalArgumentException si el valor no es un número entero
     */
    public Integer enteroOpcional(String campo) {
        String valor = textoOpcional(campo);
        if (valor == null) {
            return null;
        }
        try {
            return Integer.valueOf(valor);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "El dato \"" + campo + "\" debe ser un número entero; se recibió \"" + valor + "\".", e);
        }
    }

    /**
     * Devuelve un campo obligatorio como número entero.
     *
     * @param campo nombre del campo
     * @return el número
     * @throws IllegalArgumentException si el campo falta o no es un número entero
     */
    public int entero(String campo) {
        texto(campo);
        return enteroOpcional(campo);
    }

    /**
     * Devuelve un campo opcional como número decimal (sueldos y comisiones).
     * Acepta coma o punto como separador decimal, pero no separadores de miles.
     *
     * @param campo nombre del campo
     * @return el número, o {@code null} si el campo no viene o está vacío
     * @throws IllegalArgumentException si el valor no es un número
     */
    public BigDecimal decimalOpcional(String campo) {
        String valor = textoOpcional(campo);
        if (valor == null) {
            return null;
        }
        try {
            return new BigDecimal(valor.replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("El dato \"" + campo + "\" debe ser un número sin separador de miles "
                    + "(por ejemplo 6200000 o 6200000.50); se recibió \"" + valor + "\".", e);
        }
    }

    /**
     * Devuelve un campo obligatorio como número decimal.
     *
     * @param campo nombre del campo
     * @return el número
     * @throws IllegalArgumentException si el campo falta o no es un número
     */
    public BigDecimal decimal(String campo) {
        texto(campo);
        return decimalOpcional(campo);
    }

    /**
     * Devuelve un campo opcional como fecha en formato ISO (AAAA-MM-DD).
     *
     * @param campo nombre del campo
     * @return la fecha, o {@code null} si el campo no viene o está vacío
     * @throws IllegalArgumentException si el valor no es una fecha válida
     */
    public LocalDate fechaOpcional(String campo) {
        String valor = textoOpcional(campo);
        if (valor == null) {
            return null;
        }
        try {
            return LocalDate.parse(valor);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("El dato \"" + campo
                    + "\" debe ser una fecha con formato AAAA-MM-DD; se recibió \"" + valor + "\".", e);
        }
    }

    /**
     * Devuelve un campo obligatorio como fecha en formato ISO (AAAA-MM-DD).
     *
     * @param campo nombre del campo
     * @return la fecha
     * @throws IllegalArgumentException si el campo falta o no es una fecha válida
     */
    public LocalDate fecha(String campo) {
        texto(campo);
        return fechaOpcional(campo);
    }

    /**
     * Representación legible para el log del servidor.
     *
     * @return comando y datos
     */
    @Override
    public String toString() {
        return datos.isEmpty() ? comando.name() : comando.name() + " " + datos;
    }
}
