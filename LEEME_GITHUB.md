# Compilar el APK en GitHub (sin instalar nada)

Necesitas una cuenta gratuita de GitHub. **No subas tu ROM.**

## Opcion A: desde el MOVIL (solo subes UN archivo + pegas un texto)
1. En github.com (navegador) crea un repositorio **privado** nuevo (por ejemplo `sonic-recomp`).
2. En el repositorio: **Add file > Upload files** y sube `SonicColorsRecomp_GitHub.zip` **sin descomprimirlo**. Pulsa *Commit changes*.
3. **Add file > Create new file**. En el nombre escribe exactamente:  `.github/workflows/build-apk.yml`
   (al escribir las barras `/` GitHub crea las carpetas). Pega dentro todo el contenido del archivo `build-apk.yml`. *Commit changes*.
4. Pestana **Actions** > **Build APK** > **Run workflow** (si ya empezo solo al hacer el commit, espera a que termine).
5. Tarda unos 5-10 minutos. Al terminar, entra en esa ejecucion y baja a **Artifacts**: descarga `SonicColorsRecomp-APK`.
6. Descomprime el .zip descargado, abre `app-debug.apk` e instalalo (Android pedira permitir "instalar apps desconocidas").

## Opcion B: desde un PC
Descomprime el zip y arrastra TODO su contenido (incluida la carpeta oculta `.github`) a *Add file > Upload files*.

## Si falla la compilacion
Abre la ejecucion en *Actions*, entra en el paso en rojo y copia el mensaje de error: mandamelo y lo corrijo.
(El Kotlin de la app nunca se ha compilado antes: puede haber algun error en el primer intento.)

## Primer uso
1. **Elegir ROM (.nds)** y selecciona tu ROM de Sonic Colors (USA). Verifica la version y prepara el juego (unos segundos).
2. En **Ajustes** elige disposicion de pantallas, resolucion 3D (1x recomendada al principio) y filtro.
3. **JUGAR**. Secuencia esperada: *Initializing save data* -> logos (Nintendo, ESRB, SEGA, SONIC TEAM, mobiclip) ->
   video de introduccion -> **pulsa START (boton en pantalla) para saltarlo** -> menu principal (toca "Play Game" o pulsa A).
   La primera vez veras "Initializing save data": es normal (crea tu partida en `save.sav`).
4. **Trucos > "Pantalla unica"**: activalo ANTES de pulsar JUGAR (se aplica al iniciar). Es experimental.

## Mini cinematica del inicio
La escena 3D de Sonic corriendo (antes del titulo) ya se dibuja bien. Dura ~32 s. En Ajustes > Cinematicas > "Saltar cinematicas e intro", elige "Si van lentas" (por defecto) o "Siempre" para saltarla sola; si eliges "No", puedes saltarla tu pulsando START.

## Contador de FPS (como PPSSPP)
Arriba a la derecha dentro del juego (se activa/desactiva en Ajustes > Rendimiento y calidad). Se lee asi:
- `FPS: 58 (Velocidad: 97%)` - fotogramas por segundo reales; 60 FPS = 100 % de velocidad.
- `Min 41 · Max 60 (10 s: 55-60)` - minimo y maximo de toda la sesion (se ignoran los 3 primeros segundos) y de los ultimos 10 segundos. **Toca el contador para reiniciar** el minimo y el maximo.
- `17.2 ms = emu 11.8 + dibujo 5.4 · peor 31` - lo que tarda un fotograma: emulacion del procesador + dibujo del video/3D, y el peor fotograma reciente. Para 60 FPS la suma debe ser menor de 16,7 ms.
- `Saltados: 12%` - fotogramas en los que no se dibujo para ir mas rapido.
Para comparar versiones: juega el mismo tramo y manda una captura del contador.

## Icono de la app
El icono oficial ya viene puesto: es la imagen de Sonic corriendo (`icon.png` en la raiz, junto a `android/` y `core/`).
Para cambiarlo mas adelante: reemplaza `icon.png` (cuadrado, 1024×1024 o mas; tambien vale `icon.jpg`, `logo.png` o `app-icon.png`) y lanza **Run workflow**.
GitHub lo convierte en el icono adaptable de Android al compilar. Si la imagen es una ilustracion a pantalla completa (como esta) se usa casi a tamano
completo sobre una copia desenfocada de si misma; si es un logo con fondo transparente o liso, se centra con margen sobre un fondo del color de sus bordes.
Si no hay imagen, o algo falla al procesarla, se usa el icono que ya trae el proyecto y la compilacion sigue igual.

## Cinematicas HD propias (preparado)
1. En **Ajustes > Cinematicas** aparece la carpeta (algo como `Android/data/com.sonicrecomp.app/files/cinematics`). Se crea sola al abrir Ajustes.
2. Copia ahi tus videos con el nombre del original: `opening.mp4`, `dsev1010.mp4`, `dsev4020.mp4`, `dsev4040.mp4`, `dsev4070.mp4`, `dsev5021.mp4`.
3. Cuando el juego llega a esa cinematica, se reproduce tu video; toca la pantalla para saltarlo. Ajustes muestra cuales ya tienes y cuales ya vio el juego.

## Ajustes utiles
- **Filtro de imagen**: "Muy suave (bicubico)" es el recomendado; "Nitido" deja los pixeles marcados a proposito.
- **Bufer de audio**: si el sonido se corta, subelo a Medio o Alto.
- **Resolucion 3D**: 1x es la mas fluida; 2x/3x/4x solo mejoran los modelos 3D y cuestan CPU.

## Controles y modo horizontal
- En **Ajustes** elige orientacion (automatica / vertical / horizontal). En horizontal las pantallas van una al lado de la otra y los botones flotan encima.
- **Ajustes > Editar posicion y tamano**: arrastra cada control y ajusta su tamano; se guarda por separado para horizontal y vertical.

## Que esperar (version de prueba)
- Hay sonido (pruebalo y cuentame). La velocidad depende de tu movil: usa 1x y filtro "Pixeles"; el salto de fotogramas automatico viene activado.
- Algunas escenas pueden verse incompletas (ver README, "NO implementado").
- Cuentame que ves: capturas de pantalla, en que momento se atasca, y si va rapido o lento.
