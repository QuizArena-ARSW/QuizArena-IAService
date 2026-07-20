# QuizArena · Servicio de IA (bono)

Microservicio independiente y sin estado que genera preguntas de opción
múltiple con IA (Google Gemini), a partir de una materia y un tema. No
guarda nada: solo devuelve borradores para que el usuario los revise y
decida cuáles agregar a un banco real (a través del Servicio de Identidad).

---

## Requisitos previos

- **Java 17** o superior
- **Maven**
- Una **API key gratuita de Google Gemini**: [aistudio.google.com](https://aistudio.google.com) → "Get API key" (no pide tarjeta).

---

## Puesta en marcha (local)

```bash
GEMINI_API_KEY=tu-api-key mvn spring-boot:run
```

Queda escuchando en **http://localhost:8083**.

## Probar el endpoint

```bash
curl -X POST http://localhost:8083/api/ia/preguntas \
  -H "Content-Type: application/json" \
  -d '{"materia":"Bases de Datos","tema":"Normalización","cantidad":5}'
```

Respuesta: una lista de preguntas, cada una con su `enunciado` y `opciones`
(4 opciones, exactamente una con `esCorrecta: true`) — el mismo formato que
espera `POST /api/bancos/{id}/preguntas` en el Servicio de Identidad.

---

## Estructura del proyecto

```
src/main/java/com/quizarena/ia/
├── ServicioIAApplication.java
├── dto/
│   ├── GenerarPreguntasRequest.java   # materia, tema, cantidad
│   ├── PreguntaGeneradaDTO.java
│   └── OpcionGeneradaDTO.java
├── servicio/
│   └── ServicioGeneracionIA.java      # arma el prompt, llama a Gemini, valida la respuesta
└── controlador/
    └── IAController.java              # POST /api/ia/preguntas
```

## Por qué es un microservicio aparte

- No comparte base de datos ni estado con nada más: es una función pura
  (petición en lenguaje natural → preguntas estructuradas).
- Se puede escalar, desplegar o incluso apagar independientemente de los
  otros 3 servicios sin afectar el resto de la plataforma.
- Aísla la dependencia de un proveedor externo de IA (y su costo/latencia)
  del resto del sistema.

## Seguridad

No valida JWT por su cuenta: solo es alcanzable a través del **API
Gateway**, que ya exige un token válido para cualquier ruta fuera de
`/api/auth`. La API key de Gemini se pasa por variable de entorno, nunca se
sube al repo.
