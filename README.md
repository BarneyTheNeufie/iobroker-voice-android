# ioBroker Voice (Android & Wear OS)

Eigenes Android-Studio-Projekt zur schnellen Sprachsteuerung eines ioBroker-Smart-Homes direkt vom Handgelenk (u. a. Samsung Galaxy Watch 6 / Watch 8). Die App sendet Sprachbefehle per HTTP-`GET` über die ioBroker `rest-api` an den passenden Adapter [iobroker.voicecontrol](https://github.com/BarneyTheNeufie/iobroker.voicecontrol).

## Aktueller Stand
* **Version:** `1.0`
* **Kompatibilität Wear OS:** ab API 30 (`minSdk = 30`, z. B. Galaxy Watch 6 / Watch 8)
* **Standard-Datenpunkt:** `voicecontrol.0.command`

## Module
* **`mobile`** – Handy-App mit großem Sprachbutton; unter "Einstellungen" werden ioBroker-URL und Datenpunkt gesetzt und an die Uhr übertragen.
* **`wear`** – Uhr-App. Ein Tipp auf das Logo im Watchface startet direkt die Spracheingabe, danach kurze Rückmeldung mit Vibration (1x = ausgeführt, 2x = nicht ausgeführt).
* **`watchface`** – Zwei Zifferblätter als Build-Varianten: `voll` (Wetter und Sensoren) und `klassik`.

## Bauen in Android Studio
Unter **Build Variants** beim Modul `watchface` `vollDebug` oder `klassikDebug` wählen und starten. Beide können gleichzeitig auf der Uhr installiert sein.

## Funktionsweise
1. Befehl sprechen (Handy oder Uhr).
2. Der Text geht per HTTP-`PATCH` über die ioBroker `rest-api` (Port `8093`) an `voicecontrol.0.command`.
3. Die App liest `voicecontrol.0.status` und zeigt, ob der Befehl ausgeführt wurde.

Welche Befehle was schalten, wird ausschließlich im Adapter `iobroker.voicecontrol` festgelegt.

## Benutzer und Datenpunkte
Der Benutzer (Bettina oder Rüdiger) wird in der Handy-App gewählt und an die Uhr übertragen.

| Datenpunkt | Inhalt |
| :--- | :--- |
| `0_userdata.0.Smartwatch.Anfrage` | Jede Eingabe als JSON: `{"user":"Rüdiger","device":"handy","type":"befehl","text":"Tannenbaum aus","ts":1798532400000}` |
| `voicecontrol.0.command` | Nur Befehle (reiner Text) |

`device` ist `handy` oder `watch`. `type` ist `ticket`, wenn die Eingabe mit dem Wort "Ticket" beginnt; sie wird dann nicht an `voicecontrol.0.command` geschickt. `ts` ist die Zeit in Millisekunden.

Der Datenpunkt `0_userdata.0.Smartwatch.Anfrage` (Typ Zeichenkette) muss einmal in ioBroker angelegt werden.

## Sicherheit
Die `rest-api` läuft derzeit ohne Anmeldung: Jeder im Netzwerk kann schalten. Für unterwegs VPN verwenden und den Port **nicht** im Router freigeben.
