package co.edu.poligran.rrhh.cliente;

import co.edu.poligran.rrhh.protocolo.Respuesta;

import java.io.PrintStream;
import java.util.List;

/**
 * Muestra en la consola del cliente las respuestas del servidor.
 * <p>
 * Escribe el estado y el mensaje, y si la respuesta trae datos, los dibuja como una
 * tabla de columnas alineadas. Es el único lugar donde se visualizan los resultados
 * de las operaciones, como pide la guía.
 * </p>
 *
 * @author SubGrupo 3 - Grupo B02
 * @version 1.0.0
 */
public final class PresentadorTabla {

    private PresentadorTabla() {
    }

    /**
     * Muestra una respuesta.
     *
     * @param respuesta respuesta del servidor
     * @param pantalla  salida donde se escribe
     */
    public static void mostrar(Respuesta respuesta, PrintStream pantalla) {
        pantalla.println();
        pantalla.println((respuesta.esExitosa() ? "[OK] " : "[ERROR] ") + respuesta.getMensaje());
        List<String> columnas = respuesta.getColumnas();
        if (columnas.isEmpty()) {
            return;
        }
        int[] anchos = new int[columnas.size()];
        for (int i = 0; i < anchos.length; i++) {
            anchos[i] = columnas.get(i).length();
        }
        for (List<String> fila : respuesta.getFilas()) {
            for (int i = 0; i < anchos.length && i < fila.size(); i++) {
                anchos[i] = Math.max(anchos[i], fila.get(i).length());
            }
        }
        String separador = linea(anchos);
        pantalla.println(separador);
        pantalla.println(fila(columnas, anchos));
        pantalla.println(separador);
        respuesta.getFilas().forEach(fila -> pantalla.println(fila(fila, anchos)));
        pantalla.println(separador);
    }

    /**
     * Arma una fila de la tabla con las celdas alineadas a la izquierda.
     *
     * @param celdas valores de la fila
     * @param anchos ancho de cada columna
     * @return la fila formateada
     */
    private static String fila(List<String> celdas, int[] anchos) {
        StringBuilder texto = new StringBuilder("|");
        for (int i = 0; i < anchos.length; i++) {
            String celda = i < celdas.size() ? celdas.get(i) : "";
            texto.append(' ').append(celda).append(" ".repeat(anchos[i] - celda.length())).append(" |");
        }
        return texto.toString();
    }

    /**
     * Arma la línea horizontal que separa el encabezado de las filas.
     *
     * @param anchos ancho de cada columna
     * @return la línea
     */
    private static String linea(int[] anchos) {
        StringBuilder texto = new StringBuilder("+");
        for (int ancho : anchos) {
            texto.append("-".repeat(ancho + 2)).append('+');
        }
        return texto.toString();
    }
}
