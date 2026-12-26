# Lista Doméstica

**La lista del súper que no hay que volver a escribir.** App para Android, gratuita, sin publicidad y
sin cuentas.

<p>
  <img src="docs/lista.png" width="260" alt="Pantalla principal: arriba lo que falta comprar, abajo lo que ya hay en casa">
  &nbsp;
  <img src="docs/invitacion.png" width="260" alt="Invitación a una lista compartida, con tres palabras">
</p>

## Para qué sirve
En casa compramos casi siempre lo mismo, pero la lista se arma de cero cada vez. Acá cada artículo se
anota una sola vez y está de un lado o del otro: **Falta comprar** o **Ya tenemos**. Lo tocás y cambia
de lado.

- **Aprende el orden del súper.** A medida que tildás, recuerda en qué orden encontrás las cosas, y la
  próxima vez las muestra así.
- **Se comparte.** Como mensaje de WhatsApp, o en vivo: varias personas con la misma lista, y lo que
  tilda una lo ven las demás.
- **Funciona sin señal.** Todo está en el teléfono.
- **Varias listas,** con notas o cantidades. También sirve para la ferretería o la valija.
- **Respaldo** en un archivo, para cambiar de teléfono.

## Cómo se usa
1. **Anotá** lo que comprás siempre, en el campo de abajo. Se hace una sola vez.
2. **En casa,** cuando se termina algo, tocalo en «Ya tenemos»: pasa a «Falta comprar».
3. **En el súper,** tocá cada cosa cuando la ponés en el changuito.
4. Si te equivocás, tocá **Deshacer**. Con el lápiz cambiás el nombre o agregás una nota.

En el menú **⋮** está el resto: listas nuevas, pegar una lista que te mandaron, compartir y respaldos.

**Para compartir en vivo:** ⋮ → «Compartir en vivo», y pasale las tres palabras a quien quieras. La otra
persona toca ⋮ → «Unirme a una lista» y las escribe. Sirven por 24 horas.

## Instalar
1. En el teléfono, abrí [la última versión](../../releases/latest) y bajá `ListaDomestica.apk`.
2. Abrilo y aceptá instalar desde el navegador. Android puede avisar que no conoce al desarrollador.

Necesita Android 8 o posterior. Las versiones nuevas se instalan encima, sin perder las listas.

## Privacidad
- **Las listas quedan en tu teléfono.** No hay cuentas, publicidad ni estadísticas de uso.
- **Solo se suben las que compartas en vivo,** cifradas en el teléfono. Quien administra el servidor no
  puede leer qué hay en ellas. Sí ve cuántos artículos tienen, cuándo cambian y desde qué dirección de
  Internet.
- **No es para secretos.** Mientras una invitación está vigente, la clave de la lista queda protegida por
  esas tres palabras, y el cifrado no fue revisado por un especialista.

Compartir en vivo es un servicio gratuito y limitado: 200 artículos y 10 personas por lista, y 10 listas
por teléfono. Puede cortarse; el resto de la app sigue andando. Lo que se comparte es responsabilidad de
quienes participan.

## Problemas e ideas
Contalos en [Issues](../../issues), con el modelo del teléfono y qué estabas haciendo. No publiques las
palabras de una invitación vigente.

---

# Para quienes programan

Kotlin, Jetpack Compose y Room. Para compilar hace falta Java 17 y el SDK de Android, o Android Studio:

```
git clone https://github.com/grodrigo/lista-domestica-app
cd lista-domestica-app
./gradlew installDebug        # instala en el teléfono conectado
./gradlew testDebugUnitTest   # pruebas
```

Así sale completa menos las listas en vivo, y sin permiso de Internet.

## Publicar tu propia versión
1. Hacé un *fork* y habilitá Actions en la pestaña del mismo nombre.
2. Cambiá `applicationId` en `app/build.gradle.kts`, para que no choque con esta app.
3. Creá tu clave de firma con `firma/crear-firma.sh`. El script explica qué hacer con el resultado: se
   guarda en GitHub como el secreto `PUBLICACION`. No la pierdas: sin ella no podés actualizar tu app.
4. Cada cambio que entra a `main` se prueba y publica un APK en *Releases*.

## Listas en vivo con tu propio Firebase
Alcanza el plan gratuito, sin tarjeta.

1. Creá un proyecto con una app Android que tenga tu `applicationId`. Guardá su `google-services.json` en
   `app/` para compilar, y pasáselo a `crear-firma.sh` para publicar.
2. En Authentication, habilitá el acceso **Anónimo**. En Firestore, creá la base en modo producción.
3. Publicá las reglas de [`firebase/firestore.rules`](firebase/firestore.rules). Es a mano, y hay que
   repetirlo cada vez que cambien.
4. Recomendado: registrá la app en App Check, con Play Integrity y la huella SHA-256 que muestra
   `crear-firma.sh`. Exigilo recién cuando veas que las solicitudes llegan verificadas.

## Cómo está hecho
- La pantalla lee siempre la base local. [`LiveSync`](app/src/main/java/ar/com/listadomestica/live/LiveSync.kt)
  copia en ella lo que llega del servidor.
- [`LiveLists`](app/src/main/java/ar/com/listadomestica/live/LiveLists.kt) es lo único que la app conoce
  del servicio. Para usar otro en lugar de Firebase, alcanza con escribir otra implementación.
- Cada lista es un documento cifrado con AES-256-GCM. Las reglas controlan quién entra y cuánto guarda.
- Si cambian las tablas de `ShoppingData.kt`, hay que subir `version` y escribir la migración.
- Cada propuesta se prueba en GitHub: la lógica, las reglas de acceso y la app en un emulador, incluida la
  actualización desde la versión publicada.
- Las imágenes de arriba se renuevan con la acción «Capturas del README».

Las propuestas son bienvenidas. Si es un cambio grande, abrí antes un *issue* para conversarlo. La idea es
que la app siga siendo simple.

## Licencia
[GPL-3.0](LICENSE): podés usarla, modificarla y compartirla; si repartís una versión, compartí también su
código. Se ofrece sin garantía.

Permiso adicional, según la sección 7 de la GPL-3.0: podés combinar este programa con las bibliotecas de
Firebase y de los servicios de Google Play, y distribuir el resultado, aunque sus licencias no sean
compatibles con la GPL.

## Autoría
El proyecto fue concebido, dirigido y validado por su responsable, utilizando herramientas de inteligencia
artificial como asistencia durante el proceso de diseño e implementación.
