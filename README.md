# Unsortierer für Fabric / Minecraft Java 26.3

Chaos-Buttons für Truhen und Inventar sowie per Spielerchat ausgelöste Effekte.

**Download:** [Aktuelle Veröffentlichung](https://github.com/AdminStayContact/unsortierer/releases/latest).
Benötigt Fabric Loader ab 0.20.1, Fabric API ab 0.166.2+26.3 und Java 25.

`xqomenx` kann alle Chatbefehle auslösen. `WilderGeist` darf ausschließlich `.sitz` benutzen.
Die Mod-Nutzer führen die Aktionen unter ihrem eigenen Account aus.

Die vollständige Befehls- und Installationsanleitung steht in [ANLEITUNG.txt](ANLEITUNG.txt).

## Neu in 1.3

- `.update` kann nach der geprüften Installation Minecraft neu starten und einmal zum bisherigen Server zurückkehren. Unterstützt Modrinth und direkte Fabric-Starts; die erste Installation von 1.3 benötigt noch einen manuellen Neustart.
- `.rr-meme`, `.RRmeme`, `.RR meme` und `.RR` zeigen das ausgewählte GIF eine Minute lang über der ganzen Minecraft-Spielansicht, mit einem eigenen lokalen Notenblock-Jingle.
- Die Originalmelodie des Rick-Astley-Songs ist nicht enthalten; das GIF hat eine separate Quellenangabe unter `assets/unsortierer/RR_QUELLE.txt`.
- Geschützte Modrinth-Starts, unbekannte Launcher und zu lange Windows-Startbefehle bleiben beim manuellen Neustart. Das laufende Spiel wird dafür nicht automatisch geschlossen.

## Enthalten aus 1.2

- Matrix-Overlay mit erfundenem Windows-Terminal, Kürbis-Sichtmaske und Meister-Bossbalken.
- `.Mirror`, `.Twist`, `.orgasm`, `.hangover`, `.run`, `.matrix`, `.Meister`, `.trip`.
- `.trip` setzt Mobs einschließlich Villagern für 60 Sekunden rein visuell Drachenköpfe auf.
- `.Twistinv` mischt alle 36 normalen Inventarplätze samt Hotbar, auch bei geschlossenem Inventar. Ganze Stapel und ihre Inhalte bleiben erhalten.
- `.cords`, `.cordinaten` und `.koordinaten` lassen die Person mit der Mod ihre aktuellen X-/Y-/Z-Blockkoordinaten samt Dimension in den öffentlichen Serverchat schreiben.
- Die Client-Befehle können auch in der Luft, mit Elytra und im Kreativflug ausgelöst werden. `.Twistinv` unterstützt Kreativspieler außerhalb des Kreativ-Katalogs; der Sprung-Effekt wechselt im Kreativflug zwischen Steigen und Sinken.
- `.update` lädt eine geprüfte neue Mod-Version von diesem Projekt und installiert sie nach dem Beenden von Minecraft.
- F8 beendet die Effekte nicht mehr; die festgelegten Laufzeiten und der Besitzerbefehl `.frei` gelten weiter.
- Alle bisherigen Chatbefehle und die vollständige allgemeine Punkt-Antwort bleiben enthalten.

Die vermeintliche PC-Übernahme ist ausschließlich eine Minecraft-Animation. Die angezeigten Dateinamen sind erfunden.

## Automatische Veröffentlichungen

Codeänderungen auf `main` starten den Workflow **Build, test and publish mod update**.
Er baut die Mod, führt die Tests und den echten Fabric-Client-Starttest aus und veröffentlicht nur bei Erfolg eine neue JAR.
`updates/latest.json` enthält die neueste passende Version, ihre Downloadadresse, Größe und SHA-256-Prüfsumme.
Die Versionsnummer wird als `<Major>.<Minor>.<1000 + Workflow-Laufnummer>` erzeugt.

Clients benötigen einmalig eine Version ab 1.2 mit eingebautem Updater. Danach kann `xqomenx` per `.update` aktualisieren.
Ab 1.3 kann der unterstützte Client dies einschließlich Server-Rückverbindung selbst übernehmen. Bei manuellen Updates Minecraft schließen und vor dem nächsten Start kurz zwei bis drei Sekunden warten.
Die vorherige JAR wird unter `.unsortierer-updates/backups` gesichert.

## Lokal bauen

Mit JDK 25: `./gradlew build` (Windows: `gradlew.bat build`).
Die installierbare JAR liegt in `build/libs`; die Datei mit `-sources` ist der Quellcode.
Die Prüfungen umfassen Befehlsrechte, Bewegungseffekte, echte Inventarklicks, Overlay-Grenzen, Update-Verifikation und den getrennten Installer.

Ein vollständiger Mehrspieler-Spieltest mit beliebigen Modpaketen wird durch diese Prüfungen nicht ersetzt.

## Lizenz

MIT, siehe [LICENSE](LICENSE). Minecraft und Fabric API sind eigenständige Projekte. Das ausgewählte externe GIPHY-GIF ist nicht von der MIT-Lizenz des Quellcodes umfasst; siehe seine Quellenangabe.
