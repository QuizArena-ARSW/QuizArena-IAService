package com.quizarena.ia.controlador;

import com.quizarena.ia.dto.GenerarPreguntasRequest;
import com.quizarena.ia.dto.OpcionGeneradaDTO;
import com.quizarena.ia.dto.PreguntaGeneradaDTO;
import com.quizarena.ia.servicio.ServicioGeneracionIA;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * El controlador traduce el fallo esperado del proveedor de IA (Gemini
 * inalcanzable o sin respuesta usable) a un 502 con mensaje claro, en vez
 * de dejar pasar un 500 generico al frontend.
 */
@ExtendWith(MockitoExtension.class)
class IAControllerTest {

    @Mock ServicioGeneracionIA servicio;
    IAController controller;

    @BeforeEach
    void setUp() {
        controller = new IAController(servicio);
    }

    @Test
    void devuelve200ConLasPreguntasGeneradas() {
        GenerarPreguntasRequest req = new GenerarPreguntasRequest("Bases de Datos", "Normalización", 3);
        List<PreguntaGeneradaDTO> preguntas = List.of(
                new PreguntaGeneradaDTO("¿Qué es 1FN?", List.of(
                        new OpcionGeneradaDTO("Correcta", true),
                        new OpcionGeneradaDTO("Incorrecta", false))));
        when(servicio.generar(req)).thenReturn(preguntas);

        ResponseEntity<?> resp = controller.generar(req);

        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(resp.getBody()).isEqualTo(preguntas);
    }

    @Test
    void devuelve502ConMensajeClaroSiElProveedorDeIaFalla() {
        GenerarPreguntasRequest req = new GenerarPreguntasRequest("Bases de Datos", "Normalización", 3);
        when(servicio.generar(req)).thenThrow(new IllegalStateException("No se pudo contactar al proveedor de IA."));

        ResponseEntity<?> resp = controller.generar(req);

        assertThat(resp.getStatusCode().value()).isEqualTo(502);
        assertThat(resp.getBody()).isEqualTo(Map.of("error", "No se pudo contactar al proveedor de IA."));
    }
}
