<p align="center">
  <img src="promo/out/07_grafico_destacado_1024x500.png" alt="Teclado Aurebesh" width="100%">
</p>

<h1 align="center">Teclado Aurebesh para Samsung One UI 9.0</h1>

<p align="center">
  <b>El alfabeto de Star Wars en tu teclado.</b> Las teclas muestran glifos Aurebesh; lo que escribes se envía en letras normales,
  así cualquiera puede leerlo. Con autocorrector, deslizar para escribir, emojis con búsqueda, portapapeles con imágenes,
  teclado dividido para Fold y un panel de inteligencia que funciona sin internet.
</p>

<p align="center">
  <a href="https://github.com/JonathanCruze/teclado-aurebesh-samsung-oneui9/raw/main/releases/TecladoAurebesh.apk">
    <img src="https://img.shields.io/badge/%E2%AC%87%EF%B8%8F%20%20DESCARGAR%20APK%20%E2%80%94%20Teclado%20Aurebesh%203.2-1B2838?style=for-the-badge&logoColor=white&labelColor=1B2838&color=7FD3F0" alt="Descargar APK">
  </a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/versi%C3%B3n-3.2-7FD3F0?style=flat-square" alt="versión 3.2">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square" alt="Android 8+">
  <img src="https://img.shields.io/badge/Samsung-One%20UI%209.0-1428A0?style=flat-square" alt="Samsung One UI 9.0">
  <img src="https://img.shields.io/badge/sin%20anuncios-%E2%9C%93-2E7D32?style=flat-square" alt="sin anuncios">
  <img src="https://img.shields.io/badge/funciona-offline-455A64?style=flat-square" alt="offline">
  <img src="https://img.shields.io/badge/sin%20recopilaci%C3%B3n%20de%20datos-%E2%9C%93-2E7D32?style=flat-square" alt="sin recopilación de datos">
  <img src="https://img.shields.io/badge/licencias-OFL%20%C2%B7%20MIT%20%C2%B7%20MPL--1.1%20%C2%B7%20Apache--2.0-6A1B9A?style=flat-square" alt="licencias">
</p>

