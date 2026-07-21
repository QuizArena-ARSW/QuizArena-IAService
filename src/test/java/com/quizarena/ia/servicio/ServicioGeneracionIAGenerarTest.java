package com.quizarena.ia.servicio;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quizarena.ia.dto.GenerarPreguntasRequest;
import com.quizarena.ia.dto.PreguntaGeneradaDTO;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.http.HttpMethod.POST;

/**
 * generar() es la parte de ServicioGeneracionIA que llama de verdad a
 * Gemini por HTTP. Se prueba con MockRestServiceServer (un servidor HTTP
 * simulado que intercepta la peticion saliente): nunca sale trafico real a
 * Internet ni se gasta cuota real de la API.
 */
class ServicioGeneracionIAGenerarTest {

    private static final String URL_BASE = "https://generativelanguage.googleapis.com/v1beta";

    private ServicioGeneracionIA construirServicio(RestClient.Builder builder, String apiKey) {
        return new ServicioGeneracionIA(builder, new ObjectMapper(), apiKey, "gemini-flash-latest", URL_BASE);
    }

    /** El JSON que Gemini envuelve en candidates[0].content.parts[0].text (texto, no objeto anidado). */
    private String respuestaGeminiCon(String textoInterno) throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        String envoltura = """
                {"candidates":[{"content":{"parts":[{"text": %s}]}}]}
                """.formatted(mapper.writeValueAsString(textoInterno));
        return envoltura;
    }

    @Test
    void generarDevuelveLasPreguntasQueRespondeGemini() throws Exception {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        String textoInterno = """
                {"preguntas": [{"enunciado": "¿Capital de Francia?", "opciones": [
                    {"texto": "Madrid", "esCorrecta": false}, {"texto": "Paris", "esCorrecta": true}]}]}
                """;
        server.expect(method(POST))
                .andRespond(withSuccess(respuestaGeminiCon(textoInterno), MediaType.APPLICATION_JSON));

        ServicioGeneracionIA servicio = construirServicio(builder, "clave-de-prueba");
        List<PreguntaGeneradaDTO> resultado = servicio.generar(new GenerarPreguntasRequest("Geografía", "Capitales", 1));

        assertThat(resultado).hasSize(1);
        assertThat(resultado.get(0).enunciado()).isEqualTo("¿Capital de Francia?");
        server.verify();
    }

    @Test
    void generarLanzaExcepcionClaraSiGeminiRespondeConError() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(method(POST)).andRespond(withServerError());

        ServicioGeneracionIA servicio = construirServicio(builder, "clave-de-prueba");

        assertThatThrownBy(() -> servicio.generar(new GenerarPreguntasRequest("Geografía", "Capitales", 1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No se pudo contactar al proveedor de IA");
    }

    @Test
    void generarLanzaExcepcionSiGeminiNoDevuelveTextoUtilizable() throws Exception {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(method(POST))
                .andRespond(withSuccess("{\"candidates\": []}", MediaType.APPLICATION_JSON));

        ServicioGeneracionIA servicio = construirServicio(builder, "clave-de-prueba");

        assertThatThrownBy(() -> servicio.generar(new GenerarPreguntasRequest("Geografía", "Capitales", 1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no devolvió contenido utilizable");
    }

    @Test
    void generarSinApiKeyConfiguradaFallaSinLlamarANadie() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        // Ninguna peticion esperada: si el servicio llamara a Gemini igual, server.verify() fallaria.

        ServicioGeneracionIA servicio = construirServicio(builder, "");

        assertThatThrownBy(() -> servicio.generar(new GenerarPreguntasRequest("Geografía", "Capitales", 1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("GEMINI_API_KEY");
        server.verify();
    }
}
