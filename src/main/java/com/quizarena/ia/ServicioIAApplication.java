package com.quizarena.ia;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Punto de entrada del Servicio de IA de QuizArena (bono): genera preguntas
 * con Google Gemini a partir de una materia y un tema.
 * Arranca con: mvn spring-boot:run   (o ejecutando esta clase desde IntelliJ)
 */
@SpringBootApplication
public class ServicioIAApplication {
    public static void main(String[] args) {
        SpringApplication.run(ServicioIAApplication.class, args);
    }
}
