#!/usr/bin/env python3
"""Sintetiza los efectos de sonido del juego de cartas: app/src/main/res/raw/juego_*.wav.

Nada esta grabado, bajado ni copiado: cada efecto sale de senos, ruido filtrado y envolventes calculados aqui, con
la biblioteca estandar de Python (wave, math, random con semilla fija). Ejecutarlo dos veces da los mismos bytes.

Sobrios a proposito: un solo timbre (una nota grave y redonda, de entrada lenta y pocos armonicos), un golpe sordo
de fieltro y nunca melodias: como mucho dos notas a la vez que entran y se van. Flojos, sin nada agudo ni aspero,
para que no cansen en una sesion larga.

  carta            una carta del mazo llega a la mesa: un golpe de fieltro
  mano             una carta de mano jugada: el golpe y una nota corta
  plantarse        una nota grave que se asienta
  veinte           clavar 20: una quinta abierta con una nota fina encima
  pasado           pasarse de 20: el golpe y una nota muy grave
  ronda_ganada     una quinta abierta
  ronda_perdida    una nota grave, oscurecida
  empate           una nota media, sola
  partida_ganada   la quinta abierta y, despues, su octava
  partida_perdida  una nota grave que se apaga despacio
  toque            un golpe minimo para los botones
  compra           el golpe y una nota fina
  no               no se puede: dos golpes sordos

Formato: WAV PCM de 16 bits, mono, 22050 Hz. Cada efecto empieza y acaba en cero (ataque de 3 a 5 ms y un fundido
final) para que no chasquee, su pico no pasa de -9 dBFS y ninguno dura mas de 0,8 s; todos juntos, menos de 220 KB.
Las notas graves llevan algunos armonicos: el altavoz de un telefono casi no da nada por debajo de 300 Hz. Las de
perder (pasarse, la ronda y la partida perdidas) son las mas graves y llevan mas que las demas: por el altavoz lo
que se oye de ellas son esos armonicos, y con menos quedaban por debajo del toque de un boton.

Como estos efectos no se pueden oir al generarlos, el guion los MIDE: duracion, pico, RMS, que empiezan y acaban
en silencio, que no saturan, que su centroide espectral cae en el rango que le toca a cada uno, que las notas suben
o bajan como deben (el tono que domina en cada tramo) y que ninguno suena mucho mas fuerte o mas flojo que los
demas (una sonoridad aproximada: curva A y un modelo de altavoz pequeno). Si alguna medida se sale, lo dice y
termina con error.

Uso:
  python3 tools/build_sonidos_juego.py               genera los WAV en app/src/main/res/raw y los mide
  python3 tools/build_sonidos_juego.py --salida DIR  los genera en otra carpeta (para comparar bytes)
  python3 tools/build_sonidos_juego.py --comprobar   no genera nada: mide los WAV que ya hay
  ... --callado                                      sin la tabla (solo errores)
"""

import math
import os
import random
import struct
import sys
import wave

SR = 22050                    # muestras por segundo
SEMILLA = 20                  # la del ruido; cada efecto usa SEMILLA * 1000 + su numero
PICO_MAX_DB = -9.0            # ningun efecto pasa de aqui
DURACION_MAX = 0.8            # segundos
TOTAL_MAX = 220 * 1000        # bytes, todos los WAV juntos
RAIZ = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SALIDA = os.path.join(RAIZ, "app", "src", "main", "res", "raw")

PI2 = 2.0 * math.pi


def silencio(segundos):
    return [0.0] * int(round(segundos * SR))


def rampa(i, n):
    """Subida suave de 0 a 1 en n muestras (medio coseno)."""
    if i >= n:
        return 1.0
    return 0.5 - 0.5 * math.cos(math.pi * i / n)


def mezclar(destino, trozo, en_segundos=0.0, ganancia=1.0):
    k = int(round(en_segundos * SR))
    if k + len(trozo) > len(destino):
        destino.extend([0.0] * (k + len(trozo) - len(destino)))
    for i, v in enumerate(trozo):
        destino[k + i] += v * ganancia
    return destino


