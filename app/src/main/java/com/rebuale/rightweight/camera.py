import cv2
from ultralytics import YOLO #modello in pyThorch già addestrato

tipi_modello = [
    ("Riconoscimento immagini (oggetti)", ""),
    ("Pose recognition", "-pose"),
    ("Segmentazione", "-seg"),
    ("Riconoscimento orientato (OBB)", "-obb"),
    ("Profondita", "-depth"),
    ("Classificazione", "-cls"),
]
impegno = ("n", "m", "x")

print("Scegli il tipo di modello:")
for numero, (nome, _) in enumerate(tipi_modello, start=1):
    print(f"{numero} = {nome}")

while True:
    scelta_tipo = input("Numero del modello: ")
    if scelta_tipo.isdigit() and 1 <= int(scelta_tipo) <= len(tipi_modello):
        nome_modello, suffisso = tipi_modello[int(scelta_tipo) - 1]
        break
    print("Scelta non valida.")

print(f"\nScegli la potenza per {nome_modello}:")
for numero, effort in enumerate(impegno, start=1):
    descrizione = {"n": "piu leggero", "m": "intermedio", "x": "piu potente"}[effort]
    print(f"{numero} = {effort} ({descrizione})")

while True:
    scelta_effort = input("Numero della effort: ")
    if scelta_effort.isdigit() and 1 <= int(scelta_effort) <= len(impegno):
        effort = impegno[int(scelta_effort) - 1]
        break
    print("Scelta non valida.")

nome_pesi = f"yolo26{effort}{suffisso}.pt"
print(f"Caricamento: {nome_pesi}")
model = YOLO(nome_pesi)
camera = cv2.VideoCapture(0)  # 0 = webcam predefinita

while True:
    ok, frame = camera.read()
    if not ok:
        break
    risultato = model(frame, verbose=False)[0]
    cv2.imshow("object recognition", risultato.plot())
    if cv2.waitKey(1) & 0xFF == ord("q"):  # q per uscire
        break

camera.release()
cv2.destroyAllWindows()