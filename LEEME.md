# Mi Música (Android)

Reproductor de música para Android que usa las canciones guardadas en tu teléfono. No necesita internet ni suscripción.

## Qué hace

- Encuentra solo la música del teléfono (carpeta Música, Descargas y tarjeta SD).
- Biblioteca con buscador y pestañas de Canciones, Álbumes, Artistas, Playlists y Favoritos.
- Sigue sonando con la pantalla apagada y tiene controles en la notificación, la pantalla de bloqueo y los audífonos Bluetooth.
- Se pausa sola al desconectar los audífonos.
- Aleatorio, repetir (todo o una canción), cola, "reproducir después", playlists y favoritos.
- Diseño en blanco y rojo, con modo oscuro automático.

## Cómo instalarla en tu teléfono (una sola vez, unos 20 minutos)

1. **Instala Android Studio** en tu computadora (es gratis): https://developer.android.com/studio
2. **Abre el proyecto:** descomprime `MiMusica.zip`. En Android Studio elige *Open* y selecciona la carpeta `MiMusica`.
   La primera vez tarda varios minutos en descargar lo necesario (barra de progreso abajo a la derecha).
   Si te ofrece actualizar el "Android Gradle Plugin", puedes aceptar.
3. **Prepara tu teléfono:**
   - Ajustes → Acerca del teléfono → toca 7 veces "Número de compilación" para activar el modo desarrollador.
   - Ajustes → Sistema → Opciones de desarrollador → activa "Depuración USB".
   - Conecta el teléfono por USB y acepta el aviso "¿Permitir depuración USB?".
4. **Instala:** arriba en Android Studio aparece el nombre de tu teléfono. Presiona el botón verde ▶ (*Run*).
   La app se instala y se abre. Dale permiso para leer tu música y listo.

### ¿Quieres el archivo APK para instalarlo sin cable?
En Android Studio: *Build → Build App Bundle(s) / APK(s) → Build APK(s)*. Al terminar, *locate* te abre la carpeta con `app-debug.apk`.
Pásalo a tu teléfono (por Drive, WhatsApp a ti mismo, etc.), ábrelo y permite "instalar apps desconocidas".

## Dónde poner tu música
Copia tus MP3, M4A, FLAC u OGG a la carpeta **Music** del teléfono (por USB o con la app de Archivos).
Después toca el botón ⟳ junto a "Biblioteca" para que aparezcan.

## Estructura del código (para agregar funciones después)
- `Music.kt`: lectura de canciones del teléfono, favoritos y playlists guardados.
- `PlaybackService.kt`: el reproductor que funciona en segundo plano (Media3 / ExoPlayer).
- `MusicViewModel.kt`: el estado de la app y las acciones (reproducir, cola, playlists...).
- `ui/Screens.kt`: pantallas (Biblioteca, detalle, Reproduciendo, menús).
- `ui/Components.kt`: piezas reutilizables (filas, portada, mini reproductor).
- `ui/Theme.kt`: colores. Cambia `Red` para cambiar el color de acento.
