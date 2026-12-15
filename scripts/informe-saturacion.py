"""Compone la página A4 a partir de las mediciones archivadas, sin estimar tiempos."""
from pathlib import Path
from statistics import median
from datetime import datetime, timezone, timedelta
import json
import sys
import csv
import pymupdf as pdf

raiz = Path(__file__).resolve().parents[1]
archivo = raiz / "docs/saturacion"
carpeta = raiz / "target/saturacion" if "--archivar" in sys.argv else archivo

def leer(nombre):
    return json.loads((carpeta / (nombre + ".json")).read_text(encoding="utf-8"))

def numero(valor, dec=0):
    return f"{valor:,.{dec}f}".translate(str.maketrans(".,", ",."))

a, b, m, c, d = map(leer, ["A","B100","B1000","C","D"])
mejor = min([b, m], key=lambda caso: caso["ms"])
assert mejor["lote"] == c["lote"] == d["lote"]
assert d["solapamientoMs"] > 0 and len(d["sesiones"]) == 3
for caso in [a,b,m,c,d]:
    assert sum(s["llamadas"] for s in caso["sesiones"]) * caso["lote"] == caso["filas"]
    assert caso["altas"] + caso["duplicadas"] + caso["rechazadas"] == caso["filas"]
sin, con = map(leer, ["sin-indice", "con-indice"])
assert len(sin) == len(con) == 11
t0,t1 = (median(p["Execution Time"] for p in planes) for planes in (sin,con))
fecha = datetime.fromtimestamp(a["sesiones"][0]["inicio"]/1000, timezone(timedelta(hours=-5))).strftime("%d/%m/%Y")
assert [r["caso"] for r in (a,b,m,c,d)] == ["A","B100","B1000","C","D"]
assert [r["filas"] for r in (a,b,m,c,d)] == [10000,10000,10000,50000,30000]
assert a["ms"] > b["ms"] and a["ms"] > m["ms"]
assert t0 > t1 and all("Index" in p["Plan"]["Node Type"] for p in con)
assert all(p["Plan"]["Node Type"] == "Seq Scan" for p in sin)
assert [c["altas"],c["duplicadas"],c["rechazadas"]] == [49000,250,750]
# Validar que las pruebas pertenecen a la misma serie antes de actualizar los archivos del informe.
assert [r["sesiones"][0]["id"] for r in [a,b,m,c]] == [1,2,3,4]
assert sorted(s["id"] for s in d["sesiones"]) == [5,6,7]
for previo, siguiente in zip([a,b,m,c],[b,m,c,d]):
    assert max(s["fin"] for s in previo["sesiones"]) <= min(s["inicio"] for s in siguiente["sesiones"])

reduc = 100*(1-mejor["ms"]/a["ms"])
lote = numero(mejor["lote"])
doc = pdf.open()
pg = doc.new_page(width=595, height=842)
doc.set_metadata({"title":"Truck Track | Informe de saturación SOAP", "subject":"Lenguaje de Programación 2"})
ink,teal,gris,papel,blanco = "142E38","006C5D","425E65","EEF5F4","FFFFFF"

def rgb(hexadecimal):
    return tuple(bytes.fromhex(hexadecimal)[j]/255 for j in range(3))

def caja(x,y,w,h,color):
    pg.draw_rect((x,y,x+w,y+h),color=None,fill=rgb(color))

def texto(x,y,cadena,tam=10,color=ink,bold=False,ancho=None,derecha=False):
    tipo="hebo" if bold else "helv"
    l=pdf.get_text_length(cadena,fontname=tipo,fontsize=tam)
    if ancho and l>ancho:
        tam*=ancho/l
        l=ancho
    assert tam >= 7.4, (cadena,tam)
    pg.insert_text((x-l if derecha else x,y),cadena,fontsize=tam,fontname=tipo,color=rgb(color))

def bloque(y,cadena,tam=10,alto=14):
    linea=""
    for palabra in cadena.split():
        nueva=(linea+" "+palabra).strip()
        if pdf.get_text_length(nueva,fontsize=tam)>522:
            texto(36,y,linea,tam,gris)
            y+=alto
            linea=palabra
        else:
            linea=nueva
    texto(36,y,linea,tam,gris)
    return y

caja(0,0,595,112,ink)
texto(36,28,"TRUCK TRACK    /    LENGUAJE DE PROGRAMACIÓN 2",9,"90DFCA",True)
texto(559,28,fecha+"    |    TAREA 8.3",9,blanco,True,derecha=True)
texto(36,66,"Informe de saturación SOAP",26,blanco,True)
texto(36,91,"Simulador Andes Transporte   /   Edge "+a["edge"].split(".")[0]+"   /   Spring Boot   /   PostgreSQL "+a["postgres"].split()[0],10,blanco)
texto(36,143,"01    Rendimiento de las cargas",15,ink,True)
texto(36,164,"Mismo servidor local. Cada envío confirma una transacción JDBC. La consulta final se excluye.",10,gris)
caja(36,179,523,25,teal)
for x,n in [(44,"Prueba"),(218,"Filas"),(271,"Lote"),(339,"Envíos"),(416,"Tiempo (s)"),(485,"Filas/s"),(551,"Altas")]:
    texto(x,195,n,9,blanco,True,derecha=x!=44)
