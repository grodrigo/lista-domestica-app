# Lista Doméstica

**La lista del súper que no hay que volver a escribir.** App para Android, gratuita, sin publicidad y
sin cuentas.

<p>
  <img src="docs/lista.png" width="200" alt="Pantalla principal: arriba lo que falta comprar, abajo lo que ya hay en casa">
  &nbsp;
  <img src="docs/deslizar.png" width="200" alt="Un artículo a medio deslizar: aparece «Esta vez no»">
  &nbsp;
  <img src="docs/widget.png" width="200" alt="Widget en la pantalla de inicio, con lo que falta comprar">
  &nbsp;
  <img src="docs/invitacion.png" width="200" alt="Invitación a una lista compartida, con tres palabras">
</p>

## Para qué sirve
En casa compramos casi siempre lo mismo, pero la lista se arma de cero cada vez. Acá cada artículo se
anota una sola vez y está de un lado o del otro: **Falta comprar** o **Ya tenemos**. Lo tocás y cambia
de lado.

- **Aprende el orden del súper.** A medida que tildás, recuerda en qué orden encontrás las cosas, y la
  próxima vez las muestra así.
- **Se comparte.** Como mensaje de WhatsApp, o en vivo: varias personas con la misma lista, y lo que
  tilda una lo ven las demás.
- **Está en la pantalla de inicio.** Un widget muestra lo que falta y se tilda ahí mismo.
- **Recuerda cuándo compraste cada cosa.** En «Ya tenemos» se ve hace cuánto fue.
- **Funciona sin señal.** Todo está en el teléfono.
- **Varias listas,** con notas o cantidades. También sirve para la ferretería o la valija.
- **Respaldo** en un archivo, para cambiar de teléfono.

## Cómo se usa
1. **Anotá** lo que comprás siempre, en el campo de abajo. Se hace una sola vez.
2. **En casa,** cuando se termina algo, tocalo en «Ya tenemos»: pasa a «Falta comprar».
3. **En el súper,** tocá cada cosa cuando la ponés en el changuito.
4. **Si algo no lo vas a comprar esta vez,** deslizalo hacia un costado. Pasa a «Ya tenemos», pero no cuenta
   como compra. Lo que falta y no conseguiste, dejalo: queda para la próxima.
5. Si te equivocás, tocá **Deshacer**. Con el lápiz cambiás el nombre o agregás una nota.

En el menú **⋮** está el resto: listas nuevas, pegar una lista que te mandaron, compartir y respaldos.

**Para tener el widget:** ⋮ → «Poner en la pantalla de inicio». Muestra la última lista que abriste. Si es
compartida, los cambios de los demás llegan al tildar algo, al abrir la app o, si no, cada una hora.

**Para compartir en vivo:** ⋮ → «Compartir en vivo», y pasale las tres palabras a quien quieras. La otra
persona toca ⋮ → «Unirme a una lista» y las escribe. Sirven por 24 horas.
La lista no tiene dueño: cualquiera que esté puede cambiarla, invitar o irse, y quien se va conserva una copia.

## Instalar
1. En el teléfono, abrí [la última versión](../../releases/latest) y bajá `ListaDomestica.apk`.
2. Abrilo y aceptá instalar desde el navegador. Android puede avisar que no conoce al desarrollador.

Necesita Android 8 o posterior. Las versiones nuevas se instalan encima, sin perder las listas.

## Privacidad
- **Las listas quedan en tu teléfono.** No hay cuentas, publicidad ni estadísticas de uso. La app anota
  cuándo se compró cada cosa, y ese historial no se sube. En una lista en vivo, cada teléfono lleva el suyo con
  lo que tildan todos.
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
Un *fork* no usa la firma ni el Firebase de este proyecto: cada quien tiene los suyos.

1. **Hacé el fork** y habilitá las acciones en la pestaña *Actions*.
2. **Elegí un nombre propio:** cambiá `applicationId` en `app/build.gradle.kts` (por ejemplo,
   `com.tunombre.lista`), y el nombre visible, `android:label`, en `app/src/main/AndroidManifest.xml`.
   En `Invitation.kt`, poné tu dirección en `PROJECT_URL`: va en los mensajes de invitación.
3. **Creá tu firma.** Es la clave que le dice a Android que las actualizaciones son tuyas:

   ```
   firma/crear-firma.sh ~/mi-firma
   ```

4. **Cargala en GitHub:** en *Settings → Secrets and variables → Actions → New repository secret*, con el
   nombre `PUBLICACION` y el contenido de `~/mi-firma/publicacion.txt`. Guardá una copia de ese archivo en un
   lugar privado: sin él no podés actualizar tu app, y quien lo tenga puede hacerse pasar por vos.
5. **Publicá:** cada cambio que entra a `main` se prueba y sale como APK en *Releases*. La primera vez,
   también podés correr *Generar APK* a mano desde *Actions*.

Con esto la app sale completa, menos las listas en vivo.

### Agregar listas en vivo, con tu Firebase
Alcanza el plan gratuito, sin tarjeta.

1. En [Firebase](https://console.firebase.google.com), creá un proyecto y agregale una app Android con **tu**
   `applicationId`. Descargá el `google-services.json`.
2. En *Authentication*, habilitá el acceso **Anónimo**. En *Firestore*, creá la base en modo producción.
3. En *Firestore → Reglas*, pegá [`firebase/firestore.rules`](firebase/firestore.rules) y publicá. Hay que
   repetirlo cada vez que ese archivo cambie.
4. Sumá Firebase a tu firma y volvé a cargar el secreto `PUBLICACION`:

   ```
   firma/crear-firma.sh ~/mi-firma google-services.json
   ```

5. Recomendado, para que solo tu app use tu Firebase: registrala en *App Check*, con Play Integrity y la
   huella SHA-256 que muestra ese comando. Exigilo recién cuando veas que las solicitudes llegan verificadas.

Para compilar en tu computadora con listas en vivo, copiá el `google-services.json` en `app/`. Git lo ignora.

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

Las ideas pendientes y las descartadas están en la [hoja de ruta](HOJA-DE-RUTA.md). Las propuestas son
bienvenidas. Si es un cambio grande, abrí antes un *issue* para conversarlo. La idea es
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
