<div align="center">

[English](README.md) · [Русский](README.ru.md) · **Español** · [Deutsch](README.de.md) · [Français](README.fr.md) · [Português (Brasil)](README.pt-BR.md) · [Türkçe](README.tr.md)

<picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/hero.png"><img src="assets/readme/light/hero.png" alt="Prosto, un navegador para Android: tus pestañas siempre a la vista. Con una mano, rápido y privado." width="100%"></picture>

# Prosto

**Un navegador para Android gratuito y de código abierto que mantiene tus pestañas a la vista, con una interfaz Material 3.**

<p align="center">
  <a href="https://github.com/Supscott/Prosto/releases/latest/download/prosto.apk"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/download-apk.svg"><img src="assets/readme/light/download-apk.svg" alt="Descargar prosto.apk" width="31%"></picture></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Supscott/Prosto"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/obtainium.svg"><img src="assets/readme/light/obtainium.svg" alt="Consíguelo en Obtainium" width="31%"></picture></a>
  <a href="https://prostobrowser.com/es/testers"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/google-play.svg"><img src="assets/readme/light/google-play.svg" alt="Únete a la prueba cerrada en Google Play" width="31%"></picture></a>
  <br>
  <a href="https://prostobrowser.com/es"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/website.svg"><img src="assets/readme/light/website.svg" alt="Sitio web: prostobrowser.com" width="31%"></picture></a>
  <a href="https://ko-fi.com/jestk"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/ko-fi.svg"><img src="assets/readme/light/ko-fi.svg" alt="Apoya en Ko-fi" width="31%"></picture></a>
  <a href="https://github.com/Supscott/Prosto/issues"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/report-issue.svg"><img src="assets/readme/light/report-issue.svg" alt="Informar de un problema" width="31%"></picture></a>
</p>

