import cv2
from ultralytics import YOLO #modello in pyThorch già addestrato

model = YOLO("yolo26n.pt") 
camera = cv2.VideoCapture(0) # 0 = Webcam predefinita

while True:
    ok, frame = camera.read()
    if not ok:
        break
    risultato = model(frame, verbose=False)[0]
    cv2.imshow("object recognition", risultato.plot())
    if cv2.waitKey(1) & 0xFF == ord("q"):   # q per uscire
        break

camera.release()
cv2.destroyAllWindows()