# ioBroker Voice (Android & Wear OS)

Sprach- und Texteingabe für ein ioBroker-Smart-Home vom Handy und von der Galaxy Watch (Watch 5 und Watch 8) über die ioBroker `rest-api`.

## Aktueller Stand
* **Version:** `1.0`
* **Kompatibilität Wear OS:** App ab API 30, Watchfaces ab API 34
* **Datenpunkt:** `0_userdata.0.Smartwatch.Anfrage`

## Module
* **`mobile`** – Handy-App: Mikrofon auf dem Barney-Logo und Textfeld. Der Name wird angezeigt und nur unter "Einstellungen" geändert.
* **`wear`** – Uhr-App: Logo-Tipp startet die Aufnahme ohne Google-Fenster (roter Ring = Aufnahme, grünes Logo = erkannt). Der Name kommt immer vom Handy.
* **`tablet`** – Wandtablet: nur ein Overlay über Fully (Logo, roter Ring, Ergebnis), schließt sich selbst. Benutzer immer `Tablet`, `device` = `tablet`, keine Einstellungen. Aufruf: `iobrokertablet://sprechen`.
* **`watchface`** – Zwei Zifferblätter als Build-Varianten: `blau` ("Barney Blau") und `bunt` ("Barney Bunt").

## Bauen in Android Studio
Unter **Build Variants** beim Modul `watchface` `blauDebug` oder `buntDebug` wählen und starten. Beide können gleichzeitig auf der Uhr installiert sein.

## Funktionsweise
1. Eingabe sprechen (Handy oder Uhr) oder am Handy als Text eintippen.
2. Die App schreibt sie unverändert per HTTP-`PATCH` über die ioBroker `rest-api` (Port `8093`) in **einen** Datenpunkt.
3. ioBroker entscheidet, was damit passiert. Die Apps kennen keine Befehls- oder Schlüsselwörter.

| Datenpunkt | Inhalt |
| :--- | :--- |
| `0_userdata.0.Smartwatch.Anfrage` | `{"user":"Rüdiger","device":"handy","text":"Tannenbaum aus","ts":1798532400000}` |

`user` ist `Bettina` oder `Rüdiger` (Einstellungen der Handy-App), `device` ist `handy` oder `watch`, `ts` die Zeit in Millisekunden.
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

## Aufruf aus der Visualisierung
Der Link `iobrokervoice://sprechen` öffnet auf dem Handy die App direkt im Aufnahmemodus:

```html
<a href="iobrokervoice://sprechen">Spracheingabe</a>
```

## Sicherheit
Die `rest-api` läuft derzeit ohne Anmeldung: Jeder im Netzwerk kann schalten. Für unterwegs VPN verwenden und den Port **nicht** im Router freigeben.
