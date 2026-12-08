package co.edu.poligran.rrhh.cliente;

import co.edu.poligran.rrhh.protocolo.Peticion;
import co.edu.poligran.rrhh.protocolo.Respuesta;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Conexión del socket cliente con el socket servidor.
 * <p>
 * Abre un {@link Socket} con la IP y el puerto del servidor y ofrece una sola operación,
 * {@link #enviar(Peticion)}: escribe la petición en el socket y espera la respuesta
 * (modelo petición-respuesta).
 * </p>
 *
 * @author SubGrupo 3 - Grupo B02
 * @version 1.0.0
 */
public class ConexionServidor implements Closeable {

    private final Socket socket;
    private final BufferedReader entrada;

    /** Canal de escritura de las peticiones, con vaciado automático en cada línea. */
    private final PrintWriter salida;

    /**
     * Se conecta con el socket servidor.
     *
     * @param ip     IP o nombre de host del servidor
     * @param puerto puerto del servidor
     * @throws IOException si el servidor no está disponible
     */
    public ConexionServidor(String ip, int puerto) throws IOException {
        socket = new Socket(ip, puerto);
        entrada = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        salida = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
    }

    /**
     * Envía una petición y espera la respuesta del servidor.
     *
     * @param peticion petición a enviar
     * @return respuesta del servidor
     * @throws IOException si se pierde la conexión
     */
    public synchronized Respuesta enviar(Peticion peticion) throws IOException {
        salida.println(peticion.codificar());
        if (salida.checkError()) {
            throw new IOException("No fue posible enviar la petición: se perdió la conexión con el servidor.");
        }
        return Respuesta.leer(entrada);
    }

    /**
     * Cierra la conexión con el servidor.
     *
     * @throws IOException si falla el cierre
     */
    @Override
    public void close() throws IOException {
        socket.close();
    }
}
