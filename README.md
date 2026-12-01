# Esclavo 2000 — Mod para Minecraft 1.21.1 
Mod: Esclavo 2000 version: minecraft forge 1.21.1 
---
Integrantes:  Jeshua Méndez Garcia 24430 ,
Angela Rubi Garza Tellez 24589 ,
César Alexis Vargas Avila 25097

Esclavo 2000 es un mod para Minecraft Forge 1.21.1 que introduce a un pequeño compañero capaz de seguir al jugador, interactuar mediante un menú personalizado y conectarse  con un panel de telemetría en Python a través local en "http://127.0.0.1:8765". El objetivo del proyecto es combinar la jugabilidad de un asistente dentro del mundo con algoritmos de búsqueda y toma de decisiones visibles desde fuera del juego.

En su estado actual, el mod es funcional que aparece cerca del jugador al entrar al mundo, responde al click derecho desplegando su interfaz de opciones y sincroniza con el servidor local en Python. Dentro de las funciones ya implementadas y completamente operativas se encuentran el seguimiento automático, la posibilidad de subirlo al hombro, alimentarlo para recuperar salud y hambre, renombrarlo como tu deseas, pedirle chistes o acertijos periódicos sin repetición, jugar partidas de Gato con inteligencia artificial Minimax y Timbiriche contra el bot y su toma de desiciones se mostrara en el panel, utilizar la ruleta de minerales y para darle funcion tendras que entregarle un solo diamante, equiparle protección con durabilidad gradual según el material, ejecutar una búsqueda en anchura (BFS) en un radio de 30 bloques para localizar y extraer el primer mineral cercano aplicando el tema de Búsqueda Ciega (BFS) y utilizar el sistema de crafteo inteligente que se basa a lo mismo la primera combinación que encuentre te lo dará basado en las recetas cargadas en el servidor.

COMO ABRIRLO?!!!!

Primero abre el dashboard usando la terminal de visual en la carpeta de solo Python poniendo el siguiente codigo: python dashboard\main_server.py
se mostrara un link "http://127.0.0.1:8765" abre desde un navegador web.

Ya teniendo el panel abierto, abres minecraft con la terminal desde la carpeta "forge-1.21.1-52-1-20-mdk" ejecutando el siguiente codigo:  
.\gradlew runClient
