# Instrucciones para ChatGPT (compilar el mod)

Contexto: este repo es un mod de Minecraft Forge 1.20.1 (Java 17, ForgeGradle 6, Gradle 8.1.1).
El usuario no programa; tu tarea es subir el repo, compilar y entregar el .jar.

## Pasos
1. Sube el contenido de esta carpeta al repositorio de GitHub.
2. El workflow `.github/workflows/build.yml` compila solo con cada push. Abre la pestana Actions,
   espera a que termine y descarga el artefacto `epicfight_layer_bridge` (contiene el .jar).
3. Si la compilacion falla, lee el log, corrige SOLO lo necesario en `src/main/java/com/tiago/efbridge/`,
   haz commit y repite hasta que compile. Los fallos probables son un import, un nombre de metodo de la API de Epic Fight o de JOML en PoseBinder.java; la API
   de Epic Fight 20.14.17 y mapeos oficiales 1.20.1.
4. Entrega al usuario el .jar final.

## No cambies
- La idea del mod: registrar una capa custom (`BridgeLayer`) en el renderer de jugador de Epic Fight
  mediante `PatchedRenderersEvent.Modify` y puentear las capas vanilla que Epic Fight no conoce.
- La version de Epic Fight 20.14.17 ni las versiones de Forge/Minecraft.

## Para el usuario (despues)
- El jar va en `mods/` del cliente, junto a Epic Fight 20.14.17. No hace falta en el servidor.
- Al primer arranque se crea `config/epicfight_layer_bridge-client-1.2.toml`.
