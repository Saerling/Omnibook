# Omnibook

Todas tus redes en una sola app para Android: un feed mezclado, cada red por separado, un reproductor de videos verticales, búsqueda en todas a la vez, la actividad junta y una hoja para publicar en varias redes con un solo texto. Estética papel y tinta (modo claro, oscuro o el del sistema) con un solo acento arcilla, títulos en Instrument Serif y cristal líquido en el dock, el botón de publicar, el encabezado de Inicio y los avisos: desenfoca lo que pasa por debajo y lo dobla en los bordes como una lente (Android 12 en adelante; la lente, Android 13). Se ajusta en **Mezcla → Apariencia**. Cada publicación se abre dentro de la app con sus comentarios en hilo, y puedes guardar lo que quieras en colecciones (Guardados) y ver el perfil de cada autor.

Todo lo que ves es real: no hay contenido de ejemplo. Los datos inventados solo existen en las pruebas (`app/src/test`).

## Cómo entra cada red

| Red | Cómo | Qué puedes hacer |
|---|---|---|
| **Bluesky** | Su API (AT Protocol), con una contraseña de app | Feed y feeds fijados, búsqueda, notificaciones, me gusta, republicar, seguir, responder y publicar (con imágenes, hilos automáticos y programadas) |
| **YouTube** | YouTube Data API v3, con el permiso de tu cuenta de Google | Videos nuevos de tus suscripciones en el feed (se reproducen ahí mismo), Shorts en **Videos**, búsqueda de videos y canales, me gusta, comentar y suscribirte |
| **Threads, Instagram, X, TikTok** | Su web oficial dentro de la app, con tu sesión | Todo lo que permite su web: tu feed real, perfiles, mensajes, publicar… En **Buscar** hay atajos a la búsqueda de cada una, y **Publicar** abre el editor de Threads o X con tu texto |

¿Por qué no todo por API? Threads, Instagram, X y TikTok no le dan tu feed de inicio a apps de terceros (X solo con su API de pago, que cobra por cada publicación leída), así que su web es la única forma de ver lo mismo que en su app.

El feed **Todo**, la búsqueda unificada, la actividad y **Videos** se arman con las redes que entran por API (Bluesky y YouTube). Todo el código de una red pasa por la interfaz `SocialSource` (`data/Sources.kt`), así que sumar otra con API abierta (Mastodon, por ejemplo) es escribir una clase nueva.

## Instalarla en el celular

1. Entra a la pestaña **Releases** del repo (columna derecha en la página principal).
2. Descarga el `Omnibook-0.1.N.apk` más reciente desde el celular.
3. Ábrelo. Android pedirá permiso para instalar apps de esa fuente (Chrome o Archivos): actívalo y vuelve.
4. Cada versión nueva se instala encima de la anterior sin borrar nada (todas van firmadas con la misma llave).

## Actualizar desde la app

Omnibook se actualiza sola desde **Releases**: cada vez que la abres mira si hay una versión más nueva y, si la hay, te muestra qué cambió con el botón **Actualizar ahora**. También puedes buscar a mano en **Mezcla → Actualizaciones**.

- La versión nueva se descarga y se instala encima de la que tienes: no se borra nada (cuentas, sesiones ni ajustes).
- La primera vez Android pide permitir que Omnibook instale apps: actívalo y vuelve. Desde ahí, en Android 12 o más nuevo, se actualiza sin preguntar.
- Al instalarse, la app se cierra; al abrirla de nuevo ya está en la versión nueva y te lo dice.
- Si tocas **Más tarde**, la hoja no vuelve a abrirse sola para esa versión, pero queda un aviso en Inicio.

## Conectar Bluesky

