package com.quizarena.ia.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/** Pedido para generar preguntas nuevas con IA sobre una materia/tema. */
public record GenerarPreguntasRequest(
        @NotBlank String materia,
        @NotBlank String tema,
        @Min(1) @Max(15) int cantidad
) {}
