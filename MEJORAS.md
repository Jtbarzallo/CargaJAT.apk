# Lista de mejoras — Carga JAT

## Hecho
- [x] v1.0 (2026-11-27): pedido de Jorge: "Crea una aplicación que indique en qué tiempo se llega a cargar
      el teléfono, dependiendo del cargador al que esté conectado".
      Tiempo para 100 %, 90 % y 80 % con la hora en que queda lista; tipo de cargador (pared, USB, inalámbrico),
      velocidad, vatios, corriente, voltaje y temperatura (aviso si pasa de 42 °C).
      Aprende cada cargador por nombre (cuánto tarda en subir 1 % en cada tramo: 0-9 %, 10-19 %… 90-99 %),
      y compara cuánto tardaría cada cargador guardado. Cálculo: 1) lo aprendido del cargador ajustado a cómo
      va subiendo ahora, 2) si es nuevo, cómo va subiendo, 3) al inicio, por la corriente que entra.
      Servicio con notificación que mide aunque la app esté cerrada y vuelve al prender el teléfono.
      Aviso con sonido al llegar al % elegido. Historial de las últimas cargas. Letra grande y en negrita.

## Pendiente / ideas
- [ ] Gráfico de cómo subió el % en la última carga.
- [ ] Reconocer solo el cargador por sus vatios (sin tener que elegirlo).
- [ ] Juntar con el proyecto de enchufe inteligente (cortar la carga al 100 % y volver al 90 %).
- [ ] Recuperar el respaldo automáticamente al reinstalar (Android 13 no deja leer archivos de una instalación anterior sin permiso).

## Bitácora
- 2026-11-27: Creación de la app. Mismo esquema que Archivos JAT (Kotlin, sin librerías, compila en GitHub Actions,
  misma firma jat.keystore).
  Respaldo (regla JAT): cargadores, lo aprendido, ajustes e historial en Descargas/CargaJAT/respaldo_carga_jat.json
  (si ese archivo quedó de una instalación anterior y no se puede escribir, usa respaldo_carga_jat_2.json… _6).
  Se recupera con ⚙ → Recuperar respaldo.
- [x] 2026-11-30: pedido de Jorge: firma de autor **JanOceans** (olas verdes, "Jan" en verde) con "JAT – Jorge Andrés Toledo · Cuenca, Ecuador · mes y año de desarrollo" al pie de la pantalla. Fija abajo en la pantalla principal (Nov 2026).
- [x] 2026-11-30: pedido de Jorge: la firma JanOceans va dentro de una tarjeta blanca (letra oscura, "Jan" en verde), también en las apps de fondo oscuro.
- [x] 2027-01-01: ⬇ botón «Buscar actualización» con porcentaje de descarga. Pedido de Jorge
