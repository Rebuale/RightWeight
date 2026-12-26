import os
import cv2
from ultralytics import YOLO  # modello in PyTorch già addestrato

model_name = "yolo26n-pose.pt"
base_dir = os.path.dirname(os.path.abspath(__file__))

# Controlla se il modello si trova nella cartella 'models/' o nella cartella corrente
possible_paths = [
    os.path.join("models", model_name),
    os.path.join(base_dir, "models", model_name),
    model_name,
]

model_path = next((path for path in possible_paths if os.path.exists(path)), model_name)
model = YOLO(model_path)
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