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
- **Listas en vivo, opcionales**, si la compilás con tu propio proyecto Firebase.

## Instalar
Bajá `ListaDomestica.apk` de la página de versiones (*Releases*) y abrilo en el teléfono. Necesita
Android 8 o posterior.

## Privacidad
El APK publicado acá no pide permiso de Internet: no puede enviar nada a nadie. Las listas quedan
en el teléfono y, si lo tenés activado, en la copia de seguridad de Android de tu cuenta.

## Compilar
Abrí la carpeta con Android Studio, o corré `./gradlew assembleDebug` con Java 17 y el SDK de Android.
Kotlin, Jetpack Compose y Room.

### Listas en vivo con tu propio Firebase
Permiten que varias personas usen la misma lista a la vez. No están en el APK publicado porque
necesitan un servidor, y cada quien debería usar el suyo:

1. Creá un proyecto en Firebase, con una app Android `ar.com.listadomestica`.
2. Habilitá el acceso **Anónimo** en Authentication y creá la base en Firestore, en modo producción.
3. Publicá las reglas de `firebase/firestore.rules`. Es un paso manual, cada vez que cambien.
4. Guardá el `google-services.json` del proyecto en `app/` y compilá.

"Compartir en vivo" crea una invitación de 48 horas. Funciona sin señal y se pone al día al volver.
El contenido se cifra en el teléfono (AES-256-GCM) y la clave va en la invitación, nunca al servidor.

- **Quien administra el servidor no ve** nombres de listas ni de artículos, notas, ni qué falta.
- **Sí ve** cuántas listas y artículos hay, su tamaño aproximado, cuándo cambian, qué identidades
  anónimas participan y desde qué dirección se conectan.
- **Podría** borrar datos o devolver una versión vieja de un artículo.
- Quien deja una lista pierde el acceso, pero la clave no cambia.
- El cifrado no fue revisado por un especialista.

## Cómo está hecho
- La pantalla lee siempre la base local. `LiveSync` copia en ella lo que llega del servidor.
- `LiveLists` es lo único que la app conoce del servicio. Para usar otro en lugar de Firebase
  alcanza con escribir otra implementación.
- Si cambian las tablas de `ShoppingData.kt`, hay que subir `version` y escribir la migración.
- Cada propuesta se prueba en GitHub: lógica, reglas de acceso y uso real en un emulador, incluida
  la actualización desde la versión anterior.
- El APK se firma con una clave que está solo en los secretos de GitHub y en la copia del dueño
  (`firma/crear-firma.sh`).

## Licencia
[GPL-3.0](LICENSE). Podés usarla, modificarla y compartirla; si repartís una versión, tenés que
compartir también su código. Se ofrece sin garantía.

## Autoría
El proyecto fue concebido, dirigido y validado por su responsable, utilizando herramientas de
inteligencia artificial como asistencia durante el proceso de diseño e implementación.
