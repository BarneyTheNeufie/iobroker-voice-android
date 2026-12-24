# ioBroker Voice (Android & Wear OS)

Eigenes Android-Studio-Projekt zur schnellen Sprachsteuerung eines ioBroker-Smart-Homes direkt vom Handgelenk (u. a. Samsung Galaxy Watch 6 / Watch 8). Die App sendet Sprachbefehle per HTTP-`GET` über die ioBroker `rest-api` an den passenden Adapter [iobroker.voicecontrol](https://github.com/BarneyTheNeufie/iobroker.voicecontrol).

## Aktueller Stand
* **Version:** `1.0`
* **Kompatibilität Wear OS:** ab API 30 (`minSdk = 30`, z. B. Galaxy Watch 6 / Watch 8)
* **Standard-Datenpunkt:** `voicecontrol.0.command`

## Module
* **`mobile`** – Begleit-App für das Smartphone zum Einstellen und Synchronisieren der ioBroker-Basis-URL (`baseUrl`) und des Ziel-Datenpunkts an die Uhr.
* **`wear`** – Eigenständige Wear-OS-App zur Spracheingabe und Übertragung des Befehls an ioBroker (`rest-api`, Standard-Port `8093`).
* **`watchface`** – Eigenes Watchface mit Direkt-Start für die Spracheingabe.

## Funktionsweise
1. Auf der Uhr wird die Spracheingabe gestartet und ein Befehl gesprochen (z. B. *„Tannenbaum an“*, *„Tannenbaum aus“* oder *„Tannenbaum“*).
2. Die `wear`-App sendet den Text per HTTP-`GET` an die konfigurierte ioBroker-`rest-api`:
   ```text
   http://<IOBROKER-IP>:8093/v1/state/voicecontrol.0.command?value=Tannenbaum%20an&ack=false