> **Compatibilidad.** Optimizado y probado en **Samsung Galaxy con One UI 9.0 (Android 17)**. Cualquier otra versión de
> Android u otro fabricante es **experimental y está sujeta a fallos**: la app lo detecta y muestra un aviso.
> Página del proyecto: [docs/index.html](docs/index.html) · Versiones: [Releases](https://github.com/JonathanCruze/teclado-aurebesh-samsung-oneui9/releases)
>
> **Pantalla externa del Z Flip.** En la pantalla de la tapa, One UI usa siempre el teclado Samsung, sea cual sea el teclado
> elegido; ningún teclado de terceros funciona ahí. Aurebesh lo avisa en su estado cuando se abre en esa pantalla. Abre el
> teléfono para escribir en Aurebesh.

---

## Instalar en tres pasos (sin saber qué es GitHub)

1. **Descarga el APK** desde el teléfono con el botón grande de arriba. Si el navegador pregunta, elige *Descargar de todas formas*:
   es un archivo de ~2,6 MB firmado por este proyecto.
2. **Abre el archivo** desde la barra de notificaciones o desde *Mis archivos › Descargas*. Si Android dice que no permite instalar
   apps desconocidas, toca **Ajustes** en ese aviso y activa *Permitir de esta fuente* para el navegador; vuelve atrás y toca **Instalar**.
3. **Abre Teclado Aurebesh** y sigue la tarjeta **Ponlo en 3 pasos**: activar el teclado en los ajustes del teléfono, elegirlo
   y probarlo. Android avisará de que un teclado puede ver lo que escribes: ese aviso sale con cualquier teclado nuevo.
   Para volver al teclado de Samsung en cualquier momento, mantén pulsada la barra espaciadora.

Para actualizar, descarga el nuevo APK e instálalo encima: conserva tus ajustes.

> **De la 2.8 (o anterior) a la 2.9 hay que desinstalar primero.** La clave con la que se firmaban los APK hasta la 2.8
> se perdió y la 2.9 va firmada con una nueva; Android no deja instalar encima una app firmada con otra clave (avisa de
> que el paquete «entra en conflicto» o de que la app «no se instaló»). Antes de desinstalar, abre *Privacidad y datos ›
> Exportar ajustes…* para llevarte los ajustes, los atajos y el diccionario personal en un archivo; con la 2.9 puesta,
> *Importar ajustes…* los devuelve. De la 2.9 en adelante se vuelve a actualizar instalando encima.

> **Si el teléfono dice que la app puede ser dañina o no segura.** Hay dos avisos de Google Play Protect posibles con una
> app instalada desde fuera de la tienda. Uno sale cuando la app está hecha para un Android más de dos versiones anterior
> al del teléfono: hasta la 2.7.1 la app apuntaba a Android 14 y en un teléfono con Android 17 lo recibía; desde la 2.8
> apunta a Android 15 y ya no debería salir. El otro sale con las apps que Play Protect todavía no conoce (cada versión
> nueva es un archivo que no ha visto antes) y ofrece analizarla. En los dos casos: este teclado no recopila ni envía
> nada, el código está en este repositorio, el APK va firmado con la clave del proyecto (nueva desde la 2.9) y su huella SHA-256 está en
> [releases/README.md](releases/README.md) para comprobar que el archivo es el publicado aquí. Instálala solo si la
> descargaste de esta página.

### Novedades de la 3.2
Casi todo en el juego de cartas «Veinte» (la segunda pantalla, deslizando a la izquierda):

- **Tableros: tres mesas para elegir.** La tienda tiene una sección nueva, «Tableros». Los tableros cambian cómo se
  ve la mesa, no las reglas, y valen para las partidas con apuesta. Comprar uno lo deja puesto; se cambia con «Usar».
  - *Classic Board*, el de fábrica, sustituye a la mesa de la 3.1: el oponente arriba y tú abajo, cada uno en su
    franja de cristal, con el total grande y las cartas en una fila (seis casillas que pasan a nueve al llegar la
    séptima carta). Entre las dos franjas, el tanteo, con las reglas y el sonido en las puntas. En la pantalla de
    tapa y con el teléfono apaisado, donde no hay alto, van dos rejillas de 3 × 3 lado a lado.
  - *Vintage Board* (400 créditos): dos rejillas de 3 × 3 sobre la mesa de juego de una nave vieja. Una sola
    superficie de metal gastado; la zona de cada jugador la marca una línea de luz embutida, que se enciende con el
    turno, en verde al ganar la ronda y en rojo al perderla. El total va en un lector con visera.
    Sigue al tema del teclado, como los demás: la mesa toma el color de fondo de tu teclado, y las luces y los
    números del total, el color de acento (en el tema Contraste, los números van en blanco).
  - *Zensational Board* (600 créditos): la mesa del modo zen —los totales y las cartas, con lo mínimo alrededor— en
    las partidas con apuesta y con los colores de tu tema.
- **El modo chill ahora se llama modo zen**, y enseña menos: los totales, las cartas y de quién es el turno, sin
  casillas vacías, bordes ni anillos. Sigue sin apuestas, con poca luz y colores cálidos, y si dejas de tocar la mesa
  se va apagando sola. Lleva siempre su propia mesa, elijas el tablero que elijas.
- **Racha en el modo zen.** Junto al marcador, una llama pequeña cuenta las partidas que llevas ganadas seguidas.
  Sube al ganar y vuelve a cero al perder; salir a media partida no la cambia. Si no llevas ninguna, no se ve.
- **Plegables.** En el Fold desplegado, el Classic Board pone las dos franjas a lo ancho, y el Vintage y el
  Zensational, las dos rejillas lado a lado, con la mano del oponente a la vista. Si pliegas, despliegas o giras con
  el cartel de fin de partida abierto, el resultado ya no se pierde; y el vestíbulo, la tienda, el mazo y las reglas
  se acomodan al ancho nuevo.
- **Más fácil de leer.** Con el Classic Board, las cartas de tu mano apagadas (mientras juega el oponente), los rombos
  de los dorsos y las rondas ganadas se distinguen también en la pantalla de tapa y con el teléfono apaisado. En los
  temas claros, ganar va en verde y perder en rojo, en lugar de casi negro.
- **Con la letra del sistema muy grande.** «Terminar turno» y «Plantarse» se leen enteros en los tres tableros y en
  el modo zen, y «Abandonar», en los tres tableros: en vertical, apaisado, en la pantalla de tapa y en el Fold
  desplegado. En la hoja de compra, «Comprar» y «Cancelar» quedan siempre a la vista.
- **Detalles.** El vestíbulo dice que la tienda vende tableros y, si buscas «tablero» en la app, sale el juego. El
  aviso de lo que acabas de comprar ya no se pierde al desplegar o girar. Con lector de pantalla, cada panel dice su
  estado.
- **Fuera del juego.** Si la ventana cambia de ancho (al desplegar o al mover el divisor de la pantalla dividida),
  los ajustes del teclado se acomodan al ancho nuevo; con un diálogo abierto, esperan a que lo cierres para no perder
  lo que escribías.
- **Pendiente conocido.** En una ventana muy estrecha (pantalla dividida o flotante), «Abandonar» puede quedar en
  parte debajo del marcador de página. En la pantalla de tapa (en inglés y en alemán) y en teléfonos pequeños
  apaisados, el Classic y el Vintage no siempre enseñan la marca de turno: el turno se sigue viendo por el borde
  encendido del panel.

### Novedades de la 3.1
Todo en el juego de cartas «Veinte» (la segunda pantalla, deslizando a la izquierda):

- **Modo chill, para jugar sin prisa antes de dormir.** Un interruptor en la pantalla principal del juego que cambia
  varias cosas a la vez:
  - *Sin nada en juego:* partidas sin apuesta contra el oponente más tranquilo, que no tocan tus créditos ni cuentan
    como ganadas o perdidas.
  - *A la luz de unas brasas:* el juego entero se pinta casi negro, en ámbar y rojo, sea cual sea el tema del teclado.
    Ningún color lleva azul —la luz que más despierta— y las superficies grandes llevan poco verde. Medido sobre la
    mesa frente a los temas oscuros: el azul queda en la práctica a cero y, contando también el verde, unas dieciséis
    veces menos, con menos de la mitad de luz en total. Es una estimación para comparar paletas, no una medida de la
    luz de tu teléfono: bajar el brillo sigue siendo lo que más ayuda.
  - *Sin interrupciones:* no hay carteles que cerrar; la ronda siguiente y la partida siguiente empiezan solas.
  - *Se apaga contigo:* si dejas de tocar, a los 40 segundos la mesa empieza a oscurecerse y medio minuto después
    queda a oscuras y quieta. Un toque la devuelve. La app nunca mantiene la pantalla encendida.
  - *En silencio:* su sonido va aparte, apagado de entrada y, si lo enciendes, a menos de un tercio de fuerza.
- **Regla nueva: contra un plantado, la ronda se decide sola.** Si el oponente se planta con menos de lo que tú ya
  tienes en la mesa, la ronda es tuya al momento: ya no te llega otra carta que pueda pasarte. Y si es él quien está
  plantado, ganas en cuanto lo superas sin pasarte de 20, sin tener que acordarte de plantarte. Vale igual para los
  dos: por eso «Plantarse» se apaga mientras vas por debajo del oponente, porque sería darle la ronda. El veterano y
  el maestro no se plantan nunca por debajo de ti; el aprendiz sí, y es una de las maneras de ganarle.
- **Una mesa que se entiende de un vistazo.** Cada jugador tiene su panel hacia su lado de la mesa —el oponente
  arriba a la derecha, tú abajo a la izquierda—, con su contador grande y sus cartas en una rejilla de 3 × 3. Junto
  al panel del oponente, su mano boca abajo; junto al tuyo, dos accesos: las reglas (se abren sin perder la partida,
  y Atrás vuelve a ella) y el sonido. Entre los dos paneles, el tanteo: tres puntos por jugador que se van rellenando.
  Los nombres van escritos en Aurebesh. «Cómo se juega» tiene una tarjeta nueva, «Cómo leer la mesa».
- **El estado de cada uno, sin dudas.** Cada panel lleva una sola marca que se distingue por color, dibujo y texto:
  de quién es el turno, plantado, 20 justos, más de 20, se pasó, ganaste, perdiste o empate. El panel de quien gana la
  ronda lleva su anillo verde, y el de quien la pierde, el de aviso.
- **Botones cómodos y sin sustos.** «Terminar turno» ocupa el 60 % del ancho y 64 dp de alto; «Abandonar» es un botón
  fino, apartado arriba; la apuesta va en una ficha del color del tema. Si en tu turno pasas de 20, el botón grande
  dice «Perder la ronda» y «Plantarse» se apaga hasta que restes con una carta. Un toque doble ya no elige el signo
  de una carta doble, ni cierra el cartel de fin de ronda sin leerlo, ni compra una carta en la tienda, ni toca lo
  que aparece debajo al cambiar de pantalla, al encender el modo chill o al cerrar un aviso.
- **Cristal liso con líquido.** Además de los paneles, llevan líquido dentro las cartas de la mano y los dos botones.
  El fondo es una malla de degradados con los colores de tu tema, y la carta doble pasa del azul al rojo en un
  fundido, sin línea que la parta. Sigue deteniéndose fuera de la mesa, con las animaciones apagadas y en ahorro de
  batería.
- **Una pista sutil.** A la carta de tu mano que, jugada ahora, te deja en 20 justos le brilla el borde. Es la jugada
  que más partidas decide.
- **Sonido, sin música.** Trece efectos sobrios, hechos para no cansar: lo que más se repite cambia un poco de fuerza
  y de tono cada vez. Se apagan con un interruptor en el vestíbulo o desde la propia mesa.
- **El azar, auditado.** Las cartas del mazo se revisaron con más de dos millones de robos simulados: salen como de un
  mazo bien barajado, igual para ti que para el oponente, y el oponente no ve nada que no esté a la vista. La
  auditoría queda como prueba fija del proyecto.
- **Precios y créditos.** Las cartas dobles (±) cuestan 175 créditos; las que restan siguen a 120. Si te quedas sin
  créditos para la apuesta mínima, se reponen solos a 75 (ya no hay botón escondido). Los créditos llevan su signo, el
  de la tecla «$» del teclado, en el saldo, en la apuesta y en la tienda.
- **Plegables y pantalla de tapa.** El Fold desplegado en vertical pone los dos paneles uno junto al otro, con las
  cartas más grandes. Los accesos a las reglas y al sonido están también ahí y en la pantalla de tapa, y en la tapa
  «Jugar» cabe sin tener que desplazar.
- **Detalles del inicio.** La apuesta que eliges se recuerda aunque salgas sin jugar; el mazo completo dice cómo
  cambiar una carta; lo que la tienda dice al comprar queda siempre a la vista.
- El rival se llama «Oponente» en todos los niveles.

### Novedades de la 3.0
- **La app, fácil de recorrer.** El buscador va arriba y entiende lo que uno escribe («corrector», «vibrar»,
  «respaldo», «desactivar sonido», «swipe»; sin tildes, en singular o plural y con una errata de margen). Cada
  resultado dice dónde está el ajuste y cómo está ahora, y al tocarlo abre su página, baja hasta el control y lo
  resalta. Debajo, ocho accesos rápidos (Tema, Tamaño, Idiomas, Corrector, Sonido y vibración, Deslizar,
  Portapapeles, Asistente IA) y la lista de páginas con su estado real («Corrector sí · sugerencias sí»).
- **Páginas con orientación.** Barra fija con atrás, título y lupa; índice de secciones en las páginas largas;
  Atrás vuelve por donde llegaste y al mismo punto, también después de girar el teléfono. Nombres que dicen lo que
  hay dentro: *Tema y colores*, *Sonido, vibración y gestos*, *Respaldo y privacidad*, *Modo a una mano*.
- **El teclado de prueba viene recogido** en una barra inferior que se abre al tocarla: abierto tapaba casi media
  pantalla. La ayuda cabe en una pantalla (preguntas plegadas) y en un plegable desplegado la app usa dos columnas.
- **El asistente de IA, también en Instagram.** Los mensajes y comentarios de Instagram piden al teclado «sin
  sugerencias» y el asistente se apagaba con la misma condición que el corrector. Ahora solo se apaga en
  contraseñas, direcciones web y correos.
- **Una segunda pantalla con un juego de cartas: «Veinte».** Desliza a la izquierda desde la pantalla principal (o
  toca el marcador de dos puntos de arriba a la derecha, que avisa con un pequeño rebote hasta tu primera visita).
  Se trata de acercarse a 20 sin pasarse, a tres rondas, contra un rival que sube de nivel con la apuesta.
  - Empiezas con 100 créditos y apuestas 5, 10, 25, 50 o 100 por partida.
  - Tienes de fábrica diez cartas que suman; las que restan y las dobles (tú eliges el signo al jugarlas) se compran
    en la tienda a 120 créditos, y con ellas armas tu mazo de diez. Solo se juega una carta de mano por turno.
  - La mesa enseña un contador grande por jugador y nada más; lo que ahora no se puede usar y quien no tiene el
    turno se oscurecen. Los números van en Aurebesh (con las letras de ayuda del teclado en *Nunca*, solo en
    Aurebesh), las cartas que suman son azules y las que restan, rojas, con aspecto de cristal esmerilado sobre los
    colores de tu tema.
  - Dentro del cristal de cada panel se mueve despacio un líquido del color de acento del tema, más vivo en el
    panel de quien tiene el turno. Se detiene fuera de la mesa, con las animaciones del sistema apagadas y en
    ahorro de batería.
  - La partida se guarda paso a paso: si sales de la app, la retomas donde estaba.
  - Sin créditos para la apuesta mínima, hay un botón escondido en los ajustes de la app que devuelve el contador
    a 100.

### Novedades de la 2.9.2
- **«Servidor propio» también con servicios en la nube.** El asistente de IA ya hablaba con Ollama, LM Studio o
  llama.cpp en tu computadora. Ahora también con servicios alojados que usan el mismo dialecto (compatible con OpenAI)
  y que rechazan los parámetros de muestreo: si el servidor contesta con un error 400, la petición se repite una vez
  en su forma mínima (modelo, mensajes y un tope de salida con margen) y se recuerda para las siguientes.
- **La clave no viaja en claro.** Una dirección escrita sin `http://` ni `https://` usa `https://` salvo que sea de
  la red local (una IP privada, `localhost`, un nombre `.local`).
- **Probar conexión** ya no depende de que el servidor publique su lista de modelos: si no la da, se comprueba con
  una petición minúscula al modelo que hayas escrito.

  Con un servidor en la nube, el texto que le pases al asistente sale del teléfono hacia ese servicio; el resto del
  teclado (corrector, deslizado, sugerencias) sigue funcionando solo en el teléfono.

### Novedades de la 2.9.1
- **La esquina de Datapad en todos los temas.** Las teclas de todos los temas llevan ahora la esquina de 3 dp de
  *Datapad* (en la 2.9 compartían la de 4 dp de *Imperial*; hasta la 2.8 cada tema tenía la suya, de 3 a 12 dp).

### Novedades de la 2.9
Lo pedido tras usar la 2.8 a diario en un Galaxy Z Flip 7 y un Z Fold 7.
- **El sable de luz acierta más y perdona más.** El reconocedor de la escritura deslizando se midió con un banco de más
  de 8 000 trazos simulados con errores de dedo (desvío del pulgar, esquinas recortadas, pasarse de largo, empezar o
  acabar en la tecla vecina, pararse a pensar) y se cambió lo que más fallaba:
  - *Empezar o acabar en la tecla de al lado* ya no descarta la palabra: era la primera causa de fallo (con un extremo
    en la vecina, acierto a la primera del 35 % al 63 %, y del 43 % al 82 % contando las tres de la cinta).
  - *Las palabras largas* ya no pierden contra otra más corta y frecuente («interrumpida» no acaba en «interrumpa»).
  - *Pararse a buscar la letra siguiente* ya no rompe la palabra.
  - *Se desliza toda la lista*: antes quedaban fuera las 70 000 formas menos usadas («tianguis», «jitomate»,
    «apapachar») y los nombres propios que la lista no trae (Guadalajara, Oaxaca, Ximena). Las palabras mexicanas de
    uso diario («chido», «neta», «chamba», «wey») pesan como una palabra corriente y no como una rara.
  - *Con contexto*: la palabra anterior cuenta («muchas» + un trazo dudoso = «gracias»), y si cambias la palabra
    deslizada por otra de la cinta, esa pareja se recuerda; pesa poco la primera vez y más cuanto más se repite, para
    que una elección suelta no vuelque después un trazo bien hecho.
  - *Los nombres no se cuelan*: un apodo, un nombre de la saga o una palabra de la lista mexicana solo ganan a una
    palabra corriente si además son lo que mejor encaja con el trazo («taco» no es *Tavo*, ni «aro» *Artoo*).

  En el banco, con uso realista y dedo normal: 80 % → 92 % a la primera (98 % entre las tres de la cinta); con dedo
  torpe, 55 % → 76 %; mexicanismos, 58 % → 89 %; nombres propios, 46 % → 94 % (casi el 100 % entre las tres de la
  cinta). Son trazos simulados, no medidas en teléfono. Cada trazo se sigue reconociendo en pocos milisegundos.
- **Español de México.** Lista nueva de unas 4 350 palabras y formas de allí (`res/raw/mexico_es.txt`): más de 1 800 que el
  diccionario no traía («godín», «michi», «tecito», «chelita», «quesabirria», «wasapear», abreviaturas de chat como
  «tkm» o «xfa») y 2 500 que tenía arrinconadas como rarísimas. Se respetan al escribirlas, se completan y el corrector
  arregla sus erratas a una letra. Los apodos y nombres de pila corrientes salen con su mayúscula (Pame, Sebas, Xime,
  Chema, Lety). «nimodo», «deveras», «afuerzas» y «conpermiso» se separan. En las 460 frases de chat de la batería de
  pruebas el teclado ya no cambia ninguna palabra (solo pone su mayúscula a TikTok). Quien viene de la 2.8 y tenía
  aprendidas esas palabras juntas o esos apodos (allí el corrector los cambiaba y había que guardarlos) los suelta
  una vez, al actualizar o al importar sus ajustes, para que lo nuevo actúe.
- **Corrector menos agresivo.** Una palabra que no conoce ya no se cambia sola por otra que está a más de dos letras de
  distancia: antes «tecito» pasaba a «tesoro», «calorón» a «campeón» y «michi» a «mucho». La candidata se queda en la
  cinta, a un toque, y si hay una palabra corriente más cercana gana esa («angre» es «sangre» y no «antes»). En 3 450
  erratas de prueba no se pierde ninguna corrección buena y se ganan 99.
- **Las groserías se respetan.** Las que se escriben en un chat entre amigos ya no se cambian por otra palabra (antes
  «güevos» acababa en «Grievous»). Como las que ya traía el diccionario, nunca se proponen ni se completan solas.
- **Star Wars sin llevarse palabras por delante.** El léxico trae seiscientos nombres raros y casi cualquier apellido,
  apodo o marca se parece a alguno. Ahora solo se corrige sola hacia un nombre de la saga lo que casi seguro es una
  errata suya: cinco letras o más tecleadas y una sola letra de diferencia («anakn», «kenobu», «curuscant»,
  «tattoine»); a dos letras de distancia, nunca («palatino» ya no es Palpatine: queda en la cinta). En una lista de
  3 884 palabras legítimas que el diccionario no conoce, las que se cambiaban solas por un personaje o planeta pasan
  de 226 a 2. Se conserva lo que se quiere: «anakin» → *Anakin*, «padme» → *Padmé*, «corus» ofrece *Coruscant*. El
  precio: las erratas de los nombres cortos («jeid», «yodq») ya no vuelven solas; Jedi y Yoda quedan a un toque en la
  cinta. En la cinta, además, el léxico no va por delante de las palabras corrientes («manda» ofrece *mandar*, no
  *Mandalore*).
- **Fold como Samsung Keyboard.** Con el teclado partido, cada mitad mide lo mismo que la de Samsung Keyboard en un
  Z Fold 7 desplegado (medido sobre una captura): teclas de 47 × 54 dp, separación de 11 dp en horizontal y 9 dp en
  vertical, margen de 18 dp y la fila de abajo con las mismas anchuras (símbolos, coma y espacio a la izquierda;
  espacio, punto e intro a la derecha).
- **La misma esquina en todos los temas.** Las teclas de todos los temas llevan la esquina de 4 dp de *Imperial*.
- **Atrás recoge primero el teclado de la app.** En la app de ajustes, con el teclado de prueba abierto, el botón
  Atrás del teléfono lo recoge; el siguiente Atrás vuelve a la página anterior.
- **Tecla Enviar más compatible.** Si una app define su propia acción para la tecla intro, se ejecuta esa acción (antes
  se enviaba la genérica y la app podía cerrar el teclado sin enviar nada); la acción sale siempre por la conexión
  vigente con el campo, y el editor a pantalla completa solo aparece con el teléfono apaisado de verdad. Sobre el
  fallo al responder a un reel en Instagram: revisado el código de esa barra de respuesta, no se encontró nada que el
  teclado hiciera mal, así que no hay una causa confirmada; estos cambios cubren lo que sí podía depender del teclado.
- **Ficha de diagnóstico.** Para las apps que no se pueden probar desde fuera: teclear `qqdiag` en cualquier campo que
  no sea de contraseña lo cambia por una línea con lo que pide ese campo (tipo, acción de la tecla intro), cómo está
  el teclado y qué hizo la última pulsación de intro, y la copia al portapapeles. No incluye nada de lo escrito.
- **Clave de firma nueva.** La anterior se perdió: para pasar de la 2.8 a la 2.9 hay que desinstalar primero (ver
  *Instalar*, más arriba, para no perder los ajustes).

Antes de publicar, una revisión independiente en cuatro frentes (corrector, deslizado, servicio y app, datos y
documentos) encontró 31 defectos y mejoras. Se corrigieron 30, cada uno con su prueba; el que queda es un compromiso de
diseño del deslizado: al tolerar que el trazo empiece en la tecla vecina, «oír» trazada con exactitud escribe «por»
(es la misma recta empezando una tecla antes) y queda la primera en la cinta. La batería completa son 391 pruebas.

### Novedades de la 2.8
Tres personas distintas (alguien que la instala por primera vez sin saber de tecnología, un aficionado que quiere
aprender el alfabeto y una redactora de interfaces) revisaron todas las pantallas de la app; esto sale de ahí.
- **Ponlo en 3 pasos.** La pantalla principal empieza con una guía: activar el teclado, elegirlo y probarlo, con el paso
  en curso marcado, el aviso de Android explicado antes de que salga y cómo volver al teclado de antes. Con el teclado ya
  elegido, la tarjeta se queda en «Teclado activado» y la lista de ajustes sube justo debajo del buscador.
- **¿Sabes leer Aurebesh?** *No*, *Aprendiendo* o *Sí*: es el ajuste de la letra normal en cada tecla, preguntado al
  llegar. En instalaciones nuevas viene en *No*: cada tecla muestra también su letra, para poder escribir desde el primer
  momento. Quien ya usaba el teclado conserva lo que tenía.
- **Página nueva «Aprender Aurebesh»**, la primera de la lista: la letra normal en las teclas, ver en Aurebesh lo que
  escribes y la **tabla del alfabeto**, con cada símbolo, su letra y su nombre (aurek, besh, cresh…), las letras dobles,
  las creadas para este teclado y los números. En *Aprendiendo*, las letras que ya lees sin ayuda salen marcadas.
- **¿Es seguro?** a la vista en la pantalla principal y como primera tarjeta de *Privacidad y datos*, no en el pie.
- **Ayuda con preguntas rápidas**: qué hace el teclado, cómo volver al de antes (con botón), cómo quitarlo, si es seguro,
  el aviso de «aplicación dañina» y la pantalla externa del Flip. Debajo, los trucos del teclado y un apartado
  *Acerca de* con la versión, la compatibilidad y las licencias, que salen del pie de la principal.
- **Sin jerga.** «Glifo» pasa a *símbolo*, «dígrafos» a *letras dobles*, «letra latina» a *letra normal*, «retroceso» a
  *borrar*; el margen inferior se elige como *Ninguno, Pequeño, Mediano o Grande* en vez de en dp; *Inteligencia* se llama
  *Asistente de IA* y dice qué hace y que es opcional; «Sustitución automática» es *Corrección automática*. Los resúmenes
  de la lista dicen qué hay dentro y ya no se cortan. Todo, también en inglés y alemán.
- **Apunta a Android 15 (API 35).** Play Protect avisa al instalar una app que apunta a más de dos versiones por debajo
  de la del teléfono, y con Android 17 eso alcanzaba a la 2.7.1 (apuntaba a Android 14). Las ventanas de la app y del
  teclado se siguen dibujando como hasta ahora (no de borde a borde) y, por si algún sistema las dibujara así, el teclado
  sube el alto de la barra de navegación y la app baja de la barra de estado.
- **Comillas angulares « » con símbolo propio.** Los que la fuente traía en « » son en realidad ≤ y ≥ y pasan a esos
  signos (salen al mantener < y >). Las comillas llevan un diseño nuevo: la cuña del < repetida bajo un mismo techo, como
  la rr repite su diagonal. La raya corta – y la larga — son el guion alargado y salen al mantener el guion; también se
  dibujan • y æ. Con esto, todo lo que el teclado español puede escribir tiene símbolo Aurebesh salvo el grado °, que se
  deja a propósito. Hoja de diseño con las alternativas en `promo/out/previa_comillas.png`.

**Calidad de vida al escribir.** Cinco repasos del teclado (flujo y puntuación, gestos, tipos de campo, cinta de
sugerencias y bandejas) buscaron fricciones de todos los días; cada propuesta pasó por un revisor escéptico antes de
entrar. Nada de esto lleva interruptor nuevo: es como se espera que se comporte un teclado.
- **Elegir una sugerencia ya no estorba a la puntuación.** La palabra elegida en la cinta deja un espacio automático,
  como al deslizar: el signo que sigue se pega a ella (*mañana,* y no *mañana ,*), un espacio no lo duplica y dos
  seguidos ponen el punto. En medio de un texto no añade un segundo espacio. Los cierres `) ] } » ”` y la comilla que
  cierra también se pegan, y cierran la palabra con su corrección: *(tambien)* queda *(también)*.
- **Mayúscula tras ¿ y ¡** al empezar frase (tras una coma, minúscula, como manda la ortografía). Tras `¿` la cinta
  ofrece *Qué, Cómo, Cuándo*, y los interrogativos pegados al signo salen con su tilde: *¿como estas* → *¿Cómo estás*.
- **Las tildes dudosas, a un toque.** La otra lectura de una palabra que solo cambia en la tilde (*si* y *sí*, *que*
  y *qué*, *esta* y *está*, *hablo* y *habló*) sale la primera en la cinta, sin aplicarse nunca sola. Y al **tocar
  dentro de una palabra ya escrita** la cinta ofrece su gemela y sus correcciones, que la sustituyen entera sin
  espacios de más.
- **Nombres propios y marcas con su mayúscula y sus tildes**: *juan* → *Juan*, *mexico* → *México*, *tiktok* →
  *TikTok*, *cdmx* → *CDMX*. Más de 400 nombres de pila, apellidos, países, estados y ciudades de México, marcas y
  apps (y unos 140 en inglés: días, meses, gentilicios, *I'm*), sin los que también son palabra común (*rosa, julio,
  chile, tomas, armando, lucía, cuba*). Borrar justo después devuelve la minúscula, y esa palabra ya no cambia. Dentro
  de una dirección o un correo no se toca nada: *facebook.com* y *juan.perez@gmail.com* quedan como se teclean.
- **El corrector respeta lo que no es una errata.** Solo cambia lo que se acaba de teclear: ni lo pegado, ni lo que ya
  estaba en el campo. Una corrección deshecha con borrar **no vuelve en ese mensaje** (ni al poner otro signo ni al
  repetir la palabra); en el siguiente se corrige otra vez, porque borrar también se pulsa por accidente, y si lo que
  querías era arreglarla a mano sigue corrigiéndose. Con el chip entre comillas, que es a propósito, se respeta toda la
  sesión (y una palabra desconocida queda aprendida). Un nombre escrito con mayúscula a propósito
  a mitad de frase (*con Xola*, *en Tepito*) no se cambia por otra palabra. Tampoco se tocan los trozos de correos,
  webs, menciones y etiquetas (*juan@gmail.com*, *tienda.com.mx*, *#parati*), las unidades tras una cifra (*2 hr*,
  *16 mb*) ni las abreviaturas de chat (*av, esq, mtra, tb, bn, ps, tqm*). Las palabras con gemela con tilde (*papa* y
  *papá*, *seria* y *sería*) llevan chip para conservar lo escrito y, rechazadas en varios mensajes, quedan guardadas.
- **Buscar, Enviar, Ir, Siguiente y Listo** ya no cambian la última palabra por otra justo al ejecutar la acción: solo
  le ponen la tilde (y la mayúscula de un nombre si el campo es de frases; en un campo de usuario o de código, ni eso).
  En campos de nombre, de dirección postal y con autocompletado propio, igual: solo tildes.
- **Sugerencias desde la primera letra**, primero las que suelen seguir a la palabra anterior (*muchas g* → *gracias*,
  *buenos d* → *días*) y con la mayúscula de lo que llevas escrito. También hay palabra siguiente después de una coma.
  Con el campo vacío la cinta enseña sus iconos (emojis, portapapeles…) en vez de tres palabras fijas.
- **La página de signos vuelve sola a las letras** tras un signo y un espacio o Intro, y cuando la app vacía el campo
  al enviar el mensaje con su botón.
- **Toques más seguros.** El dedo que rueda unos milímetros al levantarse sigue en su tecla (6 dp de margen entre
  vecinas); Intro solo se ejecuta si el dedo bajó en ella (llegar desde el punto no envía el mensaje a medias); el
  pulgar que resbala sobre el espacio sigue escribiendo un espacio (el gesto de cursor arranca a los 24 dp). Con dos
  pulgares, mantener una tecla o Borrar ya no se pierde cuando el otro dedo se levanta, y el bloqueo de mayúsculas pide
  dos toques seguidos de verdad.
- **Mantener Intro abre los emojis** (lo recuerda una carita en la esquina de la tecla; no en contraseñas).
- **Deslizar para escribir también en la barra de direcciones** del navegador y en buscadores marcados «sin
  sugerencias», sin espacios ni mayúsculas de más en las direcciones. Al mantener `.com` el primer dominio es el del
  país del teléfono (en México, `.mx` y `.com.mx`).
- **Contraseñas**: fila de números siempre, aunque la fila superior elegida sea otra, y sin punto por doble espacio
  (tampoco en correos ni direcciones web).
- **Bandejas.** En la búsqueda de emojis, Intro es *Listo* y vuelve a las letras, y su teclado lleva la letra normal en
  las teclas si el principal la lleva (también el del asistente); los emojis se reparten en columnas según el ancho (16
  por fila en el Fold desplegado en vez de 8); el panel de edición tiene tecla de borrar; a una mano hay un botón para
  volver al teclado completo bajo la flecha de cambiar de lado.
- **Al actualizar desde la 2.7.** Los nombres que el teclado había aprendido solo, en minúsculas (*guadalajara, tiktok,
  lalo*), salen del diccionario personal para que reciban su mayúscula; todo lo demás aprendido se conserva.

**Revisada antes de publicar.** Cuatro revisores independientes, cada uno en una copia aislada del proyecto, buscaron
fallos reproduciéndolos con una prueba: frases correctas tecleadas tal cual para ver cuáles cambiaba el teclado, un
comparador automático del toque contra la 2.7 (más de 12 000 secuencias al azar con uno y dos dedos, en teléfono, tapa
del Flip y Fold), 29 000 operaciones de texto al azar, la lista de nombres leída entrada por entrada y la app pantalla
por pantalla. Salieron 23 hallazgos (dos graves: chips que dejaban de responder tras tocar dentro de una palabra, y una
errata que se quedaba sin corregir y se aprendía sola tras un borrado accidental); todos están corregidos y cada uno
tiene su prueba. La batería completa son 302 pruebas.

### Novedades de la 2.7.1
Una revisión independiente de los menús de la 2.7 (más de un millón de menús abiertos en 17 100 combinaciones de ancho,
idioma, fila superior, modo a una mano, teclado dividido y altura) encontró varios defectos, corregidos aquí:
- **El menú del 1 ya no escribe ⅕ por un temblor del dedo.** Tenía diez celdas en dos filas y, al no caber sobre la fila
  de números, caía sobre la propia tecla. Ahora un menú solo usa dos filas si caben sobre la tecla; si no, va en una
  fila de celdas más estrechas. El 1 se queda con ocho alternativas (¹ ₁ ½ ⅓ ¼ ⅕ ⅙ ⅛); ⅐ y ⅑ conservan su glifo.
- **El dedo nunca está quieto:** la celda resaltada no cambia hasta que el dedo se mueve 6 dp desde donde estaba al
  abrirse el menú. Soltar "sin mover" escribe siempre la alternativa principal, también cuando el menú queda encajado
  contra un borde (a una mano, pantallas estrechas, teclado dividido).
- **El menú del punto vuelve a ser el de siempre.** Añadirle el ‽ movía de sitio los demás signos (subir recto ya no daba
  el punto y coma) y, a una mano izquierda en pantallas estrechas, mantener el punto escribía ¿. El ‽ sale al mantener
  la tecla **?** de la página de signos.
- **La ç no la deshace el corrector:** *Barça* pasaba a *Bracca*, *força* a *forma* y *ça* a *a*. Lo escrito con cedilla
  se respeta siempre.
- **El ‽ cierra frase** como ? y !: corrige la palabra anterior, no deja el espacio del deslizado delante y pide mayúscula
  después. Y tras un superíndice, subíndice o fracción (*5 m²*, *3½*), el doble espacio pone su punto.

### Novedades de la 2.7
- **Números: superíndices, subíndices y fracciones al mantener.** Cada número de la fila de números ofrece su superíndice
  (el que se escribe al soltar sin mover: *m²*, *x³*), su subíndice (*H₂O*) y las fracciones que empiezan por él: el 1 da
  ½ ⅓ ¼ ⅕ ⅙ ⅐ ⅛ ⅑; el 2, ⅔ ⅖; el 3, ¾ ⅗ ⅜; el 4, ⅘; el 5, ⅚ ⅝; el 7, ⅞. Se dibujan con los numerales Aurebesh en pequeño,
  arriba o abajo, y las fracciones con una diagonal fina entre numerador y denominador.
- **Exclarrogativo ‽** al mantener la tecla **?** de la página de signos: es el **?** Aurebesh con las alitas del **!**
  detrás.
- **Ç al mantener la c** en español (con mayúsculas, Ç). No se insinúa en la tecla. Su glifo es la *c* con un cuadrado bajo
  sus barras cortas.
- Treinta y nueve glifos nuevos en total; hoja de diseño con las alternativas en `promo/out/previa_numeros.png` y capturas
  `screenshots/numeros_menu_1.png`, `gestos_menu_interrogacion.png` y `gestos_menu_c.png`.

### Novedades de la 2.6.1
- **Las tildes que pueden ser suyas se respetan.** La 2.6 quitaba la tilde a palabras que la lista no trae: *Jaén* pasaba a
  *Jane*, *leonés* a *leones*, *Díez* a *Diez*. Ahora solo se quita la tilde que no puede ser de la palabra según las reglas
  de acentuación (*dió* → *dio*, *exámen* → *examen*, *fuí* → *fui*); un apellido, un gentilicio o una palabra rara bien
  acentuada se deja como está.
- **Tus palabras guardadas, siempre tuyas:** una palabra del diccionario personal se completa, se corrige hacia ella y se
  desliza aunque su familia esté entre las que el teclado no propone; y si rechazas una corrección hacia una palabra que se
  parece a una del léxico Star Wars (*leia* → *leía*), el teclado puede aprenderla.
- Son los hallazgos de la segunda mitad de la revisión independiente del corrector, que terminó después de publicar la 2.6.

### Novedades de la 2.6
- **Diccionario español de 40 000 a 149 110 formas.** Conjugaciones completas de los verbos más usados (todos los tiempos y
  personas, con pronombres pegados: *dámelo*, *vámonos*, *platicarle*, *chécame*), plurales, femeninos, diminutivos,
  adverbios en *-mente* y español de México (*ahorita*, *chamba*, *órale*, *güey*, *alberca*, *depa*). En texto real
  (treebanks AnCora y GSD) el teclado conoce el 98,3 % de los verbos y el 97,4 % de los sustantivos que aparecen (antes
  86,6 % y 91,4 %), y las palabras bien escritas que cambiaba por otra bajan del 1,62 % al 0,39 % en verbos y del 0,99 %
  al 0,51 % en sustantivos. Las formas se validan con el diccionario ortográfico RLA-ES y se ordenan por su uso.
- **El corrector, más fino.** Las formas raras se reconocen y se completan, pero solo se corrige hacia las palabras
  frecuentes. Si a lo escrito solo le falta la tilde, se la pone (*comio* → *comió*, *platicabamos* → *platicábamos*),
  salvo que sea el desliz corriente de una palabra frecuente (*peto* → *pero*); una palabra escrita con su tilde ya no
  se toca (*publicó* no pasa a *público*) y las formas verbales sin tilde se respetan (*alcanzara*, *agendo*), con la otra
  como sugerencia. Salen de la lista 663 erratas que venían de los subtítulos y se daban por buenas (*hize*, *estubo*,
  *tambien*), se quita la tilde que sobra (*dió* → *dio*) y se separan las palabras juntas (*porfavor* → *por favor*,
  *aver* → *a ver*). En un banco de 567 erratas reales acierta 527 (antes 462), sin regresiones.
- **Probado de punta a punta.** Una revisión independiente tecleó frases en el propio servicio del teclado y encontró siete
  defectos que las pruebas del diccionario no veían, todos corregidos y con prueba: el contexto ya no cambia una corrección
  de tilde por otra palabra (*como asi* → *como así*, no *como si*), las palabras que tenías aprendidas siguen siendo
  destino de corrección, *Padme* y *Leia* se respetan con el léxico Star Wars, y las palabras juntas que la versión
  anterior había aprendido sola (*alomejor*) se separan al actualizar.
- **Deslizar para escribir** reconoce también las 40 000 formas nuevas más usadas (79 332 palabras en total).
- **Dígrafos del español: ll, rr, qu y gu.** Los ocho dígrafos del Aurebesh son los del inglés; en español casi solo servía
  *ch*. Cuatro glifos nuevos hechos con piezas de sus letras: la *ll* es la *l* con la pata dos veces, la *rr* la *r* con
  dos diagonales bajo un techo, y la *u* muda de *qu* y *gu* es un cuadrado dentro de la letra. La fila de dígrafos del
  teclado español pasa a diez teclas (*ch ll rr qu gu ng ae eo sh th*); al dibujar en Aurebesh, *gu* solo se funde ante
  *e* o *i* (en *agua* o *pingüino* va letra a letra). Opción **Dígrafos del español** en *Idiomas y teclas*, encendida de
  fábrica; apagada vuelven los ocho originales. Hoja de diseño con las alternativas: `promo/out/previa_digrafos_es.png`.
- **Léxico Star Wars sin la trilogía de secuelas.** Fuera 63 entradas de los episodios VII a IX (Rey, Finn, Poe Dameron,
  Kylo Ren, Jannah, BB, Jakku, Exegol, la Resistencia, la Primera Orden…). Quedan 626 de las películas I a VI, Rogue One,
  Solo, las series y los juegos.
- **Medido y dicho:** en un barrido de 132 743 erratas de las 3 000 palabras más frecuentes el corrector queda 158
  aciertos por debajo de la versión anterior (0,12 %): son sobre todo palabras válidas de la lista ampliada que ahora se
  respetan y lecturas con tilde más probables que la que el barrido supone. La carga del diccionario pasa de 55 a unos
  110 ms y su memoria de 4,3 a 10,6 MB (medido en escritorio; en el teléfono se carga en segundo plano). El APK pasa de
  1,55 a 2,03 MB. Fuentes, método y licencias en `tools/dict/FUENTES-diccionario-es.md`.

### Novedades de la 2.5.2
- **El acento correcto bajo el dedo.** Al mantener una letra, la celda que queda sobre el dedo (y la que se escribe al
  soltar) es su primer acento: la u da **ú**, no ù. Antes el menú ponía la primera celda sobre la tecla y, cerca del borde
  derecho, se desplazaba y bajo el dedo quedaba otra. Ahora el menú se ordena como en Samsung: la principal sobre el dedo,
  las demás a su derecha y, si no caben, a su izquierda en orden inverso; la cifra de la fila oculta sigue a un lado. Con
  "caracteres alternativos" activo, el símbolo de la esquina sigue siendo lo que se escribe al mantener. Captura
  `screenshots/gestos_menu_u.png`.
- **La celda resaltada se ve en todos los temas:** en Núcleo la burbuja y el acento eran el mismo azul noche y el resalte
  no se distinguía; ahora, si el acento no contrasta con la burbuja, la celda lleva una pastilla translúcida.

### Novedades de la 2.5.1
- **Pantalla externa del Z Flip:** One UI usa siempre el teclado Samsung en la tapa, sea cual sea el teclado elegido. La app
  lo dice en su estado cuando se abre ahí, en vez de dar Aurebesh por puesto, y lo documenta en Compatibilidad.

### Novedades de la 2.5
- **La app de ajustes se viste con el tema del teclado:** fondo, tarjetas, chips, interruptores, diálogos y barras del sistema
  toman los colores del tema efectivo, también con los automáticos según el modo oscuro; cambias de tema y la app se rehace al
  instante. Los contrastes se corrigen por tema (texto secundario 4,5:1, acentos e iconos 3:1), así que Datapad, Templo Sith o
  Contraste se leen igual de bien que Núcleo.
- **Santuario Jedi, claro y zen:** fondo de mármol cálido, teclas de arena y glifos de madera, sin sombras ni bordes; el verde
  salvia solo en intro y mayúsculas. Tres materiales del más claro al más oscuro y ningún color saturado.
- **Letras latinas en Aprendiendo, todo o nada:** cada letra enseña su pista entera hasta las 40 pulsaciones y luego ninguna.
  Antes se desvanecía poco a poco y una pista a medias, junto a las letras ya aprendidas, parecía un carácter suelto aunque los
  alternativos estuvieran apagados. El ajuste dice qué letras la conservan más tiempo (q, w, k, x, z, ñ) y el de caracteres
  alternativos aclara que las letras latinas de abajo a la derecha son otro ajuste, y junto a "Reiniciar progreso" se ve
  cuántas letras van aprendidas.
- **Templo Sith en la app:** la tarjeta se tiñe lo justo para separarse del fondo casi negro.
- **Revisión independiente del cambio, corregida:** un tema guardado que ya no existe (Pazaak, de la 2.3) o importado
  con un id desconocido cae al de fábrica en vez de dejar la app rehaciéndose sin fin; el cursor y las asas de los campos
  siguen la claridad de las tarjetas y no el modo del teléfono; los diálogos conservan su margen y sus botones dan 4,5:1;
  el texto sobre el acento también 4,5:1 (Santuario pasa a tinta oscura sobre salvia); el deslizador se distingue de su
  pista 3:1; las barras indeterminadas de importar y descargar modelos van tintadas; al rehacerse la pantalla ya no
  vuelve a abrir sola la página que pidió el engrane del teclado.
- Capturas en `screenshots/`: `app_tema_<tema>.png` (la app con cada uno de los ocho temas), `tema_santuario.png`,
  `barra_santuario.png`.

### Novedades de la 2.4.1
- **Santuario Jedi y Templo Sith inconfundibles:** mármol blanco sobre piedra de jade clara con canto dorado, tinta verde bosque y
  verde Jedi en intro, esquinas de 12 dp; y negro rojizo con teclas de obsidiana de canto rojo, tinta roja y rojo vivo en intro. Antes se parecían
  demasiado a Arena e Imperial, también en las tarjetas de los automáticos.
- **Automáticos:** el subtítulo pasa a "Se ajusta al tema del sistema" en los tres.
- **Modo a una mano:** los chips dicen Estándar, Izquierda y Derecha; antes dos de ellos se leían casi igual.

### Novedades de la 2.4
- **Temas:** Estelar pasa a llamarse **Núcleo** y Noche, **Borde Exterior**. Dos temas nuevos, **Santuario Jedi** (arenisca y
  marfil del Templo, tinta marrón, bronce) y **Templo Sith** (obsidiana, canto rojo oscuro, carmesí), y un tercer automático,
  **Templos**, que pone el Santuario de día y el Templo Sith de noche. El tema Pazaak se descarta.
- **Sables de luz** solo por color, sin nombres de personajes.
- **© y ®** con más aire entre la letra y el marco.
- **Vista previa fija:** el teclado de prueba va anclado abajo en todas las pantallas de ajustes, con un campo para escribir y un
  asa para plegarlo, así cada cambio se ve al momento sin volver atrás.
- **Pasada de UX:** cabeceras, filas, chips y tarjetas unificados al estilo One UI; iconos de categoría; tres automáticos en
  fila y ocho fijos en filas de cuatro; buscador que sigue abriendo la fila exacta.
- **Diccionario personal menos sensible:** una palabra desconocida entra solo tras escribirla en 2, 3 o 5 mensajes distintos (se
  elige en Escritura inteligente); nada de cifras, siglas, direcciones ni palabras que parezcan erratas de otras comunes, salvo
  que deshagas una corrección a propósito; los candidatos sin uso en 30 días se olvidan.
- **Pruebas:** 177 en total, con Lote24Test y LearningTest nuevas. Capturas en `screenshots/`: `ux_principal_desplegado.png`,
  `ux_estilo_desplegado.png`, `tema_santuario.png`, `tema_sith.png`.

### Novedades de la 2.3
- **Viñetas siempre devuelve una lista:** si el modelo repite el texto o lo deja en una línea, el teclado construye la lista a
  partir del original: la frase sin enumeración es el título y cada elemento separado por comas o por "y" va en su línea con
  guion. Nunca vuelve vacío.
- **Monedas sin solapes:** en los brazos diagonales (€, ¥) los dos palitos miden lo mismo, siguen el brazo y una comprobación
  automática los coloca en la posición más alta en la que no tocan otro trazo de la letra.
- **Pruebas:** 160 en total, con AiBulletsTest nueva.

### Novedades de la 2.2.2
- **Símbolos elegidos sobre las previas:** × son las dos T del + en espejo, desplazadas un tercio de barra y giradas 45°; ÷ es
  el * boca abajo con un punto debajo; £, € y ¥ llevan dos palitos finos horizontales que cruzan un solo trazo, como los del
  símbolo de créditos: la barra vertical de la l (algo por encima de la mitad), el brazo izquierdo de la e y el brazo derecho de
  la y, siempre con los dos palitos terminando en los mismos límites. El ° vuelve a ser el signo latino normal.

### Novedades de la 2.2.1
- **Símbolos según tu boceto:** × es el + Aurebesh dos veces en espejo, con un hueco de un trazo entre las barras y las astas
  unidas, girado 45°; ± es el + con la barra del − debajo; € y ¥ son la e y la y con dos barras en medio. ÷ y £ esperan tu
  elección entre las lecturas de la previa (`tools/glyph_compose.py`, banderas `DIVIDE_CHOICE` y `POUND_LETTER`).
- **Marcas de acento más cerca:** tilde, grave, diéresis, circunflejo y virgulilla quedan a un trazo de la letra; antes flotaban
  a más de tres.

### Novedades de la 2.2
- **Ajustes reorganizados al estilo One UI:** pantalla principal con idiomas, buscador, "Pruébalo" y una lista de categorías con
  su resumen (Idiomas y teclas, Estilo, Tamaño y distribución, Escritura inteligente, Deslizar, tocar y respuesta, Portapapeles,
  Inteligencia, Privacidad y datos, Ayuda y gestos); cada una abre su propia página y el buscador lleva a la fila exacta.
- **Ajuste de tamaño sin rebotes:** al arrastrar el tirador se ve una vista previa del borde y el porcentaje; el alto se aplica
  una sola vez al soltar. Antes cada cambio movía la ventana del teclado y el arrastre se medía contra una posición desfasada.
- **Dos automáticos:** República (Estelar de día, Noche de noche) e Imperio (Arena de día, Imperial de noche), destacados en un
  grupo propio que deja claro que siguen el modo oscuro del teléfono.
- **Fila superior a elegir:** números, los ocho dígrafos Aurebesh en su lugar, o nada; los números siguen a una pulsación larga.
- **Teclado numérico completo:** paréntesis, operadores y separador en los campos numéricos; + * # ( ) - / y pausa en teléfono;
  el PIN sigue siendo solo dígitos.
- **Pistas latinas siempre legibles:** siguen en la esquina inferior derecha, pero en números y dígrafos el glifo sube un poco
  para no taparlas.
- **Todo en Aurebesh** (antes "barra de traducción"): con la opción activa, también las sugerencias y la corrección se muestran
  en glifos.
- **Glifos nuevos:** la barra invertida y ± £ ¥ ° © ® ™ de la fuente original, ø, ≠ y ‰ compuestos a partir de o, = y %, y las
  vocales con acento grave, diéresis, circunflejo y tilde con marcas propias (la de la ñ, un 50 % más larga). La página 3/3 de
  acentos desaparece: los acentos viven en la pulsación larga de cada vocal, por idioma. × y ÷ esperan tu visto bueno a la previa.
- **Inteligencia:** Viñetas devuelve un título y un elemento por línea con "- "; Traducir responde solo con la traducción, limpia
  preámbulos y, si el modelo repite el original, reintenta una vez antes de avisar.
- **Sables:** bronce para Cal Kestis, Baylan Skoll y Shin Hati; amarillo para la Guardia del Templo y Rey; el rojo pasa a
  "Kyber corrompido". Reva lleva rojo de Inquisidor y Quinlan Vos verde, así que no cambian de color.
- **Pruebas:** 150 en total; Lote22Test cubre el ajuste sin rebote, la fila superior, el numérico, los glifos nuevos, Todo en
  Aurebesh y los temas automáticos. Capturas en `screenshots/`: `app_claro.png`, `ajustes_estilo.png`, `numerico_simbolos.png`,
  `numerico_telefono.png`, `todo_en_aurebesh.png`, `glifos_nuevos_teclado.png`, `tamano_ajuste_arrastrado.png`.

### Novedades de la 2.1
- **Teclas y márgenes como Samsung Keyboard**, medidos en un Galaxy Z Flip 7 y un Z Fold 7: margen lateral del 2,1 % (5 % en
  plegables desplegados), paso de columna de 40 dp con cara de 34 dp, filas de 64 dp con la cara 7,25 dp más corta por arriba y
  por abajo (49,5 dp), fila de números de 56 dp con teclas normales, y en pantallas anchas el aire entre teclas crece con ellas
  (caras casi cuadradas en el Fold). Las celdas de toque siguen siendo enteras: el aire también responde.
- **Pistas latinas abajo a la derecha** de la tecla, lejos de la alternativa de mantener, que sigue arriba a la derecha.
- **Caracteres alternativos**, como la opción homónima de Samsung: cada letra insinúa su símbolo arriba a la derecha (q +, w ×,
  a @, s #, k ¿, m ?) y lo escribe al mantenerla; los acentos siguen en el mismo menú. Se apaga en Diseño.
- **Glifos con la misma escala:** la i, la l y la m ya no salen más altas que la w cuando las teclas son estrechas o altas; todo el
  alfabeto comparte la escala, como una fuente.
- **Alternativas por idioma:** en español ya no aparecen ß ni ç al mantener la s o la c; en alemán la ß sigue en la s y las teclas
  ü, ö y ä muestran el glifo de su base con la letra completa debajo.
- **Apaisado arreglado:** el teclado se cortaba porque el contexto con el idioma de la app conservaba la configuración vertical
  tras girar; ahora se envuelve de nuevo en cada giro, la vista mide la pantalla real y nunca pasa del 56 % del alto. En
  teléfonos apaisados se usa el editor a pantalla completa, como Samsung.
- **PIN numérico** en lugar de contraseña en los campos de prueba de la app: enseña el teclado numérico y se trata como campo
  privado (sin vista previa, sin aprendizaje, sin inteligencia).
- **Pruebas:** GeometriaTest y AltCharsTest nuevas (Flip apaisado, métricas Samsung, pistas, glifos uniformes, alternativas,
  caracteres alternativos, umlauts, fila de números, aire en el Fold), 141 pruebas en total. Capturas en `screenshots/`:
  `geometria_samsung.png`, `caracteres_alternativos.png`, `pistas_abajo_derecha.png`, `qwertz_umlauts.png`,
  `tamano_flip_apaisado.png`, `aire_fold_dividido.png`.

### Novedades de la 2.0.1
- **Deslizar reconoce el léxico Star Wars:** con el diccionario Star Wars activo, trazar *coruscant*, *palpatine* o *kyber*
  escribe Coruscant, Palpatine y kyber (antes salían *croissant*, *perdonarme* y *klinger*). Las palabras de tu diccionario
  personal ya se reconocían; ahora las dos listas pasan por el mismo camino.
- **Deslizado más fiel a la forma:** la puntuación incluye la mayor desviación entre el trazo y la palabra, no solo la media,
  así una palabra frecuente ya no le gana a la que de verdad trazaste (*tenido* tapaba a un *teclado* perfecto). En la prueba de
  60 palabras corrientes con tres grados de desvío acierta 177 de 180 a la primera; los tres restantes son *perro* sin pausa en
  la doble erre, que sale como *pero* y ofrece *perro* en la barra.
- **Pruebas rápidas de deslizar** (`GlideQuickTest`): palabras corrientes y del léxico con ruido de sensor y reloj reales, estela en
  los seis colores en tema claro y oscuro, desvanecimiento medido en píxeles (cero rastro pasados 600 ms) y una variante con dedo
  tembloroso. Capturas en `screenshots/deslizar_*.png`.

### Novedades de la 2.0
- **Estela de sable de luz** al deslizar para escribir: curva continua con núcleo blanco, hoja de color y halo, que se desvanece
  por la cola; seis colores en Diseño: Azul (Anakin y Obi-Wan), Verde (Luke y Qui-Gon), Amarillo (Guardia del Templo), Bronce,
  Morado (Mace Windu) y Rojo (Sith).
- **Sugerencias con fondo:** una sola banda redondeada con separadores finos para todas las palabras, y solo la autocorrección
  pendiente lleva su propia pastilla de acento. Se eligió un único fondo, como Samsung Keyboard y Gboard, porque una pastilla por
  palabra añade ruido visual y reduce el área de toque; las celdas se reparten el ancho a partes iguales.
- **Cinta personalizable y "…":** el último icono abre una cuadrícula con todas las herramientas (emojis, portapapeles, una mano,
  edición de texto, traducir, dividir, barra de traducción, idioma, tamaño, ocultar, ajustes); con "Editar" eliges cuáles van en
  la cinta y en qué orden.
- **Panel de edición de texto** como el de Samsung: cruceta con repetición, Seleccionar, Seleccionar todo, Cortar, Copiar, Pegar,
  Deshacer, Rehacer, Inicio y Fin.
- **Portapapeles con elementos fijados:** mantén pulsado un elemento para fijarlo; los fijados van arriba, sobreviven a "Borrar
  todo" y al reinicio del teléfono (se guardan en el almacenamiento privado de la app).
- **Diccionario Star Wars** (activable en Escritura inteligente): más de 450 nombres de personajes, naves, planetas, especies y
  términos (Coruscant, Ahsoka, Venator, Palpatine, Holocrón, Kyber…) que se completan y se corrigen con sus mayúsculas
  ("curuscant" → "Coruscant", "palatino" → "Palpatine") en los tres idiomas; las palabras normales no cambian.
- **Diccionario personal:** añade tus propias palabras (nombres, apodos, términos de trabajo) y expórtalas o impórtalas como
  texto; además el teclado aprende solo una palabra nueva que escribes dos veces y una corrección que deshaces dos veces, y
  corrige hacia todas ellas. Todo queda en el teléfono.
- **Inteligencia más rápida en el teléfono:** la parte fija del prompt se evalúa una sola vez y se reutiliza (caché de prefijo),
  hasta seis hilos, progreso real mientras lee el texto con posibilidad de cancelar, errores con la acción que los resuelve,
  historial de hasta cinco resultados y tonos personalizados guardados. Nota honesta: Galaxy AI corre en el NPU con modelos y
  API privados de Samsung que un teclado de terceros no puede usar; aquí el motor es Java puro, así que para velocidad real la
  opción es un servidor propio.
- **Emojis con tono de piel** al mantener pulsado un emoji de manos o personas; se recuerda el último tono por emoji.
- **Letras latinas "Aprendiendo":** cada letra muestra su pista hasta unas 40 pulsaciones y luego desaparece; se puede
  reiniciar el progreso.
- **Accesibilidad:** nodos de accesibilidad por tecla, sugerencia e icono para TalkBack, exploración táctil, tema de alto
  contraste y controles de Ajustes con rol y estado.
- **Ajustes:** buscador de ajustes, Restablecer ajustes, Borrar datos personales, tarjeta "Datos en este teléfono" con tamaños
  y borrado, exportar e importar ajustes como JSON.
- **Pantalla de cubierta del Z Flip:** no es un fallo del teclado. One UI reserva la pantalla exterior para Samsung Keyboard y no
  permite teclados de terceros ahí (tampoco Gboard); no existe ninguna declaración en el manifiesto que lo habilite.

### Novedades de la 1.10
- **Toques que no escriben lo que no querías.** El menú de alternativas incluye la letra base, cabe en dos filas y se cancela al
  alejar el dedo; mantener `.` o `,` da toda la puntuación (`? ¿ ! ¡ : ; - " ' @`); soltar fuera del teclado no escribe; mantener
  Shift con un pulgar y teclear con el otro escribe en mayúsculas, y deslizar desde Shift a una letra la escribe en mayúscula.
- **Autocorrección honesta.** Las predicciones al inicio de frase van en mayúscula; tras corregir, la barra muestra la palabra
  original para recuperarla con un toque; el retroceso deshace la corrección sin aprender el error.
- **Deslizar sobre la barra espaciadora** mueve el cursor (con Shift, selecciona) o cambia de idioma como en One UI; se elige en
  Escritura inteligente. **Mantener borrar** acelera y, pasados dos segundos, borra palabras enteras.
- **El teclado se adapta al campo sin dejar el Aurebesh:** numérico 3×4 con glifos grandes en número, teléfono y PIN (con `+ * #`
  y pausa en teléfono, decimal y signo según el campo); `@` y `.com` en correo; `/` y `.com` en direcciones web.
- **Tamaño y posición como "Tamaño y transparencia" de Samsung:** alto continuo del 70 al 140 % con deslizador, margen inferior
  con botón ∨ para ocultar el teclado, modo de ajuste con tiradores desde el icono de tamaño en ?123, filas compactas en la tapa
  del Z Flip, tope de ancho de tecla en tabletas y DeX, ancho de las mitades del dividido; una mano con máximo de 400 dp y ajustes
  guardados aparte para la tapa y la pantalla interior de un Fold.
- **Escritura inteligente que aprende de ti:** atajos de texto (`tqm` → `te quiero mucho`) gestionados en Ajustes, palabras
  nuevas que repites se aprenden solas y el corrector también corrige hacia ellas, diccionario personal visible y editable,
  emojis para las palabras cotidianas (`hola` 👋, `jajaja` 😂) también tras el espacio.
- **Ajustes como One UI:** Pruébalo, Diseño, Tamaño y posición, Escritura inteligente, Tocar y respuesta, Portapapeles,
  Inteligencia y Ayuda y gestos (Plegables · Galaxy Z Fold solo en pantallas anchas); texto predictivo, sustitución automática y
  mayúsculas automáticas por separado; burbuja opcional; tema Automático que sigue el modo oscuro; retardo de pulsación larga,
  intensidad de vibración y volumen del clic; columna centrada en el Fold.
- **Panel ✦:** acción Traducir (español, inglés, alemán u otro idioma) y el modelo ya no se descarga al plegar o girar: un solo
  motor vive en el servicio y una generación en curso sigue en el panel nuevo.
- **Letras con acento a la vista:** mantener una vocal da todas sus variantes (á à â ä ã å æ, ó ò ô ö õ ø œ…), `c` da `ç`,
  `s` da `ß`, `y` da `ý ÿ`; además la página 3/3 de ?123 muestra todas las letras con acento como teclas, con el glifo de la
  letra base y la letra latina siempre visible. En el menú de alternativas las letras con acento ya se dibujan con su glifo.
- **Modelo más ligero para la IA:** SmolLM2 135M (145 MB, Apache-2.0), unas tres veces más rápido que Qwen2.5 0.5B, con
  español básico; y el motor usa hasta seis hilos en vez de cuatro. En un Z Flip 7 sigue siendo lento comparado con un
  servidor propio.
- **Bajo el capó:** vibración coherente en todas las bandejas, el teclado solo reacciona a las preferencias que le afectan,
  corrección sin bloquear el hilo principal, portapapeles y bigramas en archivos propios con escritura diferida.

### Novedades de la 1.9.2
- **Margen lateral en las teclas**, como en Samsung Keyboard: las teclas empiezan a un 3 % del ancho en teléfonos y a un 5 % en
  pantallas de 600 dp o más (Fold desplegado), nunca menos de 8 dp, en el teclado normal, a una mano y dividido; la cinta de
  herramientas (✦, sugerencias, emojis, portapapeles) sigue de borde a borde. Tocar dentro del margen pulsa la tecla del borde. En
  el dividido las mitades miden el 37,5 % del ancho y el hueco central el 15 %, como en Samsung.

### Novedades de la 1.9.1
- **Arreglado: "Este archivo no es un modelo GGUF admitido"** al usar un modelo descargado. El tokenizador compilaba sus expresiones
  regulares con una bandera de Java que Android no admite (`UNICODE_CHARACTER_CLASS`); funcionaba en las pruebas de escritorio y
  fallaba en el teléfono. Ahora las clases de espacios se escriben explícitamente y la prueba del tokenizador comprueba que no se
  use ninguna bandera ajena a Android. Si algo vuelve a fallar, el panel ✦ muestra el motivo concreto en vez del mensaje genérico.
- **Botón Probar** junto a cada modelo instalado: carga el modelo, escribe una frase y muestra tokens/s y el tiempo de carga (o el error).
- **Ajustes › Inteligencia más claro**: "Dónde se ejecuta la IA" con dos opciones explicadas (en este teléfono / tu propio servidor),
  el único paso necesario ("Toca Descargar junto a un modelo"), la recomendación para tu teléfono (familia Galaxy y RAM detectadas)
  y una guía de qué modelo elegir según el Galaxy.
- **Arriba de la app**: los tres idiomas (Español, English, Deutsch) como iconos que cambian a la vez el idioma de la app y del
  teclado, y el botón para activar o elegir el teclado con el estado debajo.
- **Ajustes con secciones colapsables**: Pruébalo, Apariencia, Escritura, Plegables, Inteligencia y Gestos son tarjetas que se
  abren y cierran (se recuerda cuáles), con un resumen de una línea de sus valores actuales (tema, tamaño, modelo listo…) y una
  fila "Ir a" arriba que abre la sección y la lleva a la vista; desde el engrane del teclado se abre directamente Inteligencia.
- **Sección Plegables**: el teclado dividido tiene su propio apartado con explicación (en un teléfono normal o un Z Flip no cambia
  nada) y la detección de la pantalla actual; sigue pudiendo desactivarse ("Nunca"), como en Samsung Keyboard.
- **Teclado dividido con la geometría de Samsung Keyboard** en el Fold desplegado: dos cajas de 5,5 teclas pegadas a los bordes,
  fila central corrida media tecla hacia el hueco, z-v bajo s-f y b-m bajo j-l, mayúsculas y borrar de 1,5 teclas en los bordes,
  `?123 , espacio | espacio . intro`.

---

## Qué hace

<table>
  <tr>
    <td width="33%" align="center"><img src="screenshots/barra_estelar.png" alt="Barra de herramientas"><br><b>Barra como la de Samsung</b><br>✦ inteligencia a la izquierda; 😊 emojis, 📋 portapapeles y modo a una mano a la derecha; ⚙ ajustes en ?123.</td>
    <td width="33%" align="center"><img src="screenshots/sugerencias_emoji.png" alt="Sugerencias con emoji"><br><b>Autocorrector con emojis</b><br>Corrige uno o dos errores, restaura tildes, completa palabras y sugiere el emoji de lo que escribes.</td>
    <td width="33%" align="center"><img src="screenshots/pegar_imagen.png" alt="Chip Pegar"><br><b>Chip "Pegar"</b><br>Lo que acabas de copiar (texto, imagen o captura) aparece listo para pegar y desaparece al escribir.</td>
  </tr>
  <tr>
    <td align="center"><img src="screenshots/emojis_busqueda.png" alt="Búsqueda de emojis"><br><b>Emojis con búsqueda</b><br>Grupos y subgrupos oficiales de Unicode, recientes y búsqueda tolerante a errores en español e inglés.</td>
    <td align="center"><img src="screenshots/portapapeles_estelar.png" alt="Portapapeles"><br><b>Portapapeles con imágenes</b><br>Historial de texto e imágenes; "solo el número", "solo el correo" o "solo el enlace" con un toque.</td>
    <td align="center"><img src="screenshots/ia_acciones.png" alt="Panel de inteligencia"><br><b>✦ Inteligencia</b><br>Ortografía, estilo con tonos, resumir, viñetas, tabla y redactor, con un modelo en tu teléfono o tu propio servidor.</td>
  </tr>
  <tr>
    <td align="center"><img src="screenshots/dividido_fold.png" alt="Teclado dividido"><br><b>Dividido para Galaxy Fold</b><br>Al desplegar, dos mitades con la misma geometría que Samsung Keyboard (filas escalonadas, dos espacios); se puede desactivar.</td>
    <td align="center"><img src="screenshots/simbolos_estelar.png" alt="Signos como Samsung"><br><b>?123 como Samsung Keyboard</b><br>Misma distribución de signos; la página 2/2 añade dígrafos Aurebesh, ¿ ¡ « », monedas y más símbolos; los acentos van en la pulsación larga de cada vocal, por idioma.</td>
    <td align="center"><img src="screenshots/tema_datapad.png" alt="Tema Datapad"><br><b>Ocho temas</b><br>Núcleo, Borde Exterior, Datapad, Imperial, Arena, Santuario Jedi, Templo Sith y Contraste, y tres automáticos que siguen el modo oscuro del teléfono.</td>
  </tr>
</table>

- **Deslizar para escribir**: traza la palabra sobre las letras (estela de sable del color elegido) y aparece con sus alternativas;
  retroceso justo después la borra entera. Decodificador propio al estilo SHARK2; en trayectorias sintéticas con desvío realista acierta
  a la primera el 98 % en español y el 97 % en inglés.
- **Predicción de la siguiente palabra** con tablas de bigramas de corpus abiertos y los pares que tú mismo escribes (aprendidos
  solo en el teléfono).
- **Tres idiomas de teclado**: español (ñ, ¿ ¡), inglés y alemán (QWERTZ con ü ö ä y ß en pulsación larga), cada uno con su
  diccionario y sus bigramas. El globo alterna entre los activos.
- **Idioma de la app y del teclado**: Español, English o Deutsch desde los iconos de arriba de la app; cambian los menús y la
  distribución del teclado a la vez (el globo sigue rotando entre los idiomas activados).
- **Modo a una mano** (con flecha para cambiar de lado), **sonido de tecla personalizado**, **tamaño del teclado** en cuatro
  niveles, letra latina opcional en las teclas para aprender el alfabeto, barra de traducción, punto con doble espacio.
- Burbuja al pulsar con el glifo grande y la letra latina; `¿` y `¡` tienen glifo propio (el de `?` y `!` girado 180°).

## ✦ Inteligencia

El panel ✦ (a la izquierda de la barra, donde salen las sugerencias) ofrece **Ortografía y gramática**, **Estilo de escritura**
(original corregido, formal, respetuoso, amigable o un tono que tú describes), **Resumir**, **Viñetas**, **Tabla** y **Redactor**
a partir de un prompt. El resultado se puede reemplazar, insertar, copiar o reintentar.

<p align="center">
  <img src="screenshots/ia_tonos_datapad.png" width="48%" alt="Tonos"> <img src="screenshots/ia_redactor_noche.png" width="48%" alt="Redactor">
</p>

- **Modelo en el teléfono.** Un motor de inferencia GGUF escrito en Java puro (sin librerías, sin NDK) ejecuta un modelo pequeño de
  pesos abiertos. Por defecto **Qwen2.5-0.5B-Instruct Q4_0 (≈352 MB)**; alternativas Qwen2.5-0.5B Q8_0 (≈531 MB), Qwen3-0.6B Q8_0
  (≈639 MB) y SmolLM2-360M-Instruct Q8_0 (≈386 MB, solo inglés). Todos con licencia Apache-2.0. El modelo se descarga de Hugging Face
  **solo cuando tocas Descargar** en Ajustes › Inteligencia, o se importa un archivo `.gguf` que ya tengas.
- **Servidor propio (opcional).** Si prefieres velocidad, indica un servidor compatible con la API de OpenAI (Ollama, LM Studio o
  llama.cpp en tu ordenador). Solo recibe el texto que eliges procesar.
- **Velocidad, con honestidad.** En un teléfono el modelo local genera unos pocos tokens por segundo: reescribir un párrafo puede
  tardar entre 20 y 60 segundos; el texto va apareciendo y se puede cancelar.
- **Qué modelo para qué Galaxy.** La app detecta la familia Galaxy y la RAM y recomienda un modelo; como guía: con 12 GB o más
  (Galaxy S26 Ultra, S26+, S26, S25 Ultra, S25+, S25, Z Fold 8/7/6, Z Flip 8/7/6) cualquiera de la lista, Q8_0 o Qwen3 0.6B si
  prefieres calidad; con 8 GB (S24, S23, A56, A55) Qwen2.5 0.5B Q4_0; con 6 GB o menos (A3x, A2x, A1x) Q4_0 va lento, SmolLM2 360M
  (solo inglés) o un servidor propio.
- **Botón Probar.** Junto a cada modelo instalado: carga el modelo, escribe una frase y muestra tokens/s y el tiempo de carga, o el
  motivo exacto del fallo.
- **Estado de verificación.** El motor se comprobó numéricamente en el entorno de desarrollo contra una implementación de referencia
  (numpy) y con los vocabularios reales de llama.cpp, incluidos los formatos Q4_0, Q8_0, Q4_K y Q6_K. En la 1.9 la primera prueba
  en un Galaxy real falló al cargar el modelo por una bandera de expresiones regulares que Android no admite; está corregido en la
  1.10 y la prueba del tokenizador lo vigila. Sigue sin haberse medido la velocidad con un modelo real en un teléfono: trátalo como
  experimental.
- Galaxy AI (el de Samsung Keyboard) es exclusivo de Samsung y no se puede integrar; sigue disponible en el menú de selección de texto
  de Android mientras usas este teclado.

## Frente a Samsung Keyboard

| Función | Samsung Keyboard | Teclado Aurebesh 2.0 |
|---|---|---|
| Galaxy AI / Inteligencia avanzada | Sí | Inteligencia local (modelo en el teléfono) o servidor propio |
| Deslizar para escribir | Sí | Sí, con estela y alternativas |
| Emojis | Sí | Sí, con búsqueda y sugerencias en la barra |
| Portapapeles con historial | Sí | Sí, texto e imágenes, "solo el número/correo/enlace" |
| Capturas de pantalla sugeridas | Sí | Sí (permiso de fotos opcional) |
| Modo a una mano | Sí | Sí |
| Teclado dividido (Fold) | Sí | Sí |
| Teclado flotante | Sí | No |
| Dictado por voz | Sí | No |
| Alfabeto Aurebesh | No | Sí |

## Privacidad

- **Sin recopilación de datos.** No hay analítica, ni registros, ni cuentas.
- **Internet** solo para dos cosas que tú inicias: descargar un modelo de inteligencia o hablar con tu propio servidor. A ese servidor
  se envía únicamente la selección o el texto del campo que decides procesar (hasta 8000 caracteres) y la app lo avisa la primera vez.
- **Permiso de fotos (opcional)**, solo si activas "Sugerir capturas": lee únicamente la carpeta *Screenshots* y copia la captura
  reciente a la carpeta privada de la app.
- **Lo que se guarda, siempre en el teléfono y borrable desde Ajustes:** el historial del portapapeles (hasta 20 elementos),
  las palabras que conservas (hasta 500), los pares de palabras aprendidos (hasta 2000), los modelos que descargas y el sonido
  personalizado. La copia de seguridad de Android está desactivada para esta app.
- No corrige ni aprende en contraseñas, correos, URL ni campos marcados sin sugerencias.

## Autocorrección y predicción

Los teléfonos Samsung suelen venir sin corrector ortográfico del sistema para teclados de terceros, así que el teclado lleva el suyo:

- Diccionarios (`app/src/main/res/raw/words_es.txt`, `words_en.txt`, `words_de.txt`) generados por `tools/build_dictionaries.py`:
  40 000 palabras en inglés y alemán a partir de las listas de frecuencia de FrequencyWords (MIT), y 149 110 formas en
  español (`tools/build_dict_es.py`): un núcleo de 39 337 palabras frecuentes, hacia las que se corrige, y las formas
  validadas con el diccionario ortográfico RLA-ES, que se reconocen y se completan.
- Palabra desconocida → mejor candidato a **una o dos ediciones**, con el coste de cada error: cambiar una letra por una vecina en el
  teclado o por otra de sonido parecido (s/z, c/s, b/v…) cuesta poco, una sustitución arbitraria mucho; "fuersa" → "fuerza",
  "nesecito" → "necesito". **Restauración de tildes** ("mas" → "más", "cancion" → "canción"); las parejas ambiguas (esta/está) se respetan.
- **Completado**, también difuso ("qier" → "quiero"); en inglés "i" → "I" y contracciones ("dont" → "don't").
- **Contexto y siguiente palabra** con tablas de bigramas (`bigrams_es.txt`, `bigrams_en.txt`, `bigrams_de.txt`) construidas por
  `tools/build_bigrams.py` a partir de corpus abiertos: Common Voice (CC0 y extractos de Wikipedia CC BY-SA), Universal Dependencies,
  Europarl, SQuAD-es, Brown y webtext. Los pares que tú escribes se aprenden en el teléfono y tienen prioridad.
- La corrección se aplica al teclear espacio o puntuación; **retroceso la deshace** y el chip entre comillas conserva lo escrito
  (y lo aprende). Las sugerencias se calculan en segundo plano.

## Estructura
```
app/src/main/java/com/aurebesh/teclado/
  AurebeshIME.java           servicio de teclado: integra todo lo demás
  AurebeshKeyboardView.java  vista: distribuciones (es/en/de, ?123 1/3, 2/3 y 3/3 (acentos), dividido, una mano), barra, deslizar, dibujo, toque
  SwipeDecoder.java          decodificador de trazos (índice por primera/última letra, forma y posición)
  Dictionary.java            diccionarios y autocorrección (ediciones, tildes, completado, palabras aprendidas)
  Bigrams.java               siguiente palabra y contexto (tablas + pares aprendidos)
  EmojiSuggest.java          emoji sugerido por palabra (palabras clave de CLDR)
  EmojiTray.java             panel de emojis por grupos y subgrupos, recientes y búsqueda
  KeyboardTray.java          bandeja del portapapeles (texto, imágenes, chips de número/correo/enlace)
  ClipHistory.java           historial del portapapeles y extracción de teléfono/correo/enlace
  ClipProvider.java          ContentProvider que entrega las imágenes copiadas a la app destino
  ScreenshotWatcher.java     capturas de pantalla recientes (permiso de fotos opcional)
  ScreenshotSettingsRow.java fila de ajustes que pide el permiso
  AiTray.java                panel ✦ Inteligencia (acciones, tonos, redactor, resultado)
  AiRunner.java              construye los prompts y ejecuta en el modelo local o en el servidor
  AiModels.java              modelos: presets, descarga, importación, selección
  AiRemote.java              cliente de servidores compatibles con OpenAI (streaming)
  AiSettingsCard.java        tarjeta de ajustes de inteligencia
  llm/                       motor GGUF en Java puro: Gguf, Quant, Model, Tokenizer, ChatTemplate, Sampler, Workers, LlmEngine
  KeySound.java              clic de tecla: el del sistema o un audio elegido
  AppLocale.java             idioma de la app (sistema, es, en, de)
  Themes.java, ThemeSwatchView.java   temas y su muestra
  Glyphs.java, GlyphData.java         glifos Aurebesh (generados por tools/build_font_set.py)
  AurebeshTextView.java      texto renderizado en Aurebesh
  DeviceInfo.java            detección de Samsung / One UI
  MainActivity.java, Prefs.java        pantalla de ajustes y preferencias
app/src/main/res/raw/        words_*.txt, bigrams_*.txt, emoji.txt, emoji_names.txt
app/src/main/res/            strings (es/en/de), colores, tema, icono, method.xml (tres subtipos)
screenshot-test/             pruebas Robolectric: ScreenshotTest, SwipeTest, PredictionTest
tools/build_dictionaries.py  diccionarios desde FrequencyWords (el español, con tools/build_dict_es.py y RLA-ES)
tools/build_bigrams.py       tablas de bigramas desde los corpus abiertos
tools/build_emoji.py         emoji.txt y emoji_names.txt desde Unicode y CLDR
tools/build_font_set.py      glifos desde la fuente Aurebesh de SilvinoR
tools/llm/                   verificación del motor: modelos aleatorios + referencia numpy, tokenizador, kernels, benchmark
tools/dict/, tools/emoji/    licencias y procedencia de las listas y los emojis
promo/make_promo.py          imágenes promocionales a partir de las capturas reales (salida en promo/out/)
docs/index.html              página del proyecto (GitHub Pages)
releases/                    APK publicado
```

## Compilar
**Android Studio**: abre la carpeta (Gradle) y ejecuta.

**Sin Android Studio (Ubuntu/Debian)**:
```bash
sudo apt install aapt aapt2 apksigner zipalign dalvik-exchange android-sdk-platform-23 openjdk-17-jdk
SDK_JAR=/ruta/a/android-28-o-superior.jar ./build.sh
```
`RES_JAR` (recursos, por defecto el `android.jar` 23 de Ubuntu) y `SDK_JAR` (compilación Java, necesita API 28 o superior) se
pueden sobrescribir; `KEYSTORE_PASS`, `VERSION_CODE` y `VERSION_NAME` también. El script genera un keystore propio la primera vez:
guárdalo para poder actualizar la app instalada. Todo es Java 8 sin librerías externas (se compila con `javac` y `dx`), minSdk 26.

Para regenerar los datos: `python3 tools/build_dictionaries.py`, `python3 tools/build_bigrams.py` y
`python3 tools/build_emoji.py` (ver la cabecera de cada script). Para verificar el motor de inteligencia:
`tools/llm/run_tests.sh` (necesita Python con `gguf`, `numpy` y `regex`).

## Idiomas
El teclado declara tres subtipos: **español**, **inglés** y **alemán**. Con más de uno activo aparece el globo, que alterna entre
ellos sin salir del teclado, y la barra espaciadora muestra el idioma actual. En español hay tecla ñ y mantener `,` da `¿`; en
inglés la fila tiene nueve teclas y mantener `,` da `!`; en alemán la distribución es QWERTZ con ü ö ä, ß en pulsación larga de la s
y mantener `,` da `;`. La autocorrección, la predicción y el deslizado usan el diccionario del idioma activo. Los menús están en
español, inglés y alemán; siguen el idioma del teléfono o el que elijas en Ajustes.

## Fuente
Los glifos salen de la fuente **Aurebesh de SilvinoR** (`font/base-silvinor-Aurebesh.ttf`, SIL Open Font License 1.1,
`font/OFL-silvinor.md`): letras, numerales, puntuación, signos y los ocho dígrafos como ligaduras (los cuatro del español, *ll rr qu gu*, van en el conjunto estilístico `ss01`). A ese conjunto se añaden la ñ con
cuadrado y las vocales con tilde. `tools/build_font_set.py` genera a partir de ello `GlyphData.java` (vectores con avance y margen de
cada glifo, que es lo que dibuja el teclado) y **`font/AurekTeclado.ttf`**, una fuente OpenType instalable con las mismas ligaduras,
también bajo OFL (con nombre propio, como exige la licencia por el nombre reservado "Aurebesh").

## Español: ñ y tildes
El Aurebesh canónico no tiene ñ ni acentos, y tampoco usa diacríticos: amplía el alfabeto con letras compuestas a partir de sus
propias piezas (barras, chevrones, cuadrados). Siguiendo ese criterio, la **ñ es *nern* con un cuadrado sobre el vértice** (el
cuadrado del dos puntos y de *shen*) y las vocales con tilde llevan una **barra corta a 45°** (el trazo de *senth* y *resh*), al
grosor de la fuente. Son diseño propio, no canon; otros diacríticos (ü, ö, ä, ç…) se muestran con el glifo base. El texto enviado
siempre lleva los caracteres correctos.

## Temas
| Tema | Construcción |
|---|---|
| Núcleo | acero mate, teclas blancas con sombra, tinta azul noche como único acento |
| Borde Exterior | oscuro neutro, cian apagado solo en Enter y mayúsculas |
| Datapad | fondo casi negro, teclas solo trazadas, glifos azul luminoso con halo, esquinas de 3 dp |
| Imperial | grafito, glifos blancos, esquinas duras, un solo rojo apagado |
| Arena | tonos de arena, teclas hueso muy redondeadas, naranja de atardecer |
| Santuario Jedi | claro y sereno: fondo de mármol, teclas de arena, glifos de madera, sin sombras, verde salvia solo en Enter |
| Templo Sith | negro rojizo, obsidiana con canto rojo, tinta roja con halo tenue, rojo vivo en Enter |
| Contraste | accesibilidad: negro, blanco y amarillo, bordes de 2 dp |

Automáticos (siguen el modo oscuro del teléfono): República (Núcleo / Borde Exterior), Imperio (Arena / Imperial) y Templos
(Santuario Jedi / Templo Sith).

Añadir un tema es añadir una línea en `Themes.java`; el selector, la copia del teclado, las bandejas y las capturas lo recogen solos.

## Probar en un teléfono
Con el Samsung conectado por USB (depuración USB activada) y `adb` en el ordenador:
```bash
tools/device.sh install   # instala o actualiza el APK
tools/device.sh enable    # activa el teclado y lo deja como actual
tools/device.sh field     # abre un campo de texto real
tools/device.sh shot      # captura -> screenshots/device/captura.png
```
Desde una sesión de trabajo en la nube, el teléfono se alcanza con el control remoto del ordenador al que está conectado
(Mac o Linux) sobre esta carpeta; en una sesión local basta con `adb`.

Sin teléfono a mano, `tools/testlab.sh` ejecuta la app en Galaxy reales de **Firebase Test Lab** (cuota gratuita diaria) y deja
capturas y vídeo en la consola de Firebase. Necesita `FIREBASE_PROJECT` y una clave de cuenta de servicio
(`GOOGLE_APPLICATION_CREDENTIALS` o `GOOGLE_APPLICATION_CREDENTIALS_JSON`).

## Probar (capturas reales sin emulador)
```bash
./build.sh                      # deja los recursos compilados en build/
cd screenshot-test && mvn test  # capturas en ../screenshots/
```
Diecisiete clases de prueba con Robolectric y gráficos nativos (126 pruebas). Las tres históricas:

- **ScreenshotTest** renderiza un teclado, una pantalla `?123` (y la 2/2), una barra y una burbuja por tema, la barra de sugerencias
  con emoji, el chip "Pegar", el modo a una mano, el teclado dividido (también a ancho de Fold), la bandeja del portapapeles con
  texto, chips e imagen, el panel de emojis y su búsqueda, los estados del panel ✦ Inteligencia, la app en claro, noche, inglés y en
  un dispositivo no probado, y el icono. Además comprueba que teclear "hola" produce "hola", que el diccionario corrige "holq" → "hola",
  "cancion" → "canción", "fuersa" → "fuerza", "nesecito" → "necesito" y "teh" → "the", que completa "qier" → "quiero", que respeta
  las palabras aprendidas, que la búsqueda de emojis encuentra "corazon", "mexico", "pizza" y "laugh" y que la extracción saca el
  teléfono, el correo y el enlace de un texto.
- **SwipeTest** genera trayectorias sintéticas por los centros de las teclas, con ruido, para las 200 palabras más frecuentes y exige
  al menos 80 % de acierto a la primera y 92 % entre las tres primeras (con desvío realista obtiene 98,5 % / 99,5 % en español y 97 % / 100 % en inglés; con trazos
  perfectos, 99 % / 100 % en ambos).
- **PredictionTest** comprueba la siguiente palabra ("muchas" → "gracias", "thank" → "you"), los pares aprendidos y el contexto.

Las demás cubren gestos, tamaño y posición, lógica del IME, escritura inteligente, ajustes, bandejas, traducción y velocidad de la
IA, estela de sable, accesibilidad, léxico Star Wars y las pruebas rápidas de deslizar (`GlideQuickTest`: palabras corrientes y del
léxico con ruido y reloj reales, estela en seis colores, desvanecimiento y dedo tembloroso).

Después, `python3 promo/make_promo.py` compone las imágenes promocionales. Necesita acceso a Maven Central; `androidx.test:monitor` y
`espresso-idling-resource` deben estar en el repositorio local de Maven (vienen del Maven de Google o se compilan desde
`github.com/android/android-test`).

## Créditos y licencias
- **Fuente Aurebesh** © 2022 SilvinoR, [github.com/silvinor/font-aurebesh](https://github.com/silvinor/font-aurebesh),
  SIL Open Font License 1.1 (`font/OFL-silvinor.md`). La fuente derivada **Aurek Teclado** (`font/AurekTeclado.ttf`) se distribuye
  también bajo OFL.
- **Listas de palabras** de [FrequencyWords](https://github.com/hermitdave/FrequencyWords) © 2016 Hermit Dave, licencia MIT
  (`tools/dict/LICENSE-FrequencyWords.md`), construidas sobre los subtítulos de OpenSubtitles (corpus OPUS).
- **Validación del diccionario español** con [RLA-ES](https://github.com/sbosio/rla-es) 2.9 (Recursos Lingüísticos Abiertos del
  Español, Santiago Bosio y colaboradores), triple licencia GPL 3+ / LGPL 3+ / MPL 1.1+. La lista `words_es.txt` deriva en
  parte de él y se distribuye bajo MPL 1.1 (`tools/dict/LICENSE-RLA-ES.md`); sus fuentes y el generador están en este
  repositorio.
- **Tablas de predicción (bigramas)**, distribuidas bajo **CC BY-SA 4.0**: contienen frases de Mozilla Common Voice (CC0 y extractos
  de Wikipedia CC BY-SA 3.0), treebanks de Universal Dependencies (CC BY-SA 4.0 / CC BY 4.0), Europarl (vía NLTK), SQuAD-es (MIT) y
  Google Books Ngram (CC BY 3.0) vía symspellpy y orgtre. Detalle y atribuciones en `tools/dict/FUENTES-bigramas.md`.
- **Emojis**: datos de Unicode (`emoji-test.txt`) y anotaciones CLDR, Unicode License v3 (`tools/emoji/`).
- **Modelos de inteligencia** (descargados por el usuario, no incluidos en el APK): Qwen2.5 y Qwen3 (Alibaba, Apache-2.0),
  SmolLM2 (Hugging Face, Apache-2.0). Formato GGUF de ggml.
- *Star Wars* y *Aurebesh* son marcas de Lucasfilm Ltd. / Disney. Este es un proyecto de aficionado, sin afiliación ni respaldo de
  Lucasfilm, Disney, Samsung, Alibaba ni Hugging Face.

## Limitaciones conocidas
- El modelo de inteligencia local es lento (unos pocos tokens por segundo); la carga en un Galaxy real se arregló en la 1.10 y la
  velocidad real está por medir (el botón Probar de Ajustes la muestra).
- Sin teclado flotante; sin dictado por voz; Galaxy AI es exclusivo de Samsung Keyboard.
- Sin soporte de TalkBack en el teclado (la vista es un `Canvas` sin nodos de accesibilidad).
- La precisión del deslizado se midió con trayectorias sintéticas; en el teléfono puede requerir ajuste de constantes.
- `targetSdk 34`: subir a 35 exige probar el modo *edge-to-edge* en un dispositivo.
- El proyecto Gradle no se ha compilado en Android Studio desde este entorno (solo `build.sh`).
