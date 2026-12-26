# Hoja de ruta

Ideas y decisiones, para retomar sin empezar de cero. No es una promesa ni tiene fechas.

**La regla:** la app se adapta a cómo ya se hacen las compras. Si algo obliga a cargar datos o a
aprender a usarla, no entra.

## Hecho
- **0.10** — Deslizar para «esta vez no», que no cuenta como compra, y ver hace cuánto se compró cada cosa.
- **0.9.1** — Muestra entre cuántos se comparte la lista y qué versión está instalada.
- **0.9** — Widget para ver y tildar lo que falta. La app empieza a anotar cuándo se compra cada cosa.
- **0.8** — Invitación con tres palabras.
- **0.6 y 0.7** — Listas en vivo cifradas y con límites.
- **0.4** — Aprende el orden del súper.

## Ahora: usarla
Unas semanas de compras reales con la 0.10, y las [pruebas](PRUEBAS.md) que se hacen a mano. Mirar si el
widget y deslizar resultan cómodos, y juntar historia de compras para el paso siguiente.

## Después: «puede que falte»
Que la lista se arme sola: «Hace cinco semanas que no comprás café, ¿falta?». Se acepta con un toque.

- Los datos ya se guardan: tabla `purchases`, solo en el teléfono.
- Sugerir recién con tres compras o más de un artículo, y cuando pasó más tiempo que el habitual entre ellas.
- Cada artículo lleva su propio ritmo, así que da igual si la compra es chica o grande. Usar el intervalo del
  medio y no el promedio, para que una compra enorme de papel higiénico no lo arruine. No pedir cantidades.
- «Esta vez no» sobre una sugerencia la hace esperar. Lo tildado con la 0.9 puede incluir cosas que ya había.
- Pocas sugerencias a la vez, dentro de «Ya tenemos», sin notificaciones. Que se puedan descartar.
- Antes de hacerlo, mirar con datos reales si habría acertado.
- Sirve igual para filtros, garrafa o alimento de mascotas.

## Más adelante: Play Store
No hacen falta más funciones para publicarla. Falta esto:

- Pasar las [pruebas](PRUEBAS.md) en teléfonos de verdad.
- Apuntar a la versión de Android que Google exija en ese momento (API 36 desde el 31 de agosto de 2026).
- Generar un AAB, que es el formato que pide la tienda, además del APK.
- Decidir la firma: usar la actual en Play permite actualizar sin desinstalar.
- Política de privacidad en una página y accesible desde la app, y la declaración de datos.
- Exigir App Check, cuando las solicitudes lleguen verificadas. La app ya lo incluye.
- Que lo primero que se ve al instalar se entienda solo, sin tener que borrar los artículos de ejemplo.
- Ficha de la tienda, y que la invitación lleve ahí en lugar de a GitHub.
- Prueba cerrada con familias. Las cuentas personales nuevas necesitan 12 personas durante 14 días.

## Solo si hace falta
| Idea | Cuándo |
|---|---|
| Elegir qué lista muestra cada widget | Si se usan varias listas a diario. Hoy muestra la última abierta. |
| Un recorrido por cada súper | Si se va seguido a dos y molesta tener una lista para cada uno. |
| Que una compra valga en dos listas | Si se compra lo mismo en dos lugares, con una lista para cada uno, y molesta. |
| Página web para quien tiene iPhone | Si aparece alguien con quien compartir. |
| Límite de cambios por minuto en el servidor | Si alguien abusa. En el plan gratuito, lo peor es que lo compartido se corte por ese día. |
| Otro servicio en lugar de Firebase (por ejemplo, ntfy) | Si Firebase deja de servir. Alcanza con otra implementación de `LiveLists`. |

## Descartado
- **Precios, ofertas, recetas y menús:** otras apps ya lo hacen, y convierten a esta en otra cosa.
- **Existencias y vencimientos:** obligan a cargar datos todo el tiempo.
- **Código de barras:** más lento que tocar un nombre que ya está.
- **Botón de voz:** el micrófono del teclado ya sirve.
- **Sugerir cosas que se compran juntas:** necesita muchos datos y acertaría poco.
- **Inteligencia artificial:** no hay un problema que la necesite.
