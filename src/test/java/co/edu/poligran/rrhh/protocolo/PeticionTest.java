package co.edu.poligran.rrhh.protocolo;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas del formato de las peticiones.
 */
class PeticionTest {

    @Test
    void codificaYDecodificaValoresConCaracteresEspeciales() {
        Peticion original = new Peticion(Comando.CREAR_LOCALIZACION)
                .con(Campo.DIRECCION, "Calle 5 # 3-20; Apto 2=B, Peñalisa 100% café\nsegunda línea")
                .con(Campo.CIUDAD, "7");

        String linea = original.codificar();
        Peticion copia = Peticion.decodificar(linea);

        assertFalse(linea.contains("\n"), "La petición debe viajar en una sola línea");
        assertEquals(Comando.CREAR_LOCALIZACION, copia.getComando());
        assertEquals(original.getDatos(), copia.getDatos());
    }

    @Test
    void elComandoNoDistingueMayusculas() {
        assertEquals(Comando.CONSULTAR_EMPLEADO, Peticion.decodificar("consultar_empleado;id=3").getComando());
    }

    @Test
    void rechazaComandosDesconocidosYDatosMalFormados() {
        assertThrows(IllegalArgumentException.class, () -> Peticion.decodificar("BORRAR_TODO"));
        assertThrows(IllegalArgumentException.class, () -> Peticion.decodificar("CONSULTAR_EMPLEADO;id"));
        assertThrows(IllegalArgumentException.class, () -> Peticion.decodificar("   "));
    }

    @Test
    void convierteLosDatosASuTipo() {
        Peticion peticion = Peticion.decodificar(new Peticion(Comando.INSERTAR_EMPLEADO)
                .con(Campo.CARGO, "3")
                .con(Campo.SUELDO, "6200000,50")
                .con(Campo.FECHA_NACIMIENTO, "1994-11-02")
                .codificar());

        assertEquals(3, peticion.entero(Campo.CARGO));
        assertEquals(new BigDecimal("6200000.50"), peticion.decimal(Campo.SUELDO));
        assertEquals(LocalDate.of(1994, 11, 2), peticion.fecha(Campo.FECHA_NACIMIENTO));
    }

    @Test
    void explicaLosDatosInvalidosOFaltantes() {
        Peticion peticion = new Peticion(Comando.INSERTAR_EMPLEADO)
                .con(Campo.CARGO, "tres")
                .con(Campo.SUELDO, "6.200.000")
                .con(Campo.FECHA_NACIMIENTO, "02/11/1994");

        assertTrue(assertThrows(IllegalArgumentException.class, () -> peticion.entero(Campo.CARGO))
                .getMessage().contains("número entero"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> peticion.decimal(Campo.SUELDO))
                .getMessage().contains("separador de miles"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> peticion.fecha(Campo.FECHA_NACIMIENTO))
                .getMessage().contains("AAAA-MM-DD"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> peticion.texto(Campo.EMAIL))
                .getMessage().contains("Falta el dato obligatorio"));
    }

    @Test
    void distingueUnCampoAusenteDeUnCampoVacio() {
        Peticion peticion = Peticion.decodificar(new Peticion(Comando.ACTUALIZAR_EMPLEADO)
                .con(Campo.ID, "3")
                .con(Campo.GERENTE, "")
                .codificar());

        assertTrue(peticion.tiene(Campo.GERENTE), "Un campo vacío viaja para indicar que se deja en NULL");
        assertNull(peticion.enteroOpcional(Campo.GERENTE));
        assertFalse(peticion.tiene(Campo.SUELDO));
    }
}
