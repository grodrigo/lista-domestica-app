# Lista Doméstica

Lista de compras para Android que no hay que escribir de nuevo cada semana. Sin publicidad y sin
cuentas.

Cada artículo existe una sola vez y está en uno de dos estados: **Falta comprar** o **Ya tenemos**.
Tocarlo lo pasa de un lado al otro. La misma lista sirve para comprar, para preparar la próxima
compra y para saber qué hay en casa.

- **Varias listas**, con notas o cantidades, buscador y sin artículos repetidos.
- **Aprende el orden del súper:** a medida que tildás, recuerda en qué orden vas encontrando las
  cosas y la próxima vez las muestra así. "Olvidar el orden" lo borra.
- **Se comparte por WhatsApp** u otra app. Quien recibe el mensaje puede pegarlo en la suya.
- **Respaldo** en un archivo, para cambiar de teléfono.
- **Listas en vivo, opcionales:** varias personas usan la misma lista a la vez, con tres
  palabras como invitación y sin crear cuentas.

## Instalar
Bajá `ListaDomestica.apk` de la página de versiones (*Releases*) y abrilo en el teléfono. Necesita
Android 8 o posterior.

## Privacidad
Las listas quedan en el teléfono y, si lo tenés activado, en la copia de seguridad de Android de tu
cuenta. La app solo guarda en Internet las listas que decidas compartir en vivo, y cifradas
(AES-256-GCM), con una clave que se crea en el teléfono.

Se entra con tres palabras, que sirven por 24 horas y no se suben. Mientras hay una invitación
vigente, el servidor guarda la clave de la lista cifrada con esas palabras; después se borra. Quien
lo administra podría intentar adivinarlas en ese lapso, con mucho cálculo. Alcanza para una lista de
compras; no la uses para secretos.

De una lista en vivo, quien administra el servidor:
- **no ve** nombres de listas ni de artículos, notas, ni qué falta;
- **sí ve** cuántos artículos hay, su tamaño aproximado, cuándo cambian, qué identidades anónimas
  participan y desde qué dirección se conectan;
- **podría** borrarla o devolver una versión vieja.

Quien deja una lista pierde el acceso, pero la clave no cambia. El cifrado no fue revisado por un
especialista.

## Límites de las listas en vivo
Es un servicio gratuito, sin garantía de disponibilidad y solo para listas como estas. Admite 200
artículos y 10 personas por lista, y 10 listas por teléfono. Si se agota o se corta, todo lo demás
sigue funcionando. Lo que se comparte es responsabilidad de quienes participan; se puede denunciar
un mal uso en *Issues*. No publiques las palabras de una invitación mientras estén vigentes.

## Compilar
Abrí la carpeta con Android Studio, o corré `./gradlew assembleDebug` con Java 17 y el SDK de Android.
Kotlin, Jetpack Compose y Room. Así sale sin listas en vivo ni permiso de Internet.

Para incluirlas, con tu propio proyecto Firebase en el plan gratuito:

1. Creá el proyecto, con una app Android `ar.com.listadomestica`, y guardá su `google-services.json` en `app/`.
2. Habilitá el acceso **Anónimo** en Authentication y creá la base en Firestore, en modo producción.
3. Publicá las reglas de `firebase/firestore.rules`. Es un paso manual, cada vez que cambien.
4. Registrá la app en App Check con Play Integrity y la huella SHA-256 de tu firma. Cuando veas que
   las solicitudes llegan verificadas, activá la exigencia para Firestore y Authentication.

## Cómo está hecho
- La pantalla lee siempre la base local. `LiveSync` copia en ella lo que llega del servidor.
- `LiveLists` es lo único que la app conoce del servicio. Para usar otro en lugar de Firebase
  alcanza con escribir otra implementación.
- Si cambian las tablas de `ShoppingData.kt`, hay que subir `version` y escribir la migración.
- Cada propuesta se prueba en GitHub: lógica, reglas de acceso y uso real en un emulador, incluida
  la actualización desde la versión anterior.
- El APK se firma con una clave que está solo en el secreto `PUBLICACION` de GitHub y en la copia del dueño
  (`firma/crear-firma.sh`).

## Licencia
[GPL-3.0](LICENSE). Podés usarla, modificarla y compartirla; si repartís una versión, tenés que
compartir también su código. Se ofrece sin garantía.

Permiso adicional, según la sección 7 de la GPL-3.0: podés combinar este programa con las bibliotecas
de Firebase y de los servicios de Google Play, y distribuir el resultado, aunque sus licencias no
sean compatibles con la GPL.

## Autoría
El proyecto fue concebido, dirigido y validado por su responsable, utilizando herramientas de
inteligencia artificial como asistencia durante el proceso de diseño e implementación.
