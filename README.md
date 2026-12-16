# Sonic Colors DS (USA) -> Android — primera version jugable (en pruebas)

Necesitas **tu propia ROM** (`Sonic Colors (USA) (En,Ja,Fr,De,Es,It).nds`, codigo BXSE,
SHA-1 `fc76c4f3480b00f02646acb88d6713baf1b1d62a`). No incluyas la ROM ni sus datos en ningun repositorio ni APK.
**Para compilar el APK en GitHub: `LEEME_GITHUB.md`.**

## Que es esto (honesto)
Es un **emulador de Nintendo DS hecho a medida para este juego** (interprete ARM9/ARM7, GPU 2D/3D, hardware), con
extras (botones en pantalla, trucos, ajustes de pantalla, escala 3D). El recomp estatico (lifter ARM->C) queda como
prototipo: el juego corre por el interprete.

## Estado verificado (en PC, con la ROM real, volcando las pantallas a imagen)
- Arranque completo: descompresion del ARM9, SDK, sistema de archivos, lectura de overlays del cartucho.
- Pantallas de arranque: *Initializing save data* -> Nintendo -> ESRB -> SEGA -> SONIC TEAM -> mobiclip.
- Video de introduccion (mobiclip) a todo color y subtitulos; se salta con START.
- **Menu principal** (Play Game / Versus Mode / Time Attack / Options) y **tutorial del primer nivel** (Sonic, Tails, HUD).
- Guardado en EEPROM de 8 KB (persistente), firmware/flash, bus SPI, reloj tactil, FIFO entre CPU, DMA, temporizadores.
- ~100 fps equivalentes en menus en un PC; el interprete es ~2,8x mas rapido que la primera version.
- Pruebas automaticas: interprete ARM9 vs Unicorn/ARM946 sin diferencias (~100.000 instrucciones); 118 comprobaciones de
  trucos, GPU, hardware y video; todo compila con clang (el compilador de Android) y da la misma imagen que gcc.

## v1.4 — Estabilizacion y mejoras
**Bug de Sonic (congelado / "bolita" / sin animaciones): causa encontrada y corregida.**
El salto de fotogramas automatico descartaba la lista 3D del fotograma saltado. Como el juego envia su lista justo despues del punto
donde se compone la imagen, con un patron de salto alterno los intercambios caian SIEMPRE en fotogramas saltados y el 3D (Sonic) quedaba
congelado en una pose vieja mientras el HUD y el reloj (2D) seguian avanzando. Medido en PC con el mismo patron: **1 imagen 3D distinta en
300 fotogramas (congelado) -> 151**; sin salto, 301. Ahora saltar solo omite el dibujado y nunca descarta la lista (prueba nueva en selftest3).
La v1.2 y la v1.3 producen un estado de RAM y contadores de programa **identicos** con las mismas entradas (3600 M unidades), asi que la
actualizacion no dano la logica del juego: era un fallo de dibujado.

**Captura de pantalla (DISPCAPCNT)** implementada: el juego la usa para doble bufer de video y efectos. Pruebas en selftest4.
**Cinematicas:** el juego tiene 6 videos Mobiclip (`movie/opening.mods`, `dsev1010`, `dsev4020`, `dsev4040`, `dsev4070`, `dsev5021`). Se detectan por el
archivo que el juego lee de la "tarjeta". Con eso: (1) **saltar cinematicas** (No / si van lentas / siempre) pulsando START solo mientras se lee un video;
(2) **sistema de cinematicas HD**: si hay un video con el mismo nombre base en la carpeta de cinematicas de la app, el port pausa el juego, lo reproduce a pantalla
completa y, al terminar o al tocar la pantalla, reanuda saltando el video original. Aun no hay videos HD incluidos.
**Parpadeos:** suavizado automatico de destellos de 30 Hz (solo cuando la imagen oscila fotograma a fotograma) y **aviso de luces parpadeantes** antes de jugar.
**Rendimiento:** perfil Normal / Gama baja (1 de cada 2 fotogramas) / Extremo (1 de cada 3), ademas del salto automatico. La emulacion, el sonido y los controles nunca se saltan.
**Menus:** Ajustes y Trucos rehechos con tarjetas; menu principal con boton **Salir** y animacion de apagado de consola portatil.