[![Release](https://img.shields.io/github/v/release/Supscott/Prosto?style=flat-square&color=0B57D0&label=Release)](https://github.com/Supscott/Prosto/releases)
[![License: GPL v3](https://img.shields.io/badge/License-GPL_v3-3B82F6.svg?style=flat-square)](https://www.gnu.org/licenses/gpl-3.0)
[![Android Min SDK](<https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-34D399.svg?style=flat-square>)](https://developer.android.com/about/versions/oreo)
[![Material 3](https://img.shields.io/badge/Material-3-0B57D0.svg?style=flat-square&logo=materialdesign&logoColor=white)](https://m3.material.io)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202025.12-4285F4.svg?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![PRs Welcome](https://img.shields.io/badge/PRs-welcome-brightgreen.svg?style=flat-square)](CONTRIBUTING.md)

[Capturas](#capturas) · [Funciones](#funciones) · [Instalación](#instalación) · [Privacidad](#privacidad) · [Limitaciones conocidas](#limitaciones-conocidas) · [Compilar](#compilar-desde-el-código) · [Contribuir](#contribuir)

<sub>Si Prosto te resulta útil, una ⭐ ayuda a que otros lo encuentren.</sub>

</div>

**Prosto es para quienes tienen muchas pestañas abiertas.** La barra inferior (el dock) las muestra todas, así que cambias con un toque o un deslizamiento, con una mano. Los anuncios y rastreadores los bloquea un motor de verdad con listas de filtros estándar, y la app no envía telemetría. No tiene funciones de IA.

❄️ **El tema de Año Nuevo está activo hasta el 10 de enero.** Cae nieve en la página de inicio y detrás del dock, una guirnalda cuelga bajo la pestaña activa y las demás pestañas se convierten en adornos. Toca el copo de nieve en la página de inicio para quitarlo o volver a ponerlo.

---

## En pocas palabras

|                                       |                                                                               |
| :------------------------------------ | :---------------------------------------------------------------------------- |
| **Plataforma**                        | Android 8.0+ (API 26), teléfonos                                              |
| **Motor**                             | Android System WebView                                                        |
| **Interfaz**                          | Jetpack Compose, Material 3, temas claro y oscuro, color por espacio de trabajo o del fondo de pantalla |
| **Bloqueo de anuncios y rastreadores** | [adblock-rust](https://github.com/brave/adblock-rust) con las listas EasyList, EasyPrivacy, uBlock Origin y AdGuard, además de filtros para 30 idiomas |
| **Telemetría**                        | Ninguna                                                                       |
| **IA**                                | Ninguna                                                                       |
| **Idiomas**                           | Inglés, ruso, español, alemán, francés, portugués (Brasil), turco             |
| **Precio y licencia**                 | Gratis, GPL-3.0                                                               |

---

## Capturas

<table>
  <tr>
    <td align="center" width="33%">
      <img src="assets/home-light.png" alt="Página de inicio en tema claro: estadísticas de protección, favoritos y el dock de pestañas" width="240" /><br/><sub>Tema claro</sub>
    </td>
    <td align="center" width="33%">
      <img src="assets/home-dark.png" alt="Página de inicio en tema oscuro: estadísticas de protección, favoritos y el dock de pestañas" width="240" /><br/><sub>Tema oscuro</sub>
    </td>
    <td align="center" width="33%">
      <img src="assets/settings-dark.png" alt="Ajustes: mosaicos de acceso rápido y la lista de categorías" width="240" /><br/><sub>Ajustes</sub>
    </td>
  </tr>
</table>

---

## Funciones

<table>
  <tr>
    <td valign="top" width="33%">
      <h4>Tus pestañas siempre en el dock</h4>
      Toca una pestaña para cambiar y desliza el dock hacia arriba para abrir el menú. Reordénalas arrastrando, con física de muelle, o arrastra una fuera del dock para cerrarla, con opción de deshacer. El dock se oculta al bajar por la página y vuelve con un leve gesto hacia arriba.
    </td>
    <td valign="top" width="33%">
      <h4>Los espacios de trabajo separan tus contextos</h4>
      Cada espacio tiene sus pestañas, favoritos e historial, con cookies y sesiones aisladas. Elige un color por espacio o usa los colores de tu fondo de pantalla (Material You, Android 12+) y toda la interfaz se tiñe a juego. Tira del dock hacia arriba y suelta para elegir uno en un carrusel, como en Recientes de Android.
    </td>
    <td valign="top" width="33%">
      <h4>Las carpetas se abren en su sitio</h4>
      Agrupa pestañas en carpetas en el dock y en la cuadrícula. En la cuadrícula la carpeta se abre ahí mismo, no en un cuadro de diálogo. Cuando hay tres o más pestañas del mismo sitio, Prosto propone agruparlas.
    </td>
  </tr>
  <tr>
    <td align="center">
      <a href="assets/dock.gif"><img src="assets/dock.gif" alt="Cambiar, reordenar y cerrar pestañas en el dock" width="240" /></a>
    </td>
    <td align="center">
      <a href="assets/workspaces.gif"><img src="assets/workspaces.gif" alt="Tirar del dock hacia arriba y soltar para elegir un espacio en el carrusel" width="240" /></a>
    </td>
    <td align="center">
      <a href="assets/folders.gif"><img src="assets/folders.gif" alt="Abrir y cerrar una carpeta en la cuadrícula de pestañas" width="240" /></a>
    </td>
  </tr>
</table>

### Más

<p align="center">
  <picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/dock-layouts.png"><img src="assets/readme/light/dock-layouts.png" alt="Tu dock donde está tu pulgar: las cuatro disposiciones, con la dirección en la pestaña, arriba, con el dock arriba y con la dirección abajo" width="100%"></picture>
  <br><br>
  <picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/mini-player.png"><img src="assets/readme/light/mini-player.png" alt="Minirreproductor en el menú de la pestaña: mantén pulsada una pestaña con sonido para reproducir, pausar y cambiar de pista" width="100%"></picture>
  <br><br>
  <picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/user-scripts.png"><img src="assets/readme/light/user-scripts.png" alt="Tus propios scripts: añade un script de usuario en Ajustes, escrito o desde un archivo, y elige dónde se ejecuta" width="100%"></picture>
</p>

### Y además

- **Página de inicio:** un campo de búsqueda bajo tus favoritos y hasta ocho sitios visitados con frecuencia. Cada espacio de trabajo admite hasta 10 fondos, que las pestañas nuevas usan por turnos. Una descarga terminada y una actualización de la app aparecen ahí como tarjetas. Como mucho una vez al día, una tarjeta puede señalar una función que aún no has probado; estos consejos se desactivan en la propia tarjeta o en Ajustes.
- **Menú de la pestaña:** mantén pulsada una pestaña para cerrarla o recargarla desde la fila superior, copiar o compartir su enlace, buscar texto en la página, añadirla a favoritos o a la pantalla de inicio del teléfono, congelarla en segundo plano, cambiar los ajustes del sitio, meterla en una carpeta, moverla a otro espacio o silenciarla. Cuando una pestaña reproduce sonido, aparece un botón junto a «+» en el dock: abre un minirreproductor con reproducir, pausa, cambio de pista y barra de avance.
- **Cámara, micrófono y ubicación:** Prosto pregunta antes de que un sitio pueda usarlos. Permite una vez, siempre o bloquea, y revoca el acceso en Ajustes.
- **Historial:** se abre desde el menú del dock, por día o por sitio. Cada espacio de trabajo guarda el suyo.
- **Errores de certificado:** una página con un certificado no válido no se abre. Prosto explica por qué se rechazó y quién lo emitió, ofrece volver atrás y puede recargar en otra red o llevarte al ajuste de DNS privado de Android.
- **Fallos:** si el proceso de una página se bloquea, el navegador sigue en pie. Si se bloquea una y otra vez, una pantalla sustituye a la recarga sin fin.
- **Passkeys:** inicia sesión con llaves de acceso a través del gestor de tu teléfono. Algunos gestores piden primero confiar en el navegador (Bitwarden lo hace). Google Password Manager todavía no acepta a Prosto.
- **Pestañas de incógnito:** mantén pulsado «+» y elige una pestaña de incógnito. Funciona en un perfil aparte, guarda sus cookies y datos por separado, no guarda historial, bloquea las capturas y se borra al cerrarla. Un dock violeta y una máscara indican que estás en una.
- **Empezar de cero:** si vuelves tras 30 minutos fuera, te espera una pestaña nueva con un aviso que te devuelve a la última.
- **Carga instantánea:** un motor precalentado y la preconexión arrancan las páginas al momento. El historial de la pestaña se restaura, la caché de retroceso y avance hace que Atrás sea instantáneo y el fotograma anterior permanece hasta que la nueva página se dibuja, así que no hay destellos en blanco.
- **Búsqueda:** desliza entre buscadores en la barra de direcciones o cambia sobre la marcha con un prefijo (`g <consulta>`, `d <consulta>`, `k <consulta>`). El autocompletado sale de tu historial, con un atajo a la pestaña que ya tiene la página abierta. Si las activas, tu buscador añade sus sugerencias. Puedes añadir buscadores con tus propias plantillas de URL.
- **Bloqueo de anuncios y rastreadores:** las solicitudes las filtra [adblock-rust](https://github.com/brave/adblock-rust), el motor de Brave, compilado dentro de la app. Usa EasyList, EasyPrivacy, los filtros de uBlock Origin y las listas móvil y de rastreo de AdGuard, actualizadas en segundo plano. Los filtros para sitios en otros 30 idiomas, como RU AdList y EasyList Germany, se descargan según el idioma del teléfono o se eligen en Ajustes. Puedes añadir tu propia lista de filtros por su dirección.
- **Filtrado cosmético y scriptlets:** los huecos publicitarios se ocultan sin saltos de diseño, y los scriptlets de uBlock Origin se ejecutan en los sitios que los necesitan.
- **Ventanas emergentes, avisos de cookies y excepciones:** las ventanas emergentes se bloquean, con «Permitir en este sitio» a un toque. Los avisos de cookies se cierran rechazando las de seguimiento (se puede desactivar). Cada espacio tiene su lista de sitios permitidos, y la página de inicio muestra estadísticas en vivo de lo bloqueado.
- **Los sitios siguen funcionando:** el bloqueo y los scripts inyectados nunca tocan los inicios de sesión ni las comprobaciones de seguridad de Cloudflare.
- **Vídeo:** abre los vídeos de YouTube en el reproductor limpio, sin distracciones ni anuncios. El audio y el vídeo siguen con la pantalla apagada; la reproducción en segundo plano se puede desactivar en Ajustes. El vídeo a pantalla completa continúa en imagen en imagen al salir de la app y gira solo a horizontal.
- **Abrir en la app:** los enlaces que tienen app (Telegram, Instagram y otras) ofrecen abrirla. Puedes desactivar la oferta por sitio.
- **Accesos directos y enlaces desde apps:** un acceso directo de la pantalla de inicio, o un enlace de una app que pide una pestaña integrada, se abre sin el dock.
- **Descargas:** una descarga iniciada por una página espera tu confirmación. Pausar, reanudar y cancelar. Las transferencias interrumpidas se reanudan con HTTP `Range`. Busca y ordena la lista y elige la carpeta de destino. Prosto pregunta antes de descargar un archivo que ya tienes, y una descarga fallida lo avisa dentro de la app.
- **Disposición del dock:** elige si el dock va abajo o arriba, con la barra de direcciones dentro o solo una fila de círculos. Los interruptores de Ajustes muestran u ocultan el botón de búsqueda, el de cerrar y la dirección. También puedes añadir un botón para la vista general de pestañas y activar las vistas previas: tarjetas de las páginas sobre las pestañas mientras el menú del dock está abierto.
- **Interruptores por pestaña y por espacio:** activa o desactiva JavaScript y el User-Agent de escritorio para una pestaña o para todo un espacio.
- **Diseño Material 3:** tema claro, oscuro o del sistema, y la interfaz toma el color del espacio actual. En Android 12 y posteriores ese color puede ser el de tu fondo (Material You); una instalación nueva empieza así.
- **Scripts de usuario:** añade tus scripts en Ajustes → Avanzado, escritos o desde un archivo `.js` o `.txt`. Requieren un Android System WebView reciente. No se ejecutan en sitios de inicio de sesión ni en páginas que muestran un campo de contraseña o de tarjeta.
- **Datos de sitios y tamaño del texto:** borra cookies, datos y caché de un espacio en Ajustes y ajusta el tamaño del texto de las páginas con un control deslizante.
- **Exportar e importar:** guarda espacios, carpetas, pestañas, favoritos, historial, ajustes y scripts en un solo archivo en Ajustes → Avanzado y recupéralos tras reinstalar o en otro teléfono. Sin cuenta ni servidor. El archivo no está cifrado y no incluye las pestañas de incógnito ni las sesiones iniciadas.
- **Ajustes y recorrido:** los ajustes se agrupan en categorías con su propia pantalla, más mosaicos de acceso rápido para lo más usado. La categoría Sugerencias tiene un interruptor para cada una y uno general. Un recorrido corto en formato de historias enseña los gestos; ábrelo desde la tarjeta de la página de inicio o en Ajustes → Acerca de Prosto.

---

## Instalación

| Origen           | Enlace                                                                                | Notas                                                                                                                                    |
| ---------------- | ------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------- |
| Versión en GitHub | [prosto.apk](https://github.com/Supscott/Prosto/releases/latest/download/prosto.apk) | Android 8.0+ (API 26+). Todas las versiones y sumas de control están en la [página de versiones](https://github.com/Supscott/Prosto/releases). |
| Obtainium        | [Añadir a Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Supscott/Prosto) | Instala Prosto y sus actualizaciones desde las versiones de GitHub.                                                                      |
| Google Play      | Prueba cerrada, [únete abajo](#únete-a-la-prueba-cerrada)                             | Aún no es pública.                                                                                                                       |
| Código fuente    | [Compilar desde el código](#compilar-desde-el-código)                                 | No hace falta Rust.                                                                                                                      |

### Únete a la prueba cerrada

Prosto está en prueba cerrada en Google Play, y Google exige 12 testers durante 14 días antes de que pueda ser pública. Cualquiera con Android 8.0+ puede unirse por su cuenta:

1. Únete al [grupo prostotesters](https://groups.google.com/g/prostotesters).
2. Pulsa **Hacerme tester** en la [página de participación](https://play.google.com/apps/testing/com.jestk.browser).
3. Instala Prosto desde Google Play y sigue en la prueba durante 14 días.

Usa la misma cuenta de Google en los tres pasos: la que tienes iniciada en Play en tu teléfono.

Los mismos pasos en una página para compartir: [prostobrowser.com/es/testers](https://prostobrowser.com/es/testers).

---

## Privacidad

Prosto no tiene analítica ni telemetría, ni funciones de IA: las páginas que lees no se envían a ningún servicio de IA. Tus pestañas, historial, favoritos y ajustes se quedan en tu teléfono. Estas son las solicitudes de red que hace Prosto además de cargar las páginas que abres:

| Qué              | A dónde                                                                                                                                                   | Cuándo                                                                                                                                                                                                                                            |
| ---------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Listas de filtros | A quienes las publican: `easylist.to`, `ublockorigin.github.io`, `filters.adtidy.org` (AdGuard), `secure.fanboy.co.nz`, `easylist-downloads.adblockplus.org`; para algunos idiomas también `raw.githubusercontent.com`, `cdn.jsdelivr.net`, `ubo-et.lepik.io`, `www.void.gr`; y la dirección de cualquier lista que añadas | Aproximadamente una vez al día en redes sin límite de datos, en cualquier red para las listas sin revisar desde hace 4 días, o cuando pides actualizarlas. Las listas también van dentro del APK. |
| Iconos de sitios | Al propio sitio (`/apple-touch-icon.png` y luego `/favicon.ico`)                                                                                          | Cuando una página no da su icono, por ejemplo en un favorito que hace tiempo que no abres. La solicitud no lleva cookies. No se contacta con Google: los iconos de los buscadores predeterminados van en la app, y un sitio sin icono recibe una letra. Se omiten las direcciones locales (`localhost`, `192.168.x.x` y similares). |
| Sugerencias de búsqueda | El buscador elegido (`suggestqueries.google.com`, `duckduckgo.com`, `search.brave.com`, `kagisuggest.com`, `ac.ecosia.org`, `www.startpage.com`) | Solo si las activas: lo que escribes en la página de búsqueda se envía mientras tecleas. Nunca desde pestañas de incógnito ni para direcciones, sin cookies. Los buscadores que hayas añadido no reciben nada. |

Conviene saber además:

- Prosto pide la lista de apps instaladas solo para encontrar una que pueda abrir un enlace («Abrir en la app»).
- Las páginas HTTP sin cifrar están permitidas. Prosto avisa cuando una conexión no está cifrada.
- Las pestañas de incógnito no guardan historial y se borran al cerrarlas. Los sitios que visitas siguen viendo tu conexión, como en cualquier navegador.

---

## Limitaciones conocidas

- **El motor es Android WebView, no un Chromium propio.** La compatibilidad y la velocidad dependen de la versión de WebView de tu teléfono. Mantén actualizado Android System WebView.
- **Sin extensiones.** El bloqueo de anuncios viene integrado, con las listas estándar, y puedes añadir tus propios scripts. Los complementos están [planeados](#planes).
- **Sin sincronización.** Pestañas, favoritos y ajustes viven en un solo teléfono. La sincronización entre dispositivos está [planeada](#planes).
- **Solo Android 8.0 (API 26) o posterior.** No hay versión para iOS ni para ordenador.
- **En Google Play es una prueba cerrada por ahora.** [Únete](#únete-a-la-prueba-cerrada) o instala el APK desde GitHub. La app no busca actualizaciones por sí sola: usa Obtainium o descarga el nuevo APK de las versiones de GitHub.
- **El APK admite tres ABI:** `arm64-v8a`, `armeabi-v7a` y `x86_64`. No admite dispositivos ni emuladores `x86` de 32 bits.
- **El bloqueo no es perfecto.** Un filtro puede romper un sitio o dejar pasar un anuncio. Usa «Permitir en este sitio» cuando una página no funcione.
- **Prosto va por la versión 0.x.** Todavía cambian cosas entre versiones.

---

## Compilar desde el código

Necesitas:

- **JDK:** JDK 23, la versión fijada para el daemon de Gradle (el código apunta a Java 17)
- **Android SDK:** Compile SDK 36, Min SDK 26
- **Gradle:** el wrapper va incluido
- **Rust:** no hace falta. La biblioteca nativa de bloqueo ya viene compilada para `arm64-v8a`, `armeabi-v7a` y `x86_64`; para recompilarla, consulta [`native/adblock-jni/README.md`](native/adblock-jni/README.md).

```bash
# APK de depuración
./gradlew assembleDebug

# APK de versión optimizado (con minificación R8)
./gradlew assembleRelease

# Pruebas unitarias y de Robolectric
./gradlew :app:testDebugUnitTest

# Comprobar las invariantes de arquitectura (pureza del dominio, discreción de scripts, tamaño de archivos)
python3 tools/check_invariants.py
```

### Tecnologías

Prosto sigue los principios de arquitectura limpia con Jetpack Compose.

| Capa                  | Elección                                                                                                                                   |
| --------------------- | ------------------------------------------------------------------------------------------------------------------------------------------ |
| Interfaz              | Jetpack Compose con Material 3 (BOM `2025.12.00`)                                                                                          |
| Motor                 | Android WebView (AndroidX WebKit) con un grupo de WebView precalentado, perfiles separados por espacio y para incógnito y scroll anidado   |
| Bloqueo de contenido  | [adblock-rust](https://crates.io/crates/adblock) `0.13.9` a través de un puente JNI (`native/adblock-jni`)                                 |
| Base de datos         | AndroidX Room 2.6                                                                                                                          |
| Red                   | OkHttp 4.12 y Coil 2.7                                                                                                                     |
| Concurrencia          | Kotlin Coroutines y `StateFlow`                                                                                                            |
| Dominio               | La capa `domain/` es Kotlin puro, sin dependencias del framework de Android                                                                |

---

## Planes

- [ ] **Agrupación inteligente de pestañas** _(hecha en parte)_: Prosto ya propone una carpeta para las pestañas de un sitio; lo siguiente es agrupar por tema automáticamente.
- [ ] **Sincronización entre dispositivos:** sincronización segura en la nube de pestañas, favoritos y ajustes.
- [ ] **Plugins y mods:** complementos de la comunidad sobre los scripts de usuario.

---

## Contribuir

Son bienvenidos los informes de errores, las ideas y los pull requests. ¿No tienes cuenta de GitHub? [Envía un mensaje desde el sitio web](https://prostobrowser.com/es/feedback). Revisa los [issues](https://github.com/Supscott/Prosto/issues) existentes o abre uno nuevo. [CONTRIBUTING.md](CONTRIBUTING.md) explica el entorno de desarrollo, las pruebas, el estilo de los commits y cómo informar de un error. Para un problema de seguridad, sigue [SECURITY.md](SECURITY.md) en lugar de abrir un issue público.

---

## Licencia

Prosto Browser se distribuye bajo la [GNU General Public License v3.0 (GPL-3.0)](LICENSE).

La biblioteca nativa de bloqueo (`native/adblock-jni`) enlaza estáticamente [adblock-rust](https://crates.io/crates/adblock/0.13.9) (Brave Software), con licencia [Mozilla Public License 2.0](LICENSES/MPL-2.0.txt). Su código fuente exacto es la versión `adblock 0.13.9` de crates.io. Las listas de filtros incluidas y sus licencias figuran en [`LICENSES/filter-lists.md`](LICENSES/filter-lists.md).
