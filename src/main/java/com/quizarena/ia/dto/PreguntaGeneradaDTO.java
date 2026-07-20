package com.quizarena.ia.dto;

import java.util.List;

/** Una pregunta de opcion multiple generada por IA, pendiente de revision humana. */
public record PreguntaGeneradaDTO(String enunciado, List<OpcionGeneradaDTO> opciones) {}
