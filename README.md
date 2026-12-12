# NHB — remapeo de botones (v0.1.0)

NHB es una reimplementación propia, desde cero, de las funciones de **Button Mapper**
(paquete `flar2.homebutton` de flar2), pensada para el Galaxy Note 9 (Android 10)
sin root, usando **Shizuku** y el **servicio de accesibilidad**.

## Qué hace

Permite asignar una acción distinta a cada gesto de cada botón de hardware:

| Gesto | |
|---|---|
| 1 toque | ✓ |
| 2 toques | ✓ |
| pulsación larga | ✓ |

**Botones:** Inicio, Atrás, Recientes, Volumen +, Volumen −, Bixby/Asistente,
Cámara y botón de auricular.

**Acciones**

- **Navegación:** Atrás, Inicio, Recientes, Última app, Pantalla dividida
- **Multimedia:** Play/Pausa, Siguiente, Anterior, Volumen ±, Panel de volumen
- **Sistema:** Linterna, Captura de pantalla, Rotar pantalla, Apagar pantalla,
  Menú de apagado, Silenciar / Vibrar / Con sonido, No molestar ON/OFF,
  Bloquear rotación, Alternar Bluetooth/WiFi, Brillo ±
- **Abrir:** una app instalada (por paquete), una URL, Ajustes, Cámara
- **Avanzado:** Asistente de voz, Cerrar app en primer plano, Comando shell
  personalizado, Enviar broadcast (compatible con Tasker)

## Cómo funciona en Android 10 (sin root)

1. **Servicio de accesibilidad** → recibe las pulsaciones de los botones de hardware.
   Es la única vía sin root para ver las teclas físicas en Android 10.
2. **Shizuku (uid 2000)** → ejecuta las acciones avanzadas que la API pública no permite
   (captura de pantalla, rotar, última app, shell, etc.).

## Límite importante en Android 10

Button Mapper puede interceptar y **consumir** las teclas de Inicio/Atrás/Recientes
sin root porque usa una ROM/versión donde el sistema lo permite (o root). En el
Note 9 con Android 10 y sin root:

- el servicio de accesibilidad **sí recibe** las teclas, pero el sistema las entrega
  también a la app en primer plano (el evento no siempre se puede "absorber");
- por eso las acciones se ejecutan **además** del comportamiento normal del botón.

Las acciones que dependen de Shizuku requieren tener Shizuku corriendo y conceder
el permiso a NHB desde la propia app (botón "Pedir permiso").

## Compilación

La app se compila **en GitHub Actions** (no en el teléfono, por falta de RAM).
El workflow `.github/workflows/build.yml` genera `NHB-APK` como artefacto,
firmado con el keystore propio (Secrets) para que los builds sean actualizables
entre sí con `pm install -r`.

## Estado

v0.1.0 — primera versión funcional: UI de mapeo, motor de acciones, servicio de
accesibilidad y puente Shizuku.
