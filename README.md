# 🔋 Carga JAT

App Android que dice **en cuánto tiempo se llena la batería**, según el cargador que esté conectado.

**Descargar:** sección *Releases* → `CargaJAT.apk` (se compila sola con GitHub Actions en cada cambio).

## Qué muestra
- **Se llena (100 %) en:** tiempo que falta y **a qué hora** queda lista. También cuánto falta para el 90 % y el 80 %.
- **Cargador conectado:** tipo (pared, USB, inalámbrico), velocidad (lenta, normal, rápida, súper rápida), vatios, corriente, voltaje y temperatura.
- **Mis cargadores:** cada cargador que usa, con cuánto tardaría en llenar desde el % actual y de 0 a 100 %. Así se compara cuál carga más rápido.
- **Últimas cargas:** con qué cargador, de qué % a qué % y cuánto tardó.
- **Notificación** con el tiempo que falta y **aviso con sonido** al llegar al % elegido (80, 85, 90, 95 o 100 %).

## Cómo aprende cada cargador
Android no puede saber la marca del cargador, así que:
1. La primera vez que conecta uno, la app lo guarda como "Cargador de pared" (o USB / inalámbrico).
2. Toque **"¿Es otro cargador? Cambiar"** para ponerle nombre (ej. "Original Xiaomi", "Cargador del carro").
3. La app mide cuánto tarda en subir cada 1 % y lo recuerda. Mientras más lo use, más exacto es el tiempo.
4. La próxima vez que lo conecte, elija el mismo nombre y el cálculo sale de una vez.

## Respaldo
- Todo se guarda solo en `Descargas/CargaJAT/respaldo_carga_jat.json`.
- Si reinstala la app: ⚙ → **Recuperar respaldo** → elija ese archivo.