def normalizar(x):
    """Deja el trozo con pico 1 (para mezclar ingredientes de naturaleza distinta en proporciones conocidas)."""
    m = max(abs(v) for v in x) or 1.0
    return [v / m for v in x]


def timbre(f, segundos, tau=0.24, brillo=0.30, entra_ms=20.0, sale_ms=90.0):
    """
    La nota del juego: tres voces apenas desafinadas (da cuerpo, no temblor), pocos armonicos que se apagan antes
    que la fundamental, una entrada lenta (sin golpe) y una salida larga. Grave y redonda.
    """
    n = int(round(segundos * SR))
    out = [0.0] * n
    parciales = ((1, 1.00), (2, 0.40 * brillo), (3, 0.20 * brillo), (4, 0.09 * brillo), (5, 0.045 * brillo), (6, 0.02 * brillo))
    for cents, fase in ((-6.0, 0.0), (0.0, 1.3), (5.0, 2.1)):
        w = PI2 * f * 2.0 ** (cents / 1200.0) / SR
        for i in range(n):
            t = i / float(SR)
            fase += w
            v = 0.0
            for k, a in parciales:
                v += a * math.sin(k * fase) * math.exp(-t * (k ** 0.6) / tau)
            out[i] += v / 3.0
    na, ns = int(entra_ms * SR / 1000.0), int(sale_ms * SR / 1000.0)
    for i in range(n):
        out[i] *= rampa(i, na) * rampa(n - 1 - i, ns)
    return out


def golpe(rng, modos, grave, aire, segundos):
    """
    Un golpe sordo, como de fieltro: unos modos que suenan milesimas (frecuencia, fuerza, cuanto duran), el cuerpo
    grave que cae de tono (de, a, cuanto dura, fuerza) y, si se pide, un soplo de aire (desde, hasta, cuanto dura, fuerza).
    """
    n = int(round(segundos * SR))
    out = [0.0] * n
    for f, a, d in modos:
        fase = rng.random() * PI2
        w = PI2 * f / SR
        for i in range(n):
            out[i] += a * math.sin(fase + w * i) * math.exp(-(i / float(SR)) / d)
    if aire:
        lo, hi, d, a = aire
        ka, kb = 1.0 - math.exp(-PI2 * hi / SR), 1.0 - math.exp(-PI2 * lo / SR)
        y = z = 0.0
        for i in range(n):
            x = rng.random() * 2.0 - 1.0
            y += ka * (x - y)
            z += kb * (y - z)
            out[i] += a * (y - z) * math.exp(-(i / float(SR)) / d) * 2.2
    f0, f1, d, a = grave
    fase = 0.0
    for i in range(n):
        t = i / float(SR)
        fase += PI2 * (f1 + (f0 - f1) * math.exp(-t / 0.018)) / SR
        out[i] += a * math.sin(fase) * math.exp(-t / d)
    na = int(0.0025 * SR)
    for i in range(min(na, n)):
        out[i] *= rampa(i, na)
    nf = int(0.010 * SR)
    for i in range(nf):
        out[n - 1 - i] *= rampa(i, nf)
    return out


def sala(x, rt60, mezcla, cola):
    """Una sala pequena alrededor del sonido (cuatro peines con el agudo apagado y dos pasatodo): le da sitio."""
    x = x + [0.0] * int(cola * SR)
    n = len(x)
    pre = int(0.007 * SR)
    humedo = [0.0] * n
    for ms in (25.31, 26.94, 28.96, 30.75):
        d = int(ms * SR / 1000.0)
        g = 10.0 ** (-3.0 * (ms / 1000.0) / rt60)
        buf = [0.0] * d
        pos = 0
        filtro = 0.0
        for i in range(n):
            ent = x[i - pre] if i >= pre else 0.0
            sal = buf[pos]
            filtro = sal * 0.70 + filtro * 0.30
            buf[pos] = ent + filtro * g
            pos = (pos + 1) % d
            humedo[i] += sal * 0.25
    for ms in (5.10, 1.68):
        d = int(ms * SR / 1000.0)
        buf = [0.0] * d
        pos = 0
        for i in range(n):
            b = buf[pos]
            sal = -humedo[i] * 0.5 + b
            buf[pos] = humedo[i] + b * 0.5
            humedo[i] = sal
            pos = (pos + 1) % d
    return [x[i] + mezcla * humedo[i] for i in range(n)]


