package com.quizarena.ia.dto;

/** Una opcion de respuesta generada por IA. Mismo shape que espera BancoController.agregarPregunta. */
public record OpcionGeneradaDTO(String texto, boolean esCorrecta) {}
