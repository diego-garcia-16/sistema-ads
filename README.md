# Sistema Distribuido de Gestión de Solicitudes Clínicas

> Proyecto de Ingeniería de Software — Segundo Parcial 2026
> Arquitectura distribuida Java/Maven reinterpretada como sistema hospitalario interdepartamental.

---

## Descripción

Sistema de red distribuida implementado en Java que simula la gestión de solicitudes clínicas entre estaciones médicas y departamentos hospitalarios. Los médicos envían solicitudes de estudios (laboratorio, rayos X, imagenología, cultivos) a través de una red de nodos que enrutan los mensajes hasta el departamento correspondiente, el cual procesa y devuelve el resultado al médico solicitante.

---

## Arquitectura

```
  [Estación Médica 1]        [Módulo de Urgencias]
   CelulaSolicitante1         CelulaSolicitante2
         |                          |
         └──────────┬───────────────┘
                    ▼
         ┌─────────────────────┐
         │   Red Hospitalaria   │
         │  Nodo1 ←→ Nodo2    │
         │    ↕         ↕      │
         │  Nodo4 ←→ Nodo3    │
         └─────────────────────┘
                    |
        ┌───────────┼───────────┐
        ▼           ▼           ▼
  [Laboratorio]  [Rayos X]  [Imagenología]  [Cultivos]
```

### Componentes

| Módulo | Puerto | Rol |
|--------|--------|-----|
| `Nodo1` | 31013 | Nodo de enrutamiento hospitalario |
| `Nodo2` | 31014 | Nodo de enrutamiento hospitalario |
| `Nodo3` | 31011 | Nodo de enrutamiento hospitalario |
| `Nodo4` | 31012 | Nodo de enrutamiento hospitalario |
| `CelulaSolicitante1` | — | Estación Médica — Dr. García |
| `CelulaSolicitante2` | — | Módulo de Urgencias |
| `CelulaLaboratorio` | 31014 | Departamento de Laboratorio Clínico |
| `CelulaRayosX` | 31013 | Departamento de Rayos X |
| `CelulaRayosX2` | 31014 | Departamento de Rayos X (instancia 2) |
| `CelulaImagenologia` | 31011 | Departamento de Imagenología |
| `CelulaCultivos` | 31012 | Departamento de Cultivos Microbiológicos |

---

## Protocolo de Comunicación

Cada mensaje viaja encapsulado en `ProtocoloMensaje` con los siguientes campos:

| Campo | Tipo | Descripción |
|-------|------|-------------|
| `destinatario` | `short` | `1` = solicitud (broadcast) · `2` = respuesta (retorno) |
| `numeroServicio` | `short` | 1=Lab · 2=RayosX · 3=Imagen · 4=Cultivos |
| `huella` | `byte[8]` | Identificador truncado del solicitante |
| `hashEvento` | `String` | Folio único UUID para deduplicación |
| `mensaje` | `String` | Payload JSON con datos clínicos |

### Payload JSON de solicitud
```json
{
  "tipoEstudio": "laboratorio",
  "pacienteId": 243403,
  "prioridad": 1
}
```

### Payload JSON de respuesta
```json
{
  "resultado": "Glucosa: 83 mg/dL | Hemoglobina: 14.2 g/dL | Leucocitos: 7.8 mil/µL",
  "departamento": "Laboratorio Clínico",
  "folio": "uuid-...",
  "huella": "..."
}
```

---

## Flujo de una Solicitud

1. El médico selecciona paciente, prioridad y tipo de estudio en la UI
2. `CelulaSolicitante` envía el mensaje al nodo conectado con `destinatario=1`
3. Los nodos hacen **broadcast** a vecinos y células, evitando duplicados por `hashEvento`
4. El departamento correspondiente recibe, procesa y genera el resultado
5. El departamento responde con `destinatario=2`
6. El nodo entrega la respuesta tanto a sus **vecinos** como a las **células del mismo nodo**
7. `CelulaSolicitante` filtra por folio pendiente y muestra el resultado en pantalla

---

## Requisitos

- Java 17+
- Apache Maven 3.8+
- NetBeans IDE (recomendado) o cualquier IDE compatible con Maven

---

## Ejecución

Orden recomendado de arranque:

```bash
# 1. Compilar todos los módulos
cd Nodo1 && mvn package
cd ../Nodo2 && mvn package
# ... repetir para cada módulo

# 2. Levantar los 4 nodos primero
java -jar Nodo1/target/Nodo1-1.0.jar
java -jar Nodo2/target/Nodo2-1.0.jar
java -jar Nodo3/target/Nodo3-1.0.jar
java -jar Nodo4/target/Nodo4-1.0.jar

# 3. Levantar los departamentos
java -jar CelulaLaboratorio/target/CelulaLaboratorio-1.0.jar
java -jar CelulaRayosX/target/CelulaRayosX-1.0.jar
# ... etc.

# 4. Levantar las estaciones médicas
java -jar CelulaSolicitante1/target/CelulaSolicitante1-1.0.jar
java -jar CelulaSolicitante2/target/CelulaSolicitante2-1.0.jar
```

En NetBeans: clic derecho en cada proyecto → *Run*.

---

## Bug Resuelto ‒ Routing de Respuestas

**Síntoma:** El departamento procesaba la solicitud pero la respuesta nunca llegaba a la estación médica.

**Causa raÚ:** En `NodoServidor.manejarCliente`, cuando una célula enviaba `destinatario=2`, el nodo solo reenviaba a nodos vecinos — nunca a las otras células del mismo nodo.

**Solución aplicada** en los 4 nodos:
```java
if (esCelula) {
    // 1) reenviar a nodos vecinos
    for (Socket vecino : manager.getVecinos())
        enviarMensaje(mensaje, vecino);

    // 2) entregar directamente a células del mismo nodo
    for (Socket celula : manager.getCelulasConectadas())
        if (!celula.equals(socket)) enviarMensaje(mensaje, celula);
}
```

---

## Estructura del Proyecto

```
Sistema ADS/
├── Nodo1/              # Nodo hospitalario puerto 31013
├── Nodo2/              # Nodo hospitalario puerto 31014
├── Nodo3/              # Nodo hospitalario puerto 31011
├── Nodo4/              # Nodo hospitalario puerto 31012
├── CelulaSolicitante1/ # Estación Médica — Dr. García
├── CelulaSolicitante2/ # Módulo de Urgencias
├── CelulaLaboratorio/  # Departamento de Laboratorio
├── CelulaRayosX/       # Departamento de Rayos X
├── CelulaRayosX2/      # Rayos X instancia 2
├── CelulaImagenologia/ # Departamento de Imagenología
└── CelulaCultivos/     # Departamento de Cultivos
```

---

## Tecnologías

- **Java 17** — lenguaje principal
- **JavaFX** — interfaz gráfica de las estaciones médicas
- **Apache Maven** — gestión de dependencias y build
- **Log4j2** — logging del sistema
- **JSON (org.json)** — serialización del payload clínico
- **Sockets TCP** — comunicación entre nodos y células

---

*Proyecto desarrollado para el curso de Ingeniería de Software · 2026*
