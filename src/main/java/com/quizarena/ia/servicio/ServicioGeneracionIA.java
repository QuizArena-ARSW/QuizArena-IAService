package com.quizarena.ia.servicio;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quizarena.ia.dto.GenerarPreguntasRequest;
import com.quizarena.ia.dto.OpcionGeneradaDTO;
import com.quizarena.ia.dto.PreguntaGeneradaDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Genera preguntas de opcion multiple llamando a la API de Google Gemini
 * (generateContent, con "structured output": le pedimos un JSON con una
 * forma exacta, para no depender de que el modelo "se porte bien" al redactar).
 *
 * Servicio SIN estado y SIN base de datos: solo traduce una peticion en
 * lenguaje natural a una lista de preguntas en el mismo formato que ya
 * entiende BancoController.agregarPregunta en el Servicio de Identidad.
 * La decision de guardarlas (o no) queda en manos del usuario, en el frontend.
 */
@Service
public class ServicioGeneracionIA {

    private static final Logger log = LoggerFactory.getLogger(ServicioGeneracionIA.class);

    // Schema fijo que le exigimos a Gemini en la respuesta (structured output).
    private static final String ESQUEMA_RESPUESTA = """
            {
              "type": "OBJECT",
              "properties": {
                "preguntas": {
                  "type": "ARRAY",
                  "items": {
                    "type": "OBJECT",
                    "properties": {
                      "enunciado": { "type": "STRING" },
                      "opciones": {
                        "type": "ARRAY",
                        "items": {
                          "type": "OBJECT",
                          "properties": {
                            "texto": { "type": "STRING" },
                            "esCorrecta": { "type": "BOOLEAN" }
                          },
                          "required": ["texto", "esCorrecta"]
                        }
                      }
                    },
                    "required": ["enunciado", "opciones"]
                  }
                }
              },
              "required": ["preguntas"]
            }
            """;

    private final RestClient restClient;
    private final ObjectMapper mapper;
    private final String apiKey;
    private final String modelo;
    private final JsonNode esquemaJson;

    // El builder se recibe inyectado (en vez de RestClient.builder() directo)
    // para poder apuntar el RestClient a un servidor simulado en las pruebas,
    // sin tocar el codigo de produccion. Spring provee un RestClient.Builder
    // por defecto automaticamente (RestClientAutoConfiguration).
    public ServicioGeneracionIA(RestClient.Builder restClientBuilder,
                                ObjectMapper mapper,
                                @Value("${quizarena.ia.gemini.api-key}") String apiKey,
                                @Value("${quizarena.ia.gemini.modelo}") String modelo,
                                @Value("${quizarena.ia.gemini.url-base}") String urlBase) {
        this.mapper = mapper;
        this.apiKey = apiKey;
        this.modelo = modelo;
        this.restClient = restClientBuilder.baseUrl(urlBase).build();
        try {
            this.esquemaJson = mapper.readTree(ESQUEMA_RESPUESTA);
        } catch (Exception e) {
            // ESQUEMA_RESPUESTA es una constante fija: si esto falla, es un error de programacion.
            throw new IllegalStateException("Esquema de respuesta de IA invalido", e);
        }
    }

    public List<PreguntaGeneradaDTO> generar(GenerarPreguntasRequest req) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("El servicio de IA no tiene configurada una API key (GEMINI_API_KEY)");
        }

        String prompt = construirPrompt(req);
        Map<String, Object> cuerpo = Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                "generationConfig", Map.of(
                        "responseMimeType", "application/json",
                        "responseSchema", esquemaJson,
                        "temperature", 0.7
                )
        );

        JsonNode respuesta;
        try {
            respuesta = restClient.post()
                    .uri("/models/" + modelo + ":generateContent?key=" + codificar(apiKey))
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .body(cuerpo)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException e) {
            log.warn("evento=error_llamada_gemini motivo={}", e.getMessage());
            throw new IllegalStateException("No se pudo contactar al proveedor de IA. Intenta de nuevo en un momento.", e);
        }

        String textoJson = extraerTexto(respuesta);
        return parsearYValidar(textoJson, req.cantidad());
    }

    private String construirPrompt(GenerarPreguntasRequest req) {
        return """
                Eres un generador de preguntas de examen para una plataforma de trivia
                educativa universitaria llamada QuizArena.

                Genera exactamente %d preguntas de OPCION MULTIPLE en español, de nivel
                universitario, sobre la materia "%s", enfocadas en el tema: "%s".

                Reglas estrictas:
                - Cada pregunta debe tener EXACTAMENTE 4 opciones de respuesta.
                - Exactamente UNA opcion por pregunta debe tener "esCorrecta": true; las
                  otras 3 deben ser "esCorrecta": false.
                - Las opciones incorrectas deben ser plausibles, no obviamente absurdas.
                - No repitas preguntas ni opciones entre si.
                - No incluyas numeracion, prefijos como "Pregunta 1:", ni explicaciones
                  adicionales: solo el enunciado y las opciones.
                - Responde unicamente con el JSON pedido.
                """.formatted(req.cantidad(), req.materia(), req.tema());
    }

    private String extraerTexto(JsonNode respuesta) {
        JsonNode texto = respuesta
                .path("candidates").path(0)
                .path("content").path("parts").path(0)
                .path("text");
        if (texto.isMissingNode() || texto.asText().isBlank()) {
            throw new IllegalStateException("El proveedor de IA no devolvió contenido utilizable.");
        }
        return texto.asText();
    }

    // Visibilidad de paquete a proposito: permite probar la validacion
    // directamente, sin tener que simular la llamada HTTP a Gemini.
    List<PreguntaGeneradaDTO> parsearYValidar(String textoJson, int cantidadPedida) {
        JsonNode raiz;
        try {
            raiz = mapper.readTree(textoJson);
        } catch (Exception e) {
            throw new IllegalStateException("La respuesta de la IA no fue un JSON válido.", e);
        }

        List<PreguntaGeneradaDTO> resultado = new ArrayList<>();
        for (JsonNode nodoPregunta : raiz.path("preguntas")) {
            String enunciado = nodoPregunta.path("enunciado").asText("").strip();
            if (enunciado.isBlank()) continue;

            List<OpcionGeneradaDTO> opciones = new ArrayList<>();
            int correctas = 0;
            for (JsonNode nodoOpcion : nodoPregunta.path("opciones")) {
                String texto = nodoOpcion.path("texto").asText("").strip();
                if (texto.isBlank()) continue;
                boolean esCorrecta = nodoOpcion.path("esCorrecta").asBoolean(false);
                if (esCorrecta) correctas++;
                opciones.add(new OpcionGeneradaDTO(texto, esCorrecta));
            }

            // Solo aceptamos preguntas bien formadas: 2+ opciones y exactamente una correcta.
            if (opciones.size() >= 2 && correctas == 1) {
                resultado.add(new PreguntaGeneradaDTO(enunciado, opciones));
            }
        }

        if (resultado.isEmpty()) {
            throw new IllegalStateException("La IA no generó ninguna pregunta válida. Intenta con otro tema.");
        }

        return resultado.size() > cantidadPedida ? resultado.subList(0, cantidadPedida) : resultado;
    }

    private String codificar(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }
}