### v1.4.4 — mini cinemática 3D del inicio y parpadeo de los créditos (causa raíz)
La mini cinemática del inicio (Sonic corriendo, antes del título) salía vacía y lenta. Había DOS fallos de emulación, ninguno de rendimiento:
1. **Registros de resultado del motor 3D sin implementar.** El juego usa el motor 3D como calculadora de matrices: lee `CLIPMTX_RESULT` (0x04000640-0x0400067C, 16 palabras)
   unas 16 700 veces por cada palabra. Yo devolvía ceros, el juego calculaba una proyección nula (`MTX_MULT_4x3` con 12 ceros) y todos los vértices acababan con `w = 0`.
   Ahora estan `CLIPMTX_RESULT`, `VECMTX_RESULT`, `POS_TEST`/`POS_RESULT` y `VEC_TEST`/`VEC_RESULT` (pruebas en selftest3).
2. **Sprites de bitmap (OBJ modo 3) sin soporte.** El juego dibuja el 3D en las dos pantallas alternando una escena por fotograma, capturandola a un banco de VRAM (C o D)
   y mostrandola con sprites de bitmap en el motor B; sin ellos, el motor B enseñaba su fondo blanco un fotograma de cada dos. Ese era también el origen del
   **parpadeo de los créditos del inicio**: bajó de ~20 saltos bruscos de brillo en 900 fotogramas a 2. Pruebas en selftest4. Además la captura de pantalla ahora se hace antes de mostrar.
Con eso el suavizador de parpadeos ya no mezcla en esa escena (seguía activo, pero solo actúa si la imagen oscila).
**Saltar la intro:** se detecta por los archivos que lee el juego (`narc/opening_lz7.narc` = empieza, `narc/title_lz7.narc` = título). Con el ajuste "Saltar cinemáticas e intro" en "Si van lentas" o
"Siempre" se pulsa START solo dentro de esa fase: sin saltar dura 1917 fotogramas (~32 s); saltando, 23, y se queda en "PRESS START" sin entrar al menú.
**Medido en un Samsung A06 (v1.4.3):** en el diálogo del tutorial `emu 18,4 ms + dibujo 5,8 ms` (40 FPS, 67 %), en "Initializing save data" `emu 18,2 + dibujo 4,8` (49 FPS) y en el título `emu 8,3 + dibujo 1,6` (61 FPS).
La emulación sola ya pasa del presupuesto de 16,7 ms: el cuello de botella es el procesador emulado, no la resolución.

### Contador de FPS (v1.4.3)
Contador estilo PPSSPP en el juego: FPS, velocidad %, minimo/maximo de sesion y de 10 s, y ms por fotograma separados en emulacion y dibujo.
Referencia en PC (nivel 1, 1x): 6,4 ms por fotograma = 4,3 emulacion + 2,1 dibujo (33 %), peor 10,7 ms.

### Icono de la app
`tools/make_icons.py` convierte una imagen en el icono adaptable (drawable-*dpi/ic_launcher_foreground.png, fondo y mipmap-anydpi-v26). Modo `photo` (ilustracion a pantalla completa, la de Sonic corriendo) o `logo` (fondo liso/transparente); se elige solo.
El workflow lo ejecuta antes de compilar si encuentra `icon.png` (o `icon.jpg`, `logo.png`, `app-icon.png`); si no, usa los recursos ya incluidos. Probado en local
(script + simulacion del paso en 3 disposiciones de archivos); no probado con aapt2/Gradle.

### Verificacion del Kotlin (nuevo)
La v1.4 fallo en GitHub por un error de compilacion de Kotlin que yo no habia podido ver: `movie/*.mods` dentro de un comentario (en Kotlin los
comentarios de bloque SE ANIDAN, asi que `/*` abre otro comentario sin cerrar). Corregido, y ahora el Kotlin se compila de verdad con Kotlin 1.9.24
contra android.jar (con stubs minimos de AndroidX): 0 errores. Evita escribir `/*` dentro de comentarios.

### Lo que NO esta verificado (no tengo Android ni dispositivo)
- El Kotlin nuevo (Ajustes, Trucos, menu, apagado, aviso, reproduccion HD) COMPILA, pero no se ha visto en pantalla ni en un dispositivo.
- El arreglo de Sonic esta demostrado en PC con un patron de salto simulado; falta confirmarlo en tu movil.
- "Optimizar 100% mas" no es medible ni prometible: en PC la composicion 2D bajo de ~4,2 a ~2,8 ms y el juego va ~22% mas rapido en total; el perfil Gama baja
  reduce a la mitad el dibujado. Un movil muy modesto puede seguir sin llegar a 60 fps.
