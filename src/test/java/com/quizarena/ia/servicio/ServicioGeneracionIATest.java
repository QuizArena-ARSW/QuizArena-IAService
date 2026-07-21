package com.quizarena.ia.servicio;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quizarena.ia.dto.PreguntaGeneradaDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gemini es un proveedor externo no determinista: puede devolver preguntas
 * mal formadas (sin opcion correcta, con varias, con muy pocas opciones).
 * Estas pruebas verifican que parsearYValidar filtra lo invalido en vez de
 * confiar ciegamente en la respuesta del modelo.
 */
class ServicioGeneracionIATest {

    private ServicioGeneracionIA servicio;

    @BeforeEach
    void setUp() {
        servicio = new ServicioGeneracionIA(
                RestClient.builder(),
                new ObjectMapper(),
                "api-key-de-prueba",
                "gemini-flash-latest",
                "https://generativelanguage.googleapis.com/v1beta");
    }

    @Test
    void aceptaUnaPreguntaBienFormada() {
        String json = """
                {"preguntas": [
                  {"enunciado": "¿Capital de Francia?", "opciones": [
                    {"texto": "Madrid", "esCorrecta": false},
                    {"texto": "Paris", "esCorrecta": true}
                  ]}
                ]}
                """;

        List<PreguntaGeneradaDTO> resultado = servicio.parsearYValidar(json, 5);

        assertThat(resultado).hasSize(1);
        assertThat(resultado.get(0).enunciado()).isEqualTo("¿Capital de Francia?");
        assertThat(resultado.get(0).opciones()).hasSize(2);
    }

    @Test
    void descartaPreguntasSinNingunaOpcionCorrecta() {
        String json = """
                {"preguntas": [
                  {"enunciado": "Pregunta sin respuesta correcta", "opciones": [
                    {"texto": "A", "esCorrecta": false},
                    {"texto": "B", "esCorrecta": false}
                  ]},
                  {"enunciado": "Pregunta valida", "opciones": [
                    {"texto": "A", "esCorrecta": true},
                    {"texto": "B", "esCorrecta": false}
                  ]}
                ]}
                """;

        List<PreguntaGeneradaDTO> resultado = servicio.parsearYValidar(json, 5);

        assertThat(resultado).hasSize(1);
        assertThat(resultado.get(0).enunciado()).isEqualTo("Pregunta valida");
    }

    @Test
    void descartaPreguntasConMasDeUnaOpcionCorrectaPeroConservaLasDemasValidas() {
        String json = """
                {"preguntas": [
                  {"enunciado": "Pregunta ambigua", "opciones": [
                    {"texto": "A", "esCorrecta": true},
                    {"texto": "B", "esCorrecta": true}
                  ]},
                  {"enunciado": "Pregunta valida", "opciones": [
                    {"texto": "A", "esCorrecta": true},
                    {"texto": "B", "esCorrecta": false}
                  ]}
                ]}
                """;

        List<PreguntaGeneradaDTO> resultado = servicio.parsearYValidar(json, 5);

        assertThat(resultado).hasSize(1);
        assertThat(resultado.get(0).enunciado()).isEqualTo("Pregunta valida");
    }

    @Test
    void descartaPreguntasConMenosDeDosOpcionesPeroConservaLasDemasValidas() {
        String json = """
                {"preguntas": [
                  {"enunciado": "Pregunta con una sola opcion", "opciones": [
                    {"texto": "A", "esCorrecta": true}
                  ]},
                  {"enunciado": "Pregunta valida", "opciones": [
                    {"texto": "A", "esCorrecta": true},
                    {"texto": "B", "esCorrecta": false}
                  ]}
                ]}
                """;

        List<PreguntaGeneradaDTO> resultado = servicio.parsearYValidar(json, 5);

        assertThat(resultado).hasSize(1);
        assertThat(resultado.get(0).enunciado()).isEqualTo("Pregunta valida");
    }

    @Test
    void truncaAlaCantidadPedidaSiGeminiDevuelveDeMas() {
        String json = """
                {"preguntas": [
                  {"enunciado": "P1", "opciones": [{"texto":"A","esCorrecta":true},{"texto":"B","esCorrecta":false}]},
                  {"enunciado": "P2", "opciones": [{"texto":"A","esCorrecta":true},{"texto":"B","esCorrecta":false}]},
                  {"enunciado": "P3", "opciones": [{"texto":"A","esCorrecta":true},{"texto":"B","esCorrecta":false}]}
                ]}
                """;

        List<PreguntaGeneradaDTO> resultado = servicio.parsearYValidar(json, 2);

        assertThat(resultado).hasSize(2);
    }

    @Test
    void siNoQuedaNingunaPreguntaValidaLanzaExcepcionEnVezDeDevolverListaVacia() {
        String json = """
                {"preguntas": [
                  {"enunciado": "", "opciones": [{"texto":"A","esCorrecta":true},{"texto":"B","esCorrecta":false}]}
                ]}
                """;

        assertThatThrownBy(() -> servicio.parsearYValidar(json, 5))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no generó ninguna pregunta válida");
    }

    @Test
    void unJsonMalFormadoLanzaExcepcionClara() {
        assertThatThrownBy(() -> servicio.parsearYValidar("esto no es json", 5))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JSON válido");
    }
}
