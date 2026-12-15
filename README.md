# Epic Fight Layer Bridge (Forge 1.20.1) - v1.2.0

Addon cliente que hace que las capas de render de otros mods (energy swirl de Iron's Spells,
piel/alas/cuernos de Antimagic, etc.) se dibujen en el modo combate de Epic Fight.

## Como funciona
En modo combate Epic Fight solo dibuja las capas vanilla que tienen una `PatchedLayer` registrada. Este addon
registra una capa propia que recorre las capas vanilla del jugador y, para las que Epic Fight no conoce:
1. `PoseBinder` copia cada frame la pose de los huesos de Epic Fight (Head, Chest, Arm_R/L, Thigh_R/L)
   a las partes del modelo vanilla del jugador.
2. Dibuja la capa vanilla tal cual, por el camino normal de render (compatible con shaders).

Dato clave: las matrices que Epic Fight pasa a las capas son la pose COMPLETA de cada hueso en el espacio del modelo
(el mesh multiplica por `Joint.getToOrigin()` al dibujar), asi que el movimiento desde el reposo es `pose * toOrigin`.

## Modos (config `epicfight_layer_bridge-client-1.2.toml`)
- `bind` (por defecto): lo de arriba.
- `direct`: dibuja la capa vanilla sin posar el modelo.
- `hide`: no dibujar.
Reglas por nombre de clase en `rules`. Con `logLayers = true` el log muestra el modo de cada capa y un diagnostico
de la pose (`[EF Layer Bridge]`). `posesAreSkinning` es solo para diagnostico.

## Compilar
El workflow de GitHub Actions compila el proyecto automaticamente (pestana Actions -> artefacto).
Se usa Java 17, Gradle 8.1.1, Forge 1.20.1 y Epic Fight 20.14.17.
El jar resultante va en `mods/` junto a Epic Fight, solo en el cliente.