for j,(etiqueta,r) in enumerate(zip(["A   Fila por fila","B   Lote de 100","B   Lote de 1.000","C   Archivo mixto","D   Tres emisores"],[a,b,m,c,d])):
    y=204+28*j
    if j%2==0: caja(36,y,523,28,papel)
    if r==mejor: caja(36,y,3,28,teal)
    valores=[etiqueta, "3 × 10.000" if r==d else numero(r["filas"]),numero(r["lote"]),
             numero(sum(s["llamadas"] for s in r["sesiones"])),numero(r["ms"]/1000,3),numero(r["filasSegundo"]),numero(r["altas"])]
    for x,n in zip([44,218,271,339,416,485,551],valores):
        texto(x,y+18,n,9.5,teal if r==mejor else ink,r==mejor,derecha=x!=44)
texto(36,363,"C    "+numero(c["duplicadas"])+" duplicadas y "+numero(c["rechazadas"])+" rechazadas. El rendimiento incluye las 50.000 filas enviadas.",9.5,gris)
texto(36,392,"02    Concurrencia y conexiones",15,ink,True)
caja(36,405,523,55,papel)
for x,v,k in [(48,numero(d["solapamientoMs"]/1000,2)+" s","Tres cargas a la vez"),(230,str(d["activasPico"])+" de "+str(d["maximoPool"]),"Conexiones activas, pico"),(414,str(d["esperandoPico"]),"Hilos en espera, pico")]:
    texto(x,429,v,16,teal,True)
    texto(x,446,k,9,gris)
fin=bloque(478,"Las tres sesiones completaron 30.000 altas con registros distintos. "+("El pool de conexiones fue suficiente para esta prueba. No observamos esperas en las muestras de HikariCP tomadas cada 5 ms." if not d["esperandoPico"] else "HikariCP registró esperas temporales en el muestreo cada 5 ms. Todas las sesiones terminaron."))
assert fin < 510
texto(36,536,"03    Búsqueda por cédula en 50.000 filas",15,ink,True)
texto(36,555,"E    EXPLAIN ANALYZE sobre la misma tabla temporal y la misma cédula. Mediana de 11 ejecuciones.",9.5,gris)
for y,rotulo,planes,valor in [(582,"Sin índice",sin,t0),(608,"Con índice",con,t1)]:
    texto(36,y,rotulo,10,ink,True)
    texto(119,y,planes[0]["Plan"]["Node Type"],9.5,gris,ancho=114)
    caja(240,y-8,210,8,papel)
    caja(240,y-8,max(1,210*valor/max(t0,t1)),8,teal)
    texto(555,y,numero(valor,3)+" ms",10,ink,True,derecha=True)
texto(36,630,"Tiempo de ejecución en PostgreSQL. Se descartó el primer recorrido de cada variante.",9,gris)
caja(36,650,523,1,"C2D9D6")
texto(36,678,"Conclusión",15,ink,True)
fin=bloque(699,f"El envío individual fue el más lento. Cada fila exigió una solicitud SOAP, su respuesta y una confirmación en PostgreSQL. Con lotes de {lote} filas pasamos de 10.000 a {numero(10000/mejor['lote'])} envíos y redujimos el tiempo un {numero(reduc,1)} %. Elegimos ese tamaño para las pruebas C y D. El índice permitió localizar la cédula sin recorrer toda la tabla y redujo el tiempo de búsqueda de {numero(t0,3)} a {numero(t1,3)} ms.",10.5,15)
assert fin<772
caja(0,782,595,60,ink)
texto(36,803,"Una ejecución por configuración. El tiempo va del primer envío al último lote confirmado, sin leer el CSV.",9,blanco)
texto(36,821,"Evidencia y método en docs/saturacion/    ·    Los resultados describen el equipo local.",9,"90DFCA")
# Guardar únicamente los datos de rendimiento y los planes, sin credenciales del servidor.
if carpeta != archivo:
    for nombre in ("A","B100","B1000","C","D","sin-indice","con-indice"):
        (archivo / (nombre+".json")).write_text(json.dumps(leer(nombre),ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
with (archivo/"resultados.csv").open("w",newline="",encoding="utf-8-sig") as salida:
    tabla = csv.writer(salida)
    tabla.writerow(["Prueba","Filas","Lote","Llamadas de envío","Segundos","Filas por segundo","Altas","Duplicadas","Rechazadas","Pico conexiones","Pico en espera"])
    for r in [a,b,m,c,d]:
        tabla.writerow([r["caso"],r["filas"],r["lote"],sum(x["llamadas"] for x in r["sesiones"]),
                        round(r["ms"]/1000,4),round(r["filasSegundo"],2),r["altas"],r["duplicadas"],
                        r["rechazadas"],r["activasPico"],r["esperandoPico"]])
doc.save(raiz/"docs/informe-saturacion.pdf",deflate=True)
print("Medianas en ms", t0,t1)
