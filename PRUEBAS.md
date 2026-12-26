# Pruebas

Qué comprobar antes de una versión importante. Lo automático corre en GitHub en cada propuesta, con un
teléfono y un Firebase simulados. Lo demás se prueba a mano, en teléfonos de verdad.

## Lista
| Prueba | Qué se espera | ¿Automática? |
|---|---|---|
| Uso sin Internet | La lista sigue funcionando | No |
| Dos teléfonos conectados | Los cambios llegan a los dos | Sí |
| Un teléfono desconectado | Al volver, envía lo suyo y recibe lo del otro | No |
| Dos personas cambian el mismo artículo | No se pierde nada inesperado | No |
| Salir de una lista compartida | Queda la copia propia | Sí |
| Invitación vencida | No deja entrar | Sí, en las reglas del servidor |
| Restaurar respaldo | Vuelven listas, notas e historial | En parte: falta elegir el archivo en el teléfono |
| Actualizar desde la versión anterior | No se pierden datos | Sí |
| Deslizar para «esta vez no» | Sale de lo que falta y nadie lo cuenta como compra | Sí |
| Widget | Muestra lo que falta y deja tildar, también con la app cerrada | Sí |
| Widget con una lista compartida y la app cerrada | Lo tildado le llega a la otra persona | No |
| Reiniciar el teléfono | Las listas y el widget siguen igual | No |
| Instalar desde cero | Se entiende sin explicaciones | No: que lo pruebe alguien que no la conoce |

## Cómo hacer las que son a mano
Con dos teléfonos, A y B, y una lista compartida de prueba.

1. **Sin Internet.** A en modo avión: tildar, agregar, editar y borrar. Cerrar la app y volver a abrirla.
   Todo tiene que seguir ahí.
2. **Volver a conectarse.** Con A todavía sin Internet, tildar en B otras cosas. Sacar el modo avión en A.
   Los dos tienen que quedar iguales en menos de un minuto.
3. **El mismo artículo.** Los dos sin Internet. A tilda la leche y B le cambia la nota. Al conectarse tienen
   que quedar las dos cosas. Si los dos cambian la nota, queda la que llega última al servidor: es lo esperado.
4. **Widget compartido.** Cerrar la app en A y tildar en su widget. Mirar en B cuánto tarda en llegar.
5. **Reinicio.** Tildar algo en A, reiniciar el teléfono y mirar el widget antes de abrir la app.
6. **Respaldo.** Guardarlo en A, abrirlo en B con «Sumar» y comparar las listas.

## Resultados
| Fecha | Versión | Teléfonos | Qué se probó | Resultado |
|---|---|---|---|---|