- El parpadeo del inicio (~fotograma 850) sigue existiendo en parte: es del propio juego (alterna bancos de VRAM y pantallas cada fotograma). El suavizado reduce su amplitud a la mitad.
- Musica incorrecta en el primer mapa: sin resolver.

## Estado de los bugs reportados (v1.3)
| # | Bug | Estado |
|---|---|---|
| 1 | Colores corruptos en verde y negro (cinematica/dialogos) | **Arreglado y verificado en PC.** Causa real: el juego usa PALETAS EXTENDIDAS (DISPCNT bits 30/31, bancos E/F/H/I de VRAM) y el motor leia siempre la paleta normal. |
| 7 | Piso con otro color / otra textura | **Arreglado y verificado en PC** (mismo origen: paletas extendidas). El piso del tutorial ahora sale con sus colores reales. |
| 4 | Sonic negro con zapatos rojos al agarrar la planeadora | **Corregido por causa probable, NO verificado en esa escena.** El 3D se dibujaba en el instante del SWAP_BUFFERS; la consola real lo dibuja en el siguiente vblank, con las texturas ya subidas. Ahora se hace igual. (El Sonic 3D del tutorial ya se veia bien.) |
| 2 | Lag en fases especiales | **Mitigado, NO verificado en la fase especial.** Cache de texeles 3D por fotograma, composicion 2D mas rapida, salto de fotogramas. No hay "frustum culling"/"mesh del piso" que optimizar: el 3D es un rasterizador por software. |
| 3 | Lag en la primera cinematica | **No se puede arreglar como se propone.** Ese video lo decodifica el propio codigo del juego (ARM9) en el interprete; no es MJPEG ni hay decodificador de hardware aplicable. Mitigado: composicion 2D ~35% mas barata y salto de fotogramas. |
| 5 | Mas lag y pixelado general | No hay "resolucion automatica": la resolucion es la que eliges. El 2D (HUD, fondos, sprites) es nativo 256x192 y no se "rehace"; el 3D si sube con 2x/3x/4x pero cuesta CPU. Nuevo filtro **Muy suave (bicubico)**, ahora por defecto. |
| 6 | Sonido trabado | Ajuste **Bufer de audio** (80/200/400 ms), pre-buffer y control de velocidad adaptativo (el audio se ralentiza un poco en vez de cortarse). Si el movil no llega a 60 fps el juego va mas lento por completo. |
| 8 | Musica del primer mapa incorrecta | **Sin resolver.** No hay "tabla de musica" que corregir: el juego elige la pista con su propio codigo. Si suena otra, es un fallo de emulacion que no he podido reproducir. Necesito: nombre exacto del nivel y como suena la que sale vs la correcta. |

## Novedades de la v1.2
- **Modo horizontal**: pantallas una al lado de la otra a pantalla completa, botones encima. Orientacion automatica/vertical/horizontal en Ajustes.
- **Editor de controles**: posicion y tamano de cada control, por separado en horizontal y en vertical (Ajustes > Editar posicion y tamano).
- **Piso que no se veia**: eran los fondos extendidos (BG2/BG3 en modo 5). Ahora se dibujan: afines, extendidos (mapa de 16 bits, bitmap, color directo),
  sprites rotados y mezcla alfa/fundidos. En el tutorial ya aparecen el piso y los totems.
- **3D**: iluminacion difusa/ambiental (hasta 4 luces) y sombreado toon (tabla de 32 colores). Pensado para que Sonic deje de verse como silueta negra.
- **Sonido**: los 16 canales de la ARM7 (PCM8, PCM16, ADPCM, PSG, ruido) mezclados a 32728 Hz estereo, reproducidos con AudioTrack.
  Verificado con la ROM real volcando el audio a WAV: musica sin saturar y con notas reconocibles. (No lo he podido ESCUCHAR.)
- **Rendimiento**: resolucion 3D por defecto 1x; salto de fotogramas automatico (omite video+3D cuando un fotograma tarda >20 ms; maximo 2 seguidos).
- **Menu nuevo** con pastillas (estilo Sonic R Android Edition), adaptable a horizontal/vertical.

## NO verificado (no tengo Android SDK ni dispositivo)
- Que el Kotlin nuevo compile (editor de controles, menu, audio, modo horizontal): se reviso a mano, pero nunca se ha compilado.
- Que la iluminacion/toon arreglen a Sonic en la escena concreta que viste (se probo con escenas sinteticas, no con esa escena).
- Que el salto de fotogramas baste para las fases especiales en tu movil.
- Que el APK **compile** (la interfaz Kotlin nunca se ha compilado) y que corra bien en un movil.
- La velocidad real en un movil (el interprete puede ser lento en gama baja: el juego iria a camara lenta).
- El presentador OpenGL ES (reescalado/filtros), los botones tactiles y el mapeo del toque en un dispositivo real.
- Que el parche de **pantalla unica** haga lo esperado durante un nivel normal: se aplica sin errores y el juego sigue
  corriendo, pero en el tutorial no cambia nada visible.

