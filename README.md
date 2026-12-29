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
1. Eingabe sprechen (Handy oder Uhr) oder am Handy als Text eintippen.
2. Die App schreibt sie unverändert per HTTP-`PATCH` über die ioBroker `rest-api` (Port `8093`) in **einen** Datenpunkt.
3. ioBroker entscheidet, was damit passiert. Die Apps kennen keine Befehls- oder Schlüsselwörter.

| Datenpunkt | Inhalt |
| :--- | :--- |
| `0_userdata.0.Smartwatch.Anfrage` | `{"user":"Rüdiger","device":"handy","text":"Tannenbaum aus","ts":1798532400000}` |

`user` ist `Bettina` oder `Rüdiger` (Auswahl in der Handy-App), `device` ist `handy` oder `watch`, `ts` die Zeit in Millisekunden.
Der Datenpunkt (Typ Zeichenkette) muss einmal in ioBroker angelegt werden.

Antwortet `voicecontrol.0.status` auf die Eingabe, zeigt die App das Ergebnis an, sonst "Gesendet".

### Weiterleitung an die Sprachsteuerung
Skript für den ioBroker-Adapter `javascript`:

```js
on({ id: '0_userdata.0.Smartwatch.Anfrage', change: 'any' }, (obj) => {
    try {
        const anfrage = JSON.parse(obj.state.val);
        setState('voicecontrol.0.command', anfrage.text, false);
    } catch (e) {
        log('Ungültige Anfrage: ' + e.message, 'warn');
    }
});
```

## Sicherheit
Die `rest-api` läuft derzeit ohne Anmeldung: Jeder im Netzwerk kann schalten. Für unterwegs VPN verwenden und den Port **nicht** im Router freigeben.