def acabar(x, pico_db, fundido_ms=8.0):
    """Fundido final hasta cero, primera y ultima muestra en cero y el pico pedido; devuelve enteros de 16 bits."""
    n = len(x)
    nf = min(n // 2, int(round(fundido_ms * SR / 1000.0)))
    for i in range(nf):
        x[n - 1 - i] *= rampa(i, nf)
    x[0] = 0.0
    x[n - 1] = 0.0
    m = max(abs(v) for v in x)
    g = (10.0 ** (pico_db / 20.0)) / m
    return [int(round(v * g * 32767.0)) for v in x]


# ---------------------------------------------------------------------------------------------- los trece efectos
#
# Sobrios: un solo timbre (la nota de `timbre`), un golpe sordo de fieltro, y nunca melodias: como mucho dos notas a
# la vez, una quinta, que entran y se van. Graves, flojos y con un poco de sala. Lo que mas se repite en una
# partida (la carta, el boton) es lo mas discreto de todo.

FIELTRO = ((420.0, 0.45, 0.014), (640.0, 0.18, 0.009))


def toc(rng, fuerza=1.0, grave=(230.0, 165.0, 0.038, 1.0)):
    return [v * fuerza for v in normalizar(golpe(rng, FIELTRO, grave, (250.0, 1100.0, 0.005, 0.16), 0.080))]


def nota(f, segundos, tau=0.24, brillo=0.30, entra=20.0, sale=90.0):
    return normalizar(timbre(f, segundos, tau, brillo, entra, sale))


def s_carta(rng):
    # Una carta del mazo llega a la mesa: un golpe de fieltro y nada mas
    x = silencio(0.080)
    mezclar(x, toc(rng))
    return acabar(x, -15.0, 8.0)


def s_mano(rng):
    # Juegas una carta de mano: el golpe y una nota corta
    x = silencio(0.210)
    mezclar(x, toc(rng, 0.9))
    mezclar(x, nota(329.6, 0.150, 0.16, 0.25, entra=14.0), 0.045, 0.50)
    return acabar(sala(x, 0.30, 0.10, 0.01), -16.0, 14.0)


def s_plantarse(rng):
    # Plantarse: una nota grave que se asienta
    x = silencio(0.340)
    mezclar(x, toc(rng, 0.8))
    mezclar(x, nota(196.0, 0.300, 0.22, 0.45), 0.020, 0.90)
    return acabar(sala(x, 0.32, 0.10, 0.02), -14.0, 20.0)


def s_veinte(rng):
    # Clavar 20: una quinta abierta con una nota fina encima
    x = silencio(0.400)
    mezclar(x, nota(293.7, 0.380, 0.26, 0.28, entra=24.0, sale=120.0), 0.000, 1.00)
    mezclar(x, nota(440.0, 0.380, 0.26, 0.28, entra=24.0, sale=120.0), 0.000, 0.80)
    mezclar(x, nota(587.3, 0.300, 0.20, 0.20, entra=30.0), 0.060, 0.35)
    return acabar(sala(x, 0.36, 0.12, 0.02), -16.0, 30.0)


def s_pasado(rng):
    # Pasarse: el golpe y una nota muy grave, con mas armonicos que la de plantarse, que es menos grave: asi por el
    # altavoz de un telefono las dos se oyen igual
    x = silencio(0.360)
    mezclar(x, toc(rng, 0.7, (200.0, 140.0, 0.050, 1.0)))
    mezclar(x, nota(174.6, 0.330, 0.24, 1.00), 0.010, 1.00)
    return acabar(sala(x, 0.32, 0.10, 0.02), -14.0, 24.0)


def s_ronda_ganada(rng):
    # Ronda ganada: una quinta abierta
    x = silencio(0.400)
    mezclar(x, nota(220.0, 0.390, 0.28, 0.28, entra=24.0, sale=120.0), 0.000, 1.00)
    mezclar(x, nota(329.6, 0.390, 0.28, 0.28, entra=24.0, sale=120.0), 0.000, 0.85)
    return acabar(sala(x, 0.36, 0.12, 0.02), -16.0, 30.0)


def s_ronda_perdida(rng):
    # Ronda perdida: una nota grave, con otra muy cerca que la oscurece. Mas armonicos que la quinta de la ronda
    # ganada, que es mas aguda: asi por el altavoz de un telefono las dos se oyen igual
    x = silencio(0.440)
    mezclar(x, nota(174.6, 0.420, 0.30, 1.20), 0.000, 1.00)
    mezclar(x, nota(207.7, 0.380, 0.26, 0.35), 0.000, 0.30)
    return acabar(sala(x, 0.34, 0.10, 0.02), -14.5, 30.0)


def s_empate(rng):
    # Empate: una nota media, sola
    x = silencio(0.300)
    mezclar(x, nota(261.6, 0.290, 0.22, 0.35))
    return acabar(sala(x, 0.30, 0.10, 0.02), -16.0, 24.0)


def s_partida_ganada(rng):
    # Partida ganada: la quinta abierta y, despues, su octava
    x = silencio(0.700)
    mezclar(x, nota(220.0, 0.690, 0.42, 0.28, entra=24.0, sale=200.0), 0.000, 1.00)
    mezclar(x, nota(329.6, 0.690, 0.42, 0.28, entra=24.0, sale=200.0), 0.000, 0.85)
    mezclar(x, nota(440.0, 0.480, 0.34, 0.25, entra=40.0, sale=200.0), 0.200, 0.60)
    return acabar(sala(x, 0.40, 0.12, 0.01), -16.0, 40.0)


def s_partida_perdida(rng):
    # Partida perdida: una nota grave que se apaga despacio. Es la mas grave de todas (147 Hz) y la que mas armonicos
    # lleva: por el altavoz no debe oirse menos que la ronda perdida
    x = silencio(0.780)
    mezclar(x, nota(146.8, 0.770, 0.42, 1.80, sale=240.0), 0.000, 1.00)
    mezclar(x, nota(174.6, 0.700, 0.36, 0.40, entra=40.0, sale=240.0), 0.000, 0.35)
    return acabar(x, -14.0, 50.0)


def s_toque(rng):
    # Un boton: un golpe minimo
    x = silencio(0.030)
    mezclar(x, normalizar(golpe(rng, ((640.0, 1.0, 0.005),), (360.0, 300.0, 0.008, 0.7), None, 0.030)))
    entra = int(0.005 * SR)                      # entra en 5 ms: un boton no debe chascar
    for i in range(entra):
        x[i] *= rampa(i, entra)
    return acabar(x, -19.5, 6.0)


def s_compra(rng):
    # Comprar: el golpe y una nota fina
    x = silencio(0.300)
    mezclar(x, toc(rng, 0.55))
    mezclar(x, nota(659.3, 0.270, 0.16, 0.22, entra=10.0), 0.035, 0.90)
    return acabar(sala(x, 0.34, 0.12, 0.01), -19.0, 20.0)      # la nota mas aguda de todas: la mas floja


def s_no(rng):
    # No se puede: dos golpes sordos
    x = silencio(0.190)
    mezclar(x, toc(rng, 1.0, (200.0, 150.0, 0.040, 1.0)), 0.000)
    mezclar(x, toc(rng, 0.8, (180.0, 135.0, 0.040, 1.0)), 0.100)
    return acabar(x, -15.0, 10.0)


# De cada efecto: nombre, funcion, duracion en s (min, max), centroide espectral esperado en Hz (min, max), los
# tramos de sus notas en s (inicio, fin) y el sentido en que debe moverse el tono de un tramo al siguiente
# (+1 sube, -1 baja, 0 no se mira: aqui no hay melodias).
EFECTOS = (
    ("carta", s_carta, (0.05, 0.10), (150, 900), ((0.0, 0.08),), 0),
    ("mano", s_mano, (0.15, 0.25), (150, 900), ((0.0, 0.21),), 0),
    ("plantarse", s_plantarse, (0.28, 0.40), (120, 700), ((0.0, 0.34),), 0),
    ("veinte", s_veinte, (0.34, 0.46), (200, 900), ((0.0, 0.40),), 0),
    ("pasado", s_pasado, (0.30, 0.42), (120, 700), ((0.0, 0.36),), 0),
    ("ronda_ganada", s_ronda_ganada, (0.34, 0.46), (150, 800), ((0.0, 0.40),), 0),
    ("ronda_perdida", s_ronda_perdida, (0.38, 0.50), (120, 700), ((0.0, 0.44),), 0),
    ("empate", s_empate, (0.26, 0.36), (150, 800), ((0.0, 0.30),), 0),
    ("partida_ganada", s_partida_ganada, (0.62, 0.76), (150, 900), ((0.0, 0.20), (0.25, 0.70)), 0),
    ("partida_perdida", s_partida_perdida, (0.70, 0.80), (100, 600), ((0.0, 0.78),), 0),
    ("toque", s_toque, (0.020, 0.035), (250, 1400), ((0.0, 0.03),), 0),
    ("compra", s_compra, (0.26, 0.36), (300, 1300), ((0.0, 0.30),), 0),
    ("no", s_no, (0.15, 0.22), (120, 800), ((0.0, 0.19),), 0),
)
# Sonoridad aproximada (ver `sonoridad`): entre que valores debe caer cada efecto para que ninguno tape a los demas
# ni se pierda. Este juego de efectos es flojo y grave a proposito (no debe cansar en una sesion larga). Lo mas
# discreto son los golpes (la carta, el boton, el "no se puede"): el suelo queda 3 dB por debajo del toque de un
# boton (-41 dB) y el techo, 2 dB por encima de la compra, que es lo que mas se oye. Las notas de perder, las mas
# graves, llegaron a quedar por el altavoz a -45 y -47 dB, por debajo de ese suelo: por eso llevan mas armonicos.
SONORIDAD = (-44.0, -28.0)


def nombre_archivo(nombre):
    return "juego_" + nombre + ".wav"


def escribir(ruta, muestras):
    with wave.open(ruta, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(struct.pack("<%dh" % len(muestras), *muestras))


def generar(carpeta):
    os.makedirs(carpeta, exist_ok=True)
    for numero, efecto in enumerate(EFECTOS):
        rng = random.Random(SEMILLA * 1000 + numero)
        escribir(os.path.join(carpeta, nombre_archivo(efecto[0])), efecto[1](rng))


# ---------------------------------------------------------------------------------------------- medidas

def fft(re, im):
    """FFT de base 2 en el sitio (las listas miden una potencia de dos)."""
    n = len(re)
    j = 0
    for i in range(1, n):
        bit = n >> 1
        while j & bit:
            j ^= bit
            bit >>= 1
        j |= bit
        if i < j:
            re[i], re[j] = re[j], re[i]
            im[i], im[j] = im[j], im[i]
    largo = 2
    while largo <= n:
        ang = -2.0 * math.pi / largo
        wr, wi = math.cos(ang), math.sin(ang)
        medio = largo >> 1
        for i in range(0, n, largo):
            cr, ci = 1.0, 0.0
            for k in range(i, i + medio):
                ur, ui = re[k], im[k]
                vr = re[k + medio] * cr - im[k + medio] * ci
                vi = re[k + medio] * ci + im[k + medio] * cr
                re[k], im[k] = ur + vr, ui + vi
                re[k + medio], im[k + medio] = ur - vr, ui - vi
                cr, ci = cr * wr - ci * wi, cr * wi + ci * wr
        largo <<= 1


def centroide(muestras, sr):
    """Centroide espectral aproximado: la frecuencia media, pesada con la magnitud del espectro."""
    n = 1
    while n < len(muestras):
        n <<= 1
    re = [float(v) for v in muestras] + [0.0] * (n - len(muestras))
    im = [0.0] * n
    fft(re, im)
    suma = peso = 0.0
    for k in range(1, n // 2):
        m = math.hypot(re[k], im[k])
        suma += m * k * sr / n
        peso += m
    return suma / peso if peso > 0 else 0.0


def peso_a(f):
    """La curva A (lo que pesa cada frecuencia para el oido a volumen moderado), en amplitud; 1 a 1 kHz."""
    if f <= 0.0:
        return 0.0
    f2 = f * f
    ra = (12194.0 ** 2 * f2 * f2) / ((f2 + 20.6 ** 2) * math.sqrt((f2 + 107.7 ** 2) * (f2 + 737.9 ** 2)) * (f2 + 12194.0 ** 2))
    return ra * 1.2589


def altavoz(f, corte=500.0):
    """Un altavoz de telefono, a ojo: pierde 12 dB por octava por debajo de `corte` Hz."""
    r = (f / corte) ** 2
    return r / math.sqrt(1.0 + r * r)


def sonoridad(muestras, sr, ventana_ms=50.0):
    """
    Sonoridad aproximada, en dB respecto al fondo de escala: el RMS de los 50 ms mas fuertes de la senal pasada por
    la curva A y por el modelo de altavoz pequeno. Sirve para comparar unos efectos con otros, no como medida absoluta.
    La ventana es siempre de 50 ms: un efecto mas corto (el toque de un boton, 30 ms) se mide con silencio detras,
    no con una ventana a su medida, que lo haria parecer mas fuerte de lo que se oye.
    """
    n = 1
    while n < len(muestras):
        n <<= 1
    re = [float(v) for v in muestras] + [0.0] * (n - len(muestras))
    im = [0.0] * n
    fft(re, im)
    for k in range(n):
        f = (k if k <= n // 2 else n - k) * sr / float(n)
        g = peso_a(f) * altavoz(f)
        re[k] *= g
        im[k] = -im[k] * g                       # conjugado: otra FFT y ya es la inversa (sin dividir por n)
    fft(re, im)
    y = [v / n for v in re[:len(muestras)]]
    w = int(sr * ventana_ms / 1000.0)
    y = y + [0.0] * (w - len(y))
    suma = sum(v * v for v in y[:w])
    mejor = suma
    for i in range(w, len(y)):
        suma += y[i] * y[i] - y[i - w] * y[i - w]
        if suma > mejor:
            mejor = suma
    return db(math.sqrt(mejor / w) / 32768.0)


def tono(muestras, sr, t0, t1):
    """La frecuencia que mas suena en ese tramo (el pico del espectro, con ventana de Hann)."""
    trozo = muestras[int(t0 * sr):min(len(muestras), int(t1 * sr))]
    m = len(trozo)
    n = 4096
    while n < m:
        n <<= 1
    re = [trozo[i] * (0.5 - 0.5 * math.cos(2.0 * math.pi * i / (m - 1))) for i in range(m)] + [0.0] * (n - m)
    im = [0.0] * n
    fft(re, im)
    mejor, donde = 0.0, 1
    for k in range(1, n // 2):
        e = re[k] * re[k] + im[k] * im[k]
        if e > mejor:
            mejor, donde = e, k
    return donde * sr / float(n)


def db(v):
    return 20.0 * math.log10(v) if v > 0 else -120.0


def medir(ruta, duracion, rango, tramos, sentido):
    """Las medidas de un WAV y la lista de lo que no cumple."""
    fallos = []
    with wave.open(ruta, "rb") as w:
        canales, ancho, sr, n = w.getnchannels(), w.getsampwidth(), w.getframerate(), w.getnframes()
        crudo = w.readframes(n)
    if canales != 1 or ancho != 2 or sr not in (22050, 44100):
        fallos.append("formato %d canales, %d bits, %d Hz" % (canales, ancho * 8, sr))
        return None, fallos
    x = list(struct.unpack("<%dh" % n, crudo))
    segundos = n / float(sr)
    pico = max(abs(v) for v in x)
    rms = math.sqrt(sum(v * v for v in x) / float(n))
    ms1, ms2 = int(sr * 0.001), int(sr * 0.002)
    inicio = max(abs(v) for v in x[:ms1]) / float(pico)          # el primer milisegundo, respecto al pico
    final = max(abs(v) for v in x[-ms2:]) / float(pico)          # los dos ultimos
    cen = centroide(x, sr)
    tonos = [tono(x, sr, a, b) for a, b in tramos]
    son = sonoridad(x, sr)
    m = {"s": segundos, "bytes": os.path.getsize(ruta), "pico": db(pico / 32768.0), "rms": db(rms / 32768.0),
         "inicio": inicio, "final": final, "centroide": cen, "tonos": tonos, "sonoridad": son}
    if not (duracion[0] <= segundos <= duracion[1]) or segundos > DURACION_MAX:
        fallos.append("duracion %.3f s fuera de %.3f-%.3f" % (segundos, duracion[0], duracion[1]))
    if m["pico"] > PICO_MAX_DB:
        fallos.append("pico %.2f dBFS por encima de %.1f" % (m["pico"], PICO_MAX_DB))
    if m["pico"] < -20.0:
        fallos.append("pico %.2f dBFS: demasiado flojo" % m["pico"])
    if pico >= 32767:
        fallos.append("satura")
    if not (-36.0 <= m["rms"] <= -14.0):
        fallos.append("RMS %.2f dBFS fuera de -36..-14" % m["rms"])
    if x[0] != 0 or inicio > 0.35:
        fallos.append("no empieza en silencio (primera muestra %d, primer ms al %.0f %% del pico)" % (x[0], inicio * 100))
    if x[-1] != 0 or final > 0.05:
        fallos.append("no acaba en silencio (ultima muestra %d, ultimos 2 ms al %.1f %% del pico)" % (x[-1], final * 100))
    if not (rango[0] <= cen <= rango[1]):
        fallos.append("centroide %.0f Hz fuera de %d-%d" % (cen, rango[0], rango[1]))
    for i in range(1, len(tonos)):
        if sentido > 0 and not tonos[i] > tonos[i - 1] * 1.05:
            fallos.append("la nota %d (%.0f Hz) deberia subir respecto a la anterior (%.0f Hz)" % (i + 1, tonos[i], tonos[i - 1]))
        if sentido < 0 and not tonos[i] < tonos[i - 1] / 1.05:
            fallos.append("la nota %d (%.0f Hz) deberia bajar respecto a la anterior (%.0f Hz)" % (i + 1, tonos[i], tonos[i - 1]))
    if not (SONORIDAD[0] <= son <= SONORIDAD[1]):
        fallos.append("sonoridad %.1f dB fuera de %.0f..%.0f" % (son, SONORIDAD[0], SONORIDAD[1]))
    return m, fallos


def comprobar(carpeta, callado):
    total = 0
    mal = []
    if not callado:
        print("| efecto | duracion | bytes | pico | RMS | sonoridad | centroide (rango) | tono de cada nota | 1er ms / pico | ultimos 2 ms / pico |")
        print("|---|---|---|---|---|---|---|---|---|---|")
    for nombre, _, duracion, rango, tramos, sentido in EFECTOS:
        ruta = os.path.join(carpeta, nombre_archivo(nombre))
        if not os.path.isfile(ruta):
            mal.append(nombre + ": falta " + ruta)
            continue
        m, fallos = medir(ruta, duracion, rango, tramos, sentido)
        for f in fallos:
            mal.append(nombre + ": " + f)
        if m is None:
            continue
        total += m["bytes"]
        if not callado:
            flecha = " > " if sentido == 0 else (" \u2197 " if sentido > 0 else " \u2198 ")
            print("| %s | %d ms | %d | %.1f dBFS | %.1f dBFS | %.1f dB | %d Hz (%d-%d) | %s Hz | %.0f %% | %.1f %% |" % (
                nombre, round(m["s"] * 1000), m["bytes"], m["pico"], m["rms"], m["sonoridad"], round(m["centroide"]), rango[0],
                rango[1], flecha.join("%d" % round(t) for t in m["tonos"]), m["inicio"] * 100, m["final"] * 100))
    if total > TOTAL_MAX:
        mal.append("todos juntos pesan %d bytes: mas de %d" % (total, TOTAL_MAX))
    if not callado:
        print("")
        print("Total: %d bytes en %d archivos (tope %d)." % (total, len(EFECTOS), TOTAL_MAX))
    for linea in mal:
        print("## MAL " + linea)
    return not mal


def main(args):
    carpeta = SALIDA
    solo_comprobar = "--comprobar" in args
    callado = "--callado" in args
    if "--salida" in args:
        carpeta = args[args.index("--salida") + 1]
    if not solo_comprobar:
        generar(carpeta)
    return 0 if comprobar(carpeta, callado) else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
