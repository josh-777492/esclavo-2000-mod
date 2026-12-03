# Esclavo 2000 — Mod para Minecraft 1.21.1 
Mod: Esclavo 2000 version: minecraft forge 1.21.1 
---
Integrantes:  Jeshua Méndez Garcia 24430 ,
Angela Rubi Garza Tellez 24589 ,
César Alexis Vargas Avila 25097


Ai Aplicada: Usamos el Tema de Busqueda Ciega (BFS) para busqueda de minerales y Crafteo Automatico y Machine learning en minijuegos de Gato y Tembiriche


Herramientas: Visual Studio (Python 3.11.9 - java 27.0.1.1 2026-11-17
Java(TM) SE Runtime Environment (build 27.0.1.1+4-22)
Java HotSpot(TM) 64-Bit Server VM (build 27.0.1.1+4-22, mixed mode, sharing) )

Esclavo 2000 es un mod para Minecraft Forge 1.21.1 que introduce a un pequeño compañero capaz de seguir al jugador, interactuar mediante un menú personalizado y conectarse  con un panel de telemetría en Python a través local en "http://127.0.0.1:8765". El objetivo del proyecto es combinar la jugabilidad de un asistente dentro del mundo con algoritmos de búsqueda y toma de decisiones visibles desde fuera del juego, un entretenimiento mas para hacer mucho mas interesante el mundo del jugador.

COMO ABRIRLO?!!!!

Primero abre el dashboard usando la terminal de visual en la carpeta de solo Python poniendo el siguiente codigo: python dashboard\main_server.py
se mostrara un link "http://127.0.0.1:8765" abre desde un navegador web.

Ya teniendo el panel abierto, abres minecraft con la terminal desde la carpeta "forge-1.21.1-52-1-20-mdk" ejecutando el siguiente codigo:  
.\gradlew runClient

(el procedimiento se puede hacer desde la terminal de Visual)

al iniciar tu mundo aparece cerca del jugador al entrar al mundo, responde al click derecho desplegando su interfaz de opciones y sincroniza con el servidor local en Python. Dentro de las funciones ya implementadas y completamente operativas se encuentran el seguimiento automático, la posibilidad de subirlo al hombro (En este caso se logo solo en la cabeza) otorgandote caiga lenta, alimentarlo para recuperar salud y hambre, renombrarlo como tu deseas, pedirle chistes o acertijos periódicos sin repetición, jugar partidas de Gato con inteligencia artificial  y Timbiriche contra el bot y su toma de desiciones se mostrara en el panel, utilizar la ruleta de minerales y para darle funcion tendras que entregarle un solo diamante, equiparle protección con durabilidad gradual según el material, ejecutar una búsqueda en anchura en un radio de 30 bloques para localizar y extraer el primer mineral cercano aplicando el tema de Búsqueda Ciega y utilizar el sistema de crafteo inteligente que se basa a lo mismo la primera combinación que encuentre te lo dará basado en las recetas cargadas usando BFS (Busqueda Ciega).