## NO implementado
- Display capture (la SEGUNDA parte de la cinematica de introduccion se ve con ruido; se puede saltar con START). Ventanas, mosaico, paletas extendidas.
  3D: brillo especular, highlight, niebla, antialiasing, contornos, matriz de textura. WiFi. Escenas pueden verse incompletas.
- Super Sonic: la logica esta probada pero esta **inerte** hasta descubrir las direcciones de RAM del juego.

## Los bloqueos que se resolvieron (por si vuelven a aparecer)
1. `OS_GetBootType` (0x027FFC40) debe valer 1 y la cabecera de la ROM estar en 0x027FFA80: sin eso `FS_Init` no monta la ROM y
   el overlay 19 nunca se cargaba.
2. SPI del ARM7 (energia, firmware, tactil); la flash del firmware exige el protocolo WREN/RDSR (bit WEL), si no el ARM9 reintenta siempre.
3. EEPROM de guardado por AUXSPI; sin ella el juego muestra "The save data could not be accessed".
4. Aviso de la cola de geometria 3D (IE bit 21) con retardo: la rutina de servicio borra el aviso al terminar.
5. Trucos AR: un condicional falso salta **hasta D0/D2**; y los trucos solo se aplican cuando el ARM9 ya se descomprimio
   (si no, se escribe sobre datos comprimidos y el juego se estrella).

## Herramientas
- `core/debug/shot.cpp`: ejecuta la ROM N unidades, simula pulsaciones y guarda las pantallas (PPM). Ejemplo:
      g++ -std=c++17 -O3 -Icore core/arm_cpu.cpp core/ds_system.cpp core/ds_video.cpp core/gpu3d.cpp core/nds_rom.cpp core/cheats.cpp core/debug/shot.cpp -o shot
      ./shot rom.nds 1500000000 /tmp/cap 100 "600:20:8,700:20:8"      # START (mascara 8) en t=600M y 700M unidades; captura cada 100M
  Mascaras: A=1 B=2 SELECT=4 START=8 DER=10 IZQ=20 ARR=40 ABA=80 R=100 L=200 X=400 Y=800 (hex). Variable `SHOT_CHEAT="XXXXXXXX YYYYYYYY ..."` aplica un truco.
- `core/debug/*`: trazas (llamadas, FIFO, DMA, IRQ, SPI...), usadas para diagnosticar los bloqueos de arriba.
- `tools/`: `nds_extract.py`, `arm_lift.py` (prototipo de lifter), `arm_cpu_difftest.py` (interprete vs Unicorn).

## Pruebas (PC)
    cd core
    SRC="arm_cpu.cpp ds_system.cpp ds_video.cpp gpu3d.cpp nds_rom.cpp"
    g++ -std=c++17 -O1 -fsanitize=address,undefined cheats.cpp layout.cpp selftest.cpp -o t1 && ./t1
    g++ -std=c++17 -O1 -fsanitize=address,undefined $SRC cheats.cpp mods.cpp selftest2.cpp -o t2 && ./t2
    g++ -std=c++17 -O1 -fsanitize=address,undefined gpu3d.cpp selftest3.cpp -o t3 && ./t3
    g++ -std=c++17 -O1 -fsanitize=address,undefined $SRC selftest4.cpp -o t4 && ./t4
    g++ -std=c++17 -O2 -shared -fPIC -w arm_cpu.cpp test_capi.cpp -o libarmtest.so && python3 ../tools/arm_cpu_difftest.py ./libarmtest.so 60000 40000 1

## Trucos
Action Replay: tipos 0,1,2, 3-A (si es FALSO se salta todo hasta el siguiente D0/D2), B, C/D1, D0, D2-DC, E. Tipo F ignorado.
Funcionan trucos de datos y de codigo (el interprete ejecuta la memoria parcheada). Solo se aplican tras el arranque del ARM9.
Viene preinstalado (desactivado) el parche **"Pantalla unica (Fix main 2D screen)"** del codigo que aportaste.

## Privacidad
La app guarda una copia privada de tu ROM y tu partida (`save.sav`) en su almacenamiento interno. Nunca las compartas ni las subas a un repositorio.