1. En la web o la app de Bluesky: **Ajustes → Privacidad y seguridad → Contraseñas de app → Añadir** (o abre `bsky.app/settings/app-passwords`). Copia la contraseña (`xxxx-xxxx-xxxx-xxxx`).
2. En Omnibook toca tu avatar arriba a la derecha (abre **Mezcla**) → **Conectar Bluesky**.
3. Escribe tu usuario (`tunombre.bsky.social`, o solo `tunombre`) y pega la contraseña de app.

La sesión se guarda solo en el teléfono. Si un día quieres cortar el acceso, borra esa contraseña de app en Bluesky.

## Conectar YouTube (una sola vez, unos 10 minutos)

Google exige que cada app que lee datos de YouTube tenga su propio proyecto de Google Cloud. Es gratis y no pide tarjeta.

1. Entra a [console.cloud.google.com](https://console.cloud.google.com) con tu cuenta de Google y crea un proyecto (por ejemplo «Omnibook»).
2. **APIs y servicios → Biblioteca** → busca **YouTube Data API v3** → **Habilitar**.
3. **Google Auth Platform** (antes «Pantalla de consentimiento de OAuth») → **Comenzar**:
   - Nombre de la app: `Omnibook`; correo de asistencia: el tuyo.
   - Público: **Externo**. Correo de contacto: el tuyo. Acepta y **Crear**.
4. En **Público** (Audience), elige una de dos:
   - **Usuarios de prueba → Agregar usuarios** → tu Gmail. Es lo más rápido, pero Google vence el permiso cada 7 días y Omnibook te pedirá **Conectar** otra vez.
   - **Publicar app** (pasa a «En producción» sin verificar). El permiso ya no vence; al conectar, Google muestra «Google no verificó esta app»: toca **Configuración avanzada → Ir a Omnibook**.
5. En **Acceso a los datos** (Data Access) → **Agregar o quitar permisos** → agrega `.../auth/youtube.readonly` y `.../auth/youtube.force-ssl` → **Actualizar** y **Guardar**.
6. En **Clientes** → **Crear cliente**:
   - Tipo de aplicación: **Android**.
   - Nombre del paquete: `com.saerling.omnibook`
   - Huella digital del certificado SHA-1:
     ```
     41:6C:56:2D:96:9E:26:84:B7:EC:56:C0:E0:A0:2A:69:6A:F4:60:11
     ```
   - **Crear**. No hay que copiar ningún código en la app: Google reconoce a Omnibook por el paquete y la huella.
7. En Omnibook: **Mezcla → Cuentas → Conectar YouTube** (o el botón en **Redes → YouTube**). Elige tu cuenta y acepta los permisos.

Si algo no cuadra, la app lo dice: «Google no reconoce la app» es el cliente Android (paquete o SHA-1 mal copiados; los cambios en Google tardan unos minutos), y «Activa YouTube Data API v3» es el paso 2.

**Cuota diaria.** El proyecto trae 10.000 unidades gratis al día y se renuevan a la medianoche del Pacífico. Leer cuesta 1 (refrescar el feed gasta unas 90), una búsqueda 100, y dar me gusta, comentar o suscribirte 50. Por eso la búsqueda en YouTube espera a que dejes de escribir. Si se acaba, la app avisa y el resto sigue funcionando.

Los tokens no los guarda Omnibook: los maneja Google Play services. **Mezcla → YouTube → Salir** retira el permiso en Google.

## Threads, Instagram, X y TikTok

- Están en **Redes**: toca la red arriba y entra con tu usuario y contraseña como en el navegador. La sesión queda guardada en el teléfono (cookies del WebView) y cada web sigue viva al cambiar de pestaña.
- **Iniciar sesión con Google no funciona dentro de apps** (Google lo bloquea en todas). Usa usuario y contraseña, o «Continuar con Instagram» en Threads; con Apple sí funciona.
- Si una web insiste en mandarte a su app, en la barra de arriba **⋯ → Usar la versión de escritorio**.
- Los enlaces que salen de la red se abren en tu navegador; «Abrir en la app» solo funciona si lo tocas tú.
- **Mezcla → En su web, con tu sesión** muestra qué sesiones están abiertas y permite cerrarlas.
- En tablet, cada web puede ser una columna del tablero.

## Cómo se compila (sin Android Studio)

Cada `push` a `main` dispara **GitHub Actions** (`.github/workflows/build.yml`) con dos trabajos:

- **build**: compila el APK de release, lo sube como artefacto `Omnibook-apk` y crea el release `v0.1.N` con el APK adjunto.
- **capturas**: corre las pruebas (`MezclaTest`) y toma una captura de cada pantalla con Robolectric (`CapturasTest`) usando datos inventados (`Muestra.kt`). Las imágenes se ven directamente en la rama [`capturas`](../../tree/capturas) (se reemplaza en cada compilación) y también quedan en el artefacto `capturas` de cada ejecución. En las capturas las webs salen vacías: ahí no hay navegador de verdad.

Para cambiar algo: edita el archivo en GitHub (lápiz ✏️) o en tu laptop, haz commit a `main` y espera unos 6 minutos a que salga el release nuevo. Si algo falla, el registro del paso en rojo dice el archivo y la línea.

## Dónde está cada cosa

```
app/src/main/java/com/saerling/omnibook/
├── data/
│   ├── Models.kt          redes (API o web), publicaciones, actividad, ajustes de la mezcla
│   ├── Mixer.kt           arma «Todo»: filtros, une repetidos, orden cronológico/equilibrado/«lo que más abres»
│   ├── Sources.kt         la interfaz SocialSource
│   ├── AppContainer.kt    une cuentas y fuentes
│   ├── Settings.kt        ajustes, sesión de Bluesky y cuenta de YouTube (DataStore)
│   ├── ScheduledPostWorker.kt  publicaciones programadas (WorkManager)
│   ├── Updater.kt         actualizaciones desde GitHub Releases (descarga e instalación)
│   ├── bluesky/           cliente XRPC, mapeo de publicaciones, enlaces/etiquetas/menciones e hilos
│   └── youtube/           permiso de Google, cliente de la Data API y mapeo de videos y Shorts
└── ui/
    ├── AppContent.kt      pestañas, dock, hojas de Publicar y Mezcla, modo tablet, pantalla completa
    ├── OmnibookViewModel.kt
    ├── web/               las webs de cada red (WebView con sesión) y su barra
    ├── components/        tarjeta de publicación, reproductor de YouTube, botones, dock
    ├── screens/           Inicio, Redes, Videos, Buscar, Actividad, Publicar, Mezcla, Columnas (tablet)
    └── theme/             colores Nord, tipografías, íconos
```

## Detalles

- **Compartir desde otra app** (botón «Compartir» de cualquier app → Omnibook) abre Publicar con el texto ya puesto.
- **Publicar**: Bluesky sale directo; Threads y X se suman tocándolas y abren su editor oficial con tu texto (confirmas allá). Responder a un video de YouTube deja un comentario.
- **Tablet o pantalla ancha**: Inicio se vuelve un tablero de columnas (la mezcla, Bluesky, YouTube y las webs).
- **Programar** (solo Bluesky): la publicación se guarda en el teléfono y sale a la hora elegida aunque cierres la app (necesita internet en ese momento).
- **Videos de YouTube**: se reproducen con el reproductor oficial (embed) y nada de Omnibook se dibuja encima, como pide YouTube.
- **La llave de firma** (`credentials/omnibook.keystore`, contraseña `android`) está en el repo a propósito, igual que en Rutas: sin ella GitHub no podría firmar cada versión con la misma llave, Android no dejaría actualizar y la huella SHA-1 de YouTube cambiaría. Sirve para uso personal; para publicar en Play Store habría que crear una llave privada aparte.
- Tipografías Geist e Instrument Serif, licencia SIL OFL (`app/src/main/assets/licencias`).
