package com.quizarena.ia.controlador;

import com.quizarena.ia.dto.GenerarPreguntasRequest;
import com.quizarena.ia.dto.PreguntaGeneradaDTO;
import com.quizarena.ia.servicio.ServicioGeneracionIA;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Endpoint del bono de IA (HU-16). Solo genera BORRADORES de preguntas: no
 * las guarda en ningun banco. El usuario decide, en el frontend, cuales
 * agregar de verdad (via el endpoint existente del Servicio de Identidad).
 *
 * No requiere validacion de JWT propia: solo es alcanzable a traves del API
 * Gateway, que ya exige token para cualquier ruta fuera de /api/auth.
 */
@RestController
@RequestMapping("/api/ia")
public class IAController {

    private final ServicioGeneracionIA servicio;

    public IAController(ServicioGeneracionIA servicio) {
        this.servicio = servicio;
    }

    @PostMapping("/preguntas")
    public ResponseEntity<?> generar(@Valid @RequestBody GenerarPreguntasRequest req) {
        try {
            List<PreguntaGeneradaDTO> preguntas = servicio.generar(req);
            return ResponseEntity.ok(preguntas);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(502).body(Map.of("error", e.getMessage()));
        }
    }
}
