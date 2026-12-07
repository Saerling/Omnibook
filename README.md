# Omnibook

Todas tus redes en una sola app para Android: un feed mezclado, cada red por separado, un reproductor de videos verticales, búsqueda en todas a la vez, la actividad junta y una hoja para publicar en varias redes con un solo texto. Estética Nord con dock flotante tipo macOS.

## Qué es real y qué es de ejemplo

| Red | Estado | Por qué |
|---|---|---|
| **Bluesky** | **Real**: feed, tus feeds fijados, búsqueda, notificaciones, me gusta, republicar, seguir, responder y publicar (con imágenes e hilos automáticos) | Su API (AT Protocol) es abierta y se entra con una contraseña de app |
| Threads, Instagram, X, TikTok, YouTube | Modo demostración (contenido de ejemplo) | Ninguna deja leer *tu* feed de inicio desde otra app; sus APIs son solo para cuentas de empresa o de pago |

Todo el código pasa por una interfaz `SocialSource` (`data/Sources.kt`), así que sumar otra red (Mastodon y Reddit son las candidatas obvias) es escribir una clase nueva. El modo demostración se apaga en **Mezcla → Filtros → Modo demostración**.

## Instalarla en el celular

1. Entra a la pestaña **Releases** del repo (columna derecha en la página principal).
2. Descarga el `Omnibook-0.1.N.apk` más reciente desde el celular.
3. Ábrelo. Android pedirá permiso para instalar apps de esa fuente (Chrome o Archivos): actívalo y vuelve.
4. Cada versión nueva se instala encima de la anterior sin borrar nada (todas van firmadas con la misma llave).

## Conectar Bluesky

1. En la web o la app de Bluesky: **Ajustes → Privacidad y seguridad → Contraseñas de app → Añadir** (o abre `bsky.app/settings/app-passwords`). Copia la contraseña (`xxxx-xxxx-xxxx-xxxx`).
2. En Omnibook toca tu avatar arriba a la derecha (abre **Mezcla**) → **Conectar Bluesky**.
3. Escribe tu usuario (`tunombre.bsky.social`, o solo `tunombre`) y pega la contraseña de app.

La sesión se guarda solo en el teléfono. Si un día quieres cortar el acceso, borra esa contraseña de app en Bluesky.

## Cómo se compila (sin Android Studio)

Cada `push` a `main` dispara **GitHub Actions** (`.github/workflows/build.yml`) con dos trabajos:

- **build**: compila el APK de release, lo sube como artefacto `Omnibook-apk` y crea el release `v0.1.N` con el APK adjunto.
- **capturas**: corre las pruebas (`MezclaTest`) y toma una captura de cada pantalla con Robolectric (`CapturasTest`). Las imágenes se pueden ver directamente en la rama [`capturas`](../../tree/capturas) (se reemplaza en cada compilación) y también quedan en el artefacto `capturas` de cada ejecución.

Para cambiar algo: edita el archivo en GitHub (lápiz ✏️) o en tu laptop, haz commit a `main` y espera unos 6 minutos a que salga el release nuevo. Si algo falla, el registro del paso en rojo dice el archivo y la línea.

## Dónde está cada cosa

```
app/src/main/java/com/saerling/omnibook/
├── data/
│   ├── Models.kt          redes, publicaciones, actividad, ajustes de la mezcla
│   ├── Mixer.kt           arma «Todo»: filtros, une repetidos, orden cronológico/equilibrado/«lo que más abres»
│   ├── Sources.kt         la interfaz SocialSource y la fuente de demostración
│   ├── Settings.kt        ajustes y sesión (DataStore)
│   ├── ScheduledPostWorker.kt  publicaciones programadas (WorkManager)
│   ├── bluesky/           cliente XRPC, mapeo de publicaciones, enlaces/etiquetas/menciones e hilos
│   └── demo/DemoData.kt   el contenido de ejemplo
└── ui/
    ├── AppContent.kt      pestañas, dock, hojas de Publicar y Mezcla, modo tablet
    ├── OmnibookViewModel.kt
    ├── components/        tarjeta de publicación, ilustraciones, botones, dock
    ├── screens/           Inicio, Redes, Videos, Buscar, Actividad, Publicar, Mezcla, Columnas (tablet)
    └── theme/             colores Nord, tipografías, íconos
```

## Detalles

- **Compartir desde otra app** (botón «Compartir» de cualquier app → Omnibook) abre Publicar con el texto ya puesto.
- **Tablet o pantalla ancha**: Inicio se vuelve un tablero de columnas (la mezcla + una columna por red).
- **Programar**: la publicación se guarda en el teléfono y sale a la hora elegida aunque cierres la app (necesita internet en ese momento).
- **La llave de firma** (`credentials/omnibook.keystore`, contraseña `android`) está en el repo a propósito, igual que en Rutas: sin ella GitHub no podría firmar cada versión con la misma llave y Android no dejaría actualizar. Sirve para uso personal; para publicar en Play Store habría que crear una llave privada aparte.
- Tipografías Inter y JetBrains Mono, licencia SIL OFL (`app/src/main/assets/licencias`).
