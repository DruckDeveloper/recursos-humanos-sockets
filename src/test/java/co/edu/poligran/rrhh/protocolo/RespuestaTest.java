package co.edu.poligran.rrhh.protocolo;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas del formato de las respuestas.
 */
class RespuestaTest {

    /**
     * Simula el envío por el socket: codifica la respuesta y la vuelve a leer.
     */
    private static Respuesta viajar(Respuesta respuesta) throws IOException {
        String texto = String.join("\n", respuesta.codificar()) + "\n";
        return Respuesta.leer(new BufferedReader(new StringReader(texto)));
    }

    @Test
    void unaTablaLlegaCompletaAlCliente() throws IOException {
        Respuesta original = Respuesta.tabla("Empleado 6 | consultado.", "Campo", "Valor")
                .agregarFila("Sueldo", new BigDecimal("3.5E+6"))
                .agregarFila("Segundo nombre", null)
                .agregarFila("Domicilio", "Calle 1\tcon\nsaltos");

        Respuesta copia = viajar(original);

        assertTrue(copia.esExitosa());
        assertEquals("Empleado 6 | consultado.", copia.getMensaje());
        assertEquals(List.of("Campo", "Valor"), copia.getColumnas());
        assertEquals(3, copia.getFilas().size());
        assertEquals("3500000", copia.valorDe("Sueldo"), "Los decimales viajan sin notación científica");
        assertEquals("", copia.valorDe("Segundo nombre"));
        assertEquals("Calle 1 con saltos", copia.valorDe("Domicilio"));
    }

    @Test
    void unErrorLlegaSinTabla() throws IOException {
        Respuesta copia = viajar(Respuesta.error("El empleado 6 ya está retirado."));

        assertFalse(copia.esExitosa());
        assertEquals("El empleado 6 ya está retirado.", copia.getMensaje());
        assertTrue(copia.getColumnas().isEmpty());
    }

    @Test
    void unaTablaVaciaConservaSusColumnas() throws IOException {
        Respuesta copia = viajar(Respuesta.tabla("0 registro(s) en PAISES.", "ID", "País"));

        assertEquals(List.of("ID", "País"), copia.getColumnas());
        assertTrue(copia.getFilas().isEmpty());
    }

    @Test
    void detectaQueElServidorCerroLaConexion() {
        assertThrows(EOFException.class, () -> Respuesta.leer(new BufferedReader(new StringReader(""))));
        assertThrows(EOFException.class, () -> Respuesta.leer(new BufferedReader(new StringReader("OK|3|Incompleta\nA\tB\n"))));
    }

    @Test
    void rechazaFilasConCantidadDeValoresDistinta() {
        Respuesta tabla = Respuesta.tabla("x", "ID", "País");
        assertThrows(IllegalArgumentException.class, () -> tabla.agregarFila(1));
    }
}
