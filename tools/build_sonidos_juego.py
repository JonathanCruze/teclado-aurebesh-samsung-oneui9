#!/usr/bin/env python3
"""Sintetiza los efectos de sonido del juego de cartas: app/src/main/res/raw/juego_*.wav.

Nada esta grabado, bajado ni copiado: cada efecto sale de senos, ruido filtrado y envolventes calculados aqui, con
la biblioteca estandar de Python (wave, math, random con semilla fija). Ejecutarlo dos veces da los mismos bytes.

El aire es el de la ciencia ficcion de sintetizador: pitidos y chirridos que suben o bajan de tono, zumbidos de
consola y motores que se apagan. Cortos y discretos. Nada de musica.

  carta            una carta del mazo entra en su ranura: chasquido, golpe sordo y un pitido minimo
  mano             una carta de mano jugada: dos chirridos que suben
  plantarse        un mecanismo que baja y encaja
  veinte           clavar 20: tres silbidos que suben, el ultimo trinando
  pasado           pasarse de 20: un lamento que cae temblando
  ronda_ganada     dos silbidos que suben
  ronda_perdida    dos tonos roncos que bajan
  empate           dos pitidos iguales
  partida_ganada   una frase de chirridos que sube y acaba en un silbido largo
  partida_perdida  una maquina que se apaga
  toque            un pitido de consola minimo para los botones
  compra           cuatro pitidos metalicos muy seguidos que suben
  no               no se puede: dos zumbidos graves

Formato: WAV PCM de 16 bits, mono, 22050 Hz. Cada efecto empieza y acaba en cero (ataque de 3 a 5 ms y un fundido
final) para que no chasquee, su pico no pasa de -9 dBFS y ninguno dura mas de 0,8 s; todos juntos, menos de 200 KB.
Los sonidos graves llevan algunos armonicos: el altavoz de un telefono casi no da nada por debajo de 300 Hz.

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
TOTAL_MAX = 200 * 1000        # bytes, todos los WAV juntos
RAIZ = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SALIDA = os.path.join(RAIZ, "app", "src", "main", "res", "raw")

# Parciales de una nota de cristal (los de una barra libre, como una campanilla): razon con la fundamental,
# amplitud y cuanto dura respecto a la fundamental. Los agudos se apagan antes: asi suena a golpe sobre vidrio.
CRISTAL = ((1.0, 1.00, 1.00), (1.0047, 0.30, 1.00), (2.756, 0.40, 0.55), (5.404, 0.18, 0.35), (8.933, 0.06, 0.22))
# La misma nota "apagada": sobre todo la fundamental, con unos armonicos suaves para que se oiga en un altavoz pequeno.
APAGADA = ((1.0, 1.00, 1.00), (2.0, 0.36, 0.65), (3.0, 0.16, 0.45), (4.0, 0.06, 0.30), (2.756, 0.08, 0.40))
# Una nota de cristal mas redonda (menos brillo): para la derrota y el empate.
SUAVE = ((1.0, 1.00, 1.00), (1.0047, 0.22, 1.00), (2.0, 0.10, 0.60), (2.756, 0.20, 0.50), (5.404, 0.05, 0.30))


def silencio(segundos):
    return [0.0] * int(round(segundos * SR))


def rampa(i, n):
    """Subida suave de 0 a 1 en n muestras (medio coseno)."""
    if i >= n:
        return 1.0
    return 0.5 - 0.5 * math.cos(math.pi * i / n)


def cola(x, ms=6.0):
    """Fundido corto al final de un ingrediente: nada se corta en seco en mitad de un efecto (seria un chasquido)."""
    n = len(x)
    nf = min(n // 2, int(round(ms * SR / 1000.0)))
    for i in range(nf):
        x[n - 1 - i] *= rampa(i, nf)
    return x


def nota(f, segundos, tau, parciales, ataque_ms=3.0):
    """Una nota percutida: suma de parciales que se apagan solos, con un ataque corto."""
    n = int(round(segundos * SR))
    na = max(1, int(round(ataque_ms * SR / 1000.0)))
    out = [0.0] * n
    for razon, amp, dura in parciales:
        fp = f * razon
        if fp > 0.42 * SR:                       # nada cerca del limite de Nyquist
            continue
        w = 2.0 * math.pi * fp / SR
        k = 1.0 / (tau * dura * SR)
        for i in range(n):
            out[i] += amp * math.sin(w * i) * math.exp(-k * i)
    for i in range(min(na, n)):
        out[i] *= rampa(i, na)
    return cola(out)


def barrido(f0, f1, segundos, tau, armonicos, ataque_ms=4.0):
    """Un tono que se desliza de f0 a f1 (en proporcion constante) mientras se apaga, con sus armonicos."""
    n = int(round(segundos * SR))
    na = max(1, int(round(ataque_ms * SR / 1000.0)))
    out = [0.0] * n
    fase = 0.0
    razon = f1 / f0
    for i in range(n):
        f = f0 * razon ** (i / float(n))
        fase += 2.0 * math.pi * f / SR
        v = 0.0
        for orden, amp in armonicos:
            if f * orden < 0.42 * SR:
                v += amp * math.sin(orden * fase)
        out[i] = v * math.exp(-i / (tau * SR)) * rampa(i, na)
    return cola(out)


def ruido(rng, segundos, tau, corte, ataque_ms=3.0, grave=120.0):
    """Un soplo de ruido sordo: blanco, pasado tres veces por un paso bajo en `corte` Hz y sin lo de debajo de `grave`."""
    n = int(round(segundos * SR))
    na = max(1, int(round(ataque_ms * SR / 1000.0)))
    a = 1.0 - math.exp(-2.0 * math.pi * corte / SR)
    b = 1.0 - math.exp(-2.0 * math.pi * grave / SR)
    y1 = y2 = y3 = lento = 0.0
    out = [0.0] * n
    for i in range(n):
        x = rng.random() * 2.0 - 1.0
        y1 += a * (x - y1)
        y2 += a * (y1 - y2)
        y3 += a * (y2 - y3)
        lento += b * (y3 - lento)                # lo mas grave (y la continua), que se resta
        out[i] = (y3 - lento) * math.exp(-i / (tau * SR)) * rampa(i, na)
    return cola(out)


def mezclar(destino, trozo, en_segundos=0.0, ganancia=1.0):
    k = int(round(en_segundos * SR))
    for i, v in enumerate(trozo):
        if k + i >= len(destino):
            break
        destino[k + i] += v * ganancia
    return destino


def normalizar(x):
    """Deja el trozo con pico 1 (para mezclar ingredientes de naturaleza distinta en proporciones conocidas)."""
    m = max(abs(v) for v in x) or 1.0
    return [v / m for v in x]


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
# El aire es el de la ciencia ficcion de sintetizador: pitidos y chirridos que suben o bajan de tono (el "habla"
# de una maquina), zumbidos de consola y motores que se apagan. Todo sale de osciladores que se deslizan.

def oscilador(fase, forma, f):
    """Una muestra de esa forma de onda, sin armonicos por encima de lo que el formato puede dar."""
    if forma == "seno":
        return math.sin(fase)
    tope = int(0.42 * SR / max(f, 1.0))
    v = 0.0
    if forma == "cuadrada":                      # armonicos impares, 1/k: hueca, de consola
        for k in range(1, tope + 1, 2):
            v += math.sin(k * fase) / k
        return v * 1.05
    if forma == "triangulo":                     # impares, 1/k^2 con signo alterno: redonda, con algo de cuerpo
        signo = 1.0
        for k in range(1, tope + 1, 2):
            v += signo * math.sin(k * fase) / (k * k)
            signo = -signo
        return v * 1.2
    for k in range(1, tope + 1):                 # sierra: todos, 1/k: aspera, de motor
        v += math.sin(k * fase) / k
    return v * 0.6


def pio(f0, f1, segundos, forma="seno", vib_hz=0.0, vib=0.0, tau=0.0, ataque_ms=3.0, fm=0.0, fm_razon=2.0, temblor=None):
    """
    Un pitido que se desliza de f0 a f1 (en proporcion constante). Puede vibrar (`vib_hz` veces por segundo, con
    esa anchura relativa), apagarse solo (`tau` s), llevar una segunda voz que lo vuelve metalico (`fm`: cuanto;
    `fm_razon`: a que distancia) y temblar de volumen (`temblor`: (veces por segundo al empezar, al acabar, hondura)).
    """
    n = int(round(segundos * SR))
    na = max(1, int(round(ataque_ms * SR / 1000.0)))
    out = [0.0] * n
    fase = fase_t = 0.0
    razon = f1 / f0
    for i in range(n):
        t = i / float(SR)
        f = f0 * razon ** (i / float(n))
        if vib:
            f *= 1.0 + vib * math.sin(2.0 * math.pi * vib_hz * t)
        fase += 2.0 * math.pi * f / SR
        fa = fase + (fm * math.sin(fm_razon * fase) if fm else 0.0)
        v = oscilador(fa, forma, f)
        if tau:
            v *= math.exp(-i / (tau * SR))
        if temblor:
            hz = temblor[0] + (temblor[1] - temblor[0]) * (i / float(n))
            fase_t += 2.0 * math.pi * hz / SR
            v *= 1.0 - temblor[2] * (0.5 + 0.5 * math.sin(fase_t))
        out[i] = v * rampa(i, na)
    return cola(out, 8.0)


def eco(x, segundos, ganancia):
    """Una sola repeticion mas floja: da sitio, como si sonara dentro de algo."""
    k = int(round(segundos * SR))
    for i in range(len(x) - 1, k - 1, -1):
        x[i] += x[i - k] * ganancia
    return x


def s_carta(rng):
    # Una carta entra en su ranura: un chasquido de aire, un golpe sordo y un pitido minimo de "leida"
    x = silencio(0.085)
    mezclar(x, normalizar(ruido(rng, 0.030, 0.008, 3200.0, 3.0, 700.0)), 0.000, 0.70)
    mezclar(x, normalizar(pio(240.0, 125.0, 0.066, "triangulo", tau=0.020)), 0.004, 1.00)
    mezclar(x, normalizar(pio(1500.0, 2100.0, 0.022)), 0.056, 0.32)
    return acabar(x, -9.5, 6.0)


def s_mano(rng):
    # Juegas una carta: dos chirridos que suben, el segundo con un trino
    x = silencio(0.200)
    mezclar(x, normalizar(pio(780.0, 1650.0, 0.075, fm=0.5)), 0.000, 0.85)
    mezclar(x, normalizar(pio(1350.0, 2300.0, 0.100, vib_hz=38.0, vib=0.03)), 0.095, 1.00)
    return acabar(x, -15.0)


def s_plantarse(rng):
    # Plantarse: un mecanismo que baja y encaja (zumbido que cae y un golpe al final)
    x = silencio(0.320)
    mezclar(x, normalizar(pio(560.0, 250.0, 0.200, "triangulo", fm=1.1, fm_razon=0.5, temblor=(34.0, 22.0, 0.35))), 0.000, 0.90)
    mezclar(x, normalizar(pio(170.0, 95.0, 0.090, "triangulo", tau=0.028)), 0.205, 1.00)
    mezclar(x, normalizar(ruido(rng, 0.045, 0.012, 1800.0, 3.0, 300.0)), 0.205, 0.45)
    return acabar(x, -9.5)


def s_veinte(rng):
    # Clavar 20: tres silbidos que suben, el ultimo se queda trinando
    x = silencio(0.380)
    mezclar(x, normalizar(pio(900.0, 1500.0, 0.060)), 0.000, 0.80)
    mezclar(x, normalizar(pio(1200.0, 2000.0, 0.060)), 0.085, 0.90)
    mezclar(x, normalizar(pio(1600.0, 2500.0, 0.200, vib_hz=30.0, vib=0.04, tau=0.110)), 0.170, 1.00)
    return acabar(eco(x, 0.070, 0.16), -14.5, 10.0)


def s_pasado(rng):
    # Pasarse: un lamento que cae temblando, con un zumbido por debajo
    x = silencio(0.360)
    mezclar(x, normalizar(pio(950.0, 260.0, 0.345, vib_hz=13.0, vib=0.06)), 0.000, 1.00)
    mezclar(x, normalizar(pio(475.0, 130.0, 0.345, "cuadrada")), 0.000, 0.22)
    return acabar(x, -13.5, 14.0)


def s_ronda_ganada(rng):
    # Ronda ganada: dos silbidos que suben, contentos
    x = silencio(0.340)
    mezclar(x, normalizar(pio(700.0, 1150.0, 0.090)), 0.000, 0.85)
    mezclar(x, normalizar(pio(1000.0, 1750.0, 0.210, vib_hz=26.0, vib=0.03, tau=0.120)), 0.120, 1.00)
    return acabar(eco(x, 0.065, 0.14), -13.5, 10.0)


def s_ronda_perdida(rng):
    # Ronda perdida: dos tonos que bajan, algo roncos
    x = silencio(0.400)
    mezclar(x, normalizar(pio(640.0, 430.0, 0.160, "triangulo", fm=0.7, fm_razon=0.5)), 0.000, 1.00)
    mezclar(x, normalizar(pio(430.0, 250.0, 0.220, "triangulo", fm=0.9, fm_razon=0.5, tau=0.130)), 0.170, 0.95)
    return acabar(x, -10.5, 12.0)


def s_empate(rng):
    # Empate: dos pitidos iguales, ni arriba ni abajo
    x = silencio(0.240)
    for cuando in (0.000, 0.125):
        mezclar(x, normalizar(pio(820.0, 820.0, 0.080, "triangulo", fm=0.35)), cuando, 1.00)
    return acabar(x, -15.0, 8.0)


def s_partida_ganada(rng):
    # Partida ganada: una frase de chirridos que va subiendo y acaba en un silbido largo
    x = silencio(0.700)
    desde = (650.0, 900.0, 800.0, 1250.0, 1100.0)
    hasta = (1000.0, 1300.0, 1500.0, 1700.0, 2000.0)
    for k in range(5):
        metal = 0.4 if k % 2 else 0.0
        mezclar(x, normalizar(pio(desde[k], hasta[k], 0.055, fm=metal)), k * 0.075, 0.80)
    mezclar(x, normalizar(pio(1500.0, 2600.0, 0.290, vib_hz=28.0, vib=0.04, tau=0.150)), 0.385, 1.00)
    return acabar(eco(x, 0.080, 0.15), -14.5, 14.0)


def s_partida_perdida(rng):
    # Partida perdida: una maquina que se apaga (el tono cae y el temblor se va frenando)
    x = silencio(0.780)
    mezclar(x, normalizar(pio(440.0, 72.0, 0.760, "sierra", temblor=(20.0, 4.0, 0.55))), 0.000, 1.00)
    mezclar(x, normalizar(pio(880.0, 144.0, 0.760, "seno", tau=0.300)), 0.000, 0.35)
    mezclar(x, normalizar(ruido(rng, 0.500, 0.200, 1400.0, 12.0, 300.0)), 0.000, 0.10)
    return acabar(x, -9.5, 30.0)


def s_toque(rng):
    # Un boton: pitido de consola minimo
    x = silencio(0.028)
    mezclar(x, pio(1700.0, 1250.0, 0.028, "triangulo", ataque_ms=3.0))
    return acabar(x, -14.0, 5.0)


def s_compra(rng):
    # Comprar: cuatro pitidos metalicos muy seguidos que suben (la cuenta que se cobra)
    x = silencio(0.290)
    for k, f in enumerate((1250.0, 1570.0, 1880.0, 2500.0)):
        mezclar(x, normalizar(pio(f, f * 1.03, 0.110, fm=0.8, fm_razon=3.0, tau=0.030)), k * 0.045, 0.80 + 0.07 * k)
    return acabar(eco(x, 0.060, 0.12), -12.5)


def s_no(rng):
    # No se puede: dos zumbidos graves de "denegado"
    x = silencio(0.190)
    for cuando, f in ((0.000, 165.0), (0.100, 140.0)):
        mezclar(x, normalizar(pio(f, f * 0.94, 0.078, "cuadrada", ataque_ms=4.0)), cuando, 1.00)
    return acabar(x, -13.5, 6.0)


# De cada efecto: nombre, funcion, duracion en s (min, max), centroide espectral esperado en Hz (min, max), los
# tramos de sus notas en s (inicio, fin) y el sentido en que debe moverse el tono de un tramo al siguiente
# (+1 sube, -1 baja, 0 no se mira).
EFECTOS = (
    ("carta", s_carta, (0.05, 0.10), (200, 2600), ((0.0, 0.085),), 0),
    ("mano", s_mano, (0.12, 0.22), (900, 2800), ((0.0, 0.085), (0.095, 0.20)), +1),
    ("plantarse", s_plantarse, (0.22, 0.36), (200, 1400), ((0.0, 0.10), (0.10, 0.20)), -1),
    ("veinte", s_veinte, (0.28, 0.42), (1000, 3200), ((0.0, 0.07), (0.085, 0.155), (0.17, 0.38)), +1),
    ("pasado", s_pasado, (0.28, 0.38), (250, 1400), ((0.0, 0.11), (0.11, 0.22), (0.22, 0.36)), -1),
    ("ronda_ganada", s_ronda_ganada, (0.28, 0.42), (800, 2600), ((0.0, 0.10), (0.12, 0.34)), +1),
    ("ronda_perdida", s_ronda_perdida, (0.30, 0.46), (300, 1500), ((0.0, 0.16), (0.17, 0.40)), -1),
    ("empate", s_empate, (0.18, 0.32), (600, 2000), ((0.0, 0.24),), 0),
    ("partida_ganada", s_partida_ganada, (0.60, 0.72), (900, 3200), ((0.0, 0.14), (0.15, 0.37), (0.385, 0.70)), +1),
    ("partida_perdida", s_partida_perdida, (0.60, 0.80), (150, 2600), ((0.0, 0.25), (0.25, 0.50), (0.50, 0.78)), -1),
    ("toque", s_toque, (0.020, 0.030), (1000, 3200), ((0.0, 0.028),), 0),
    ("compra", s_compra, (0.20, 0.32), (1200, 5000), ((0.0, 0.09), (0.135, 0.29)), +1),
    ("no", s_no, (0.12, 0.20), (150, 2800), ((0.0, 0.09), (0.10, 0.19)), -1),
)
# Sonoridad aproximada (ver `sonoridad`): entre que valores debe caer cada efecto para que ninguno tape a los demas
# ni se pierda. Los golpes cortos (carta, no) y el clic quedan a proposito por debajo de las notas.
SONORIDAD = (-33.0, -16.0)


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
    w = min(len(y), int(sr * ventana_ms / 1000.0))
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
