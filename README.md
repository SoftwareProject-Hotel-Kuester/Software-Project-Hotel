# Hotelverwaltung Sparrenhof

Webbasierte Hotelverwaltung aus dem Modul Softwareprojekt an der HSBI (Gruppe 5, Wintersemester 2026/27). Die Anwendung ist mit Java 25, Spring Boot, Vaadin und PostgreSQL umgesetzt.

## Voraussetzungen

- JDK 25
- Docker Desktop (unter Windows mit WSL2)
- Internetverbindung beim ersten Start

Maven muss nicht installiert sein, das Projekt bringt den Maven Wrapper mit.

## Anwendung starten

Docker Desktop starten, dann im Projektordner (dort liegt die `pom.xml`):

Windows:

```
.\mvnw.cmd spring-boot:run
```

Linux und macOS:

```
sh mvnw spring-boot:run
```

Der erste Start dauert einige Minuten, weil Docker die Images lädt und Vaadin die Oberfläche baut. Danach ist die Anwendung unter http://localhost:8080 erreichbar. Datenbank und Test-Mailserver startet Spring Boot selbst über die `compose.yaml`.

Zum Beenden `Strg + C` drücken. Wer auch die Container entfernen möchte, führt danach `docker compose down` aus. Selbst eingegebene Daten gehen dabei verloren, die Testdaten werden beim nächsten Start neu angelegt.

Die Ports 8080, 15432, 1025 und 8025 müssen frei sein.

## Testzugänge

Die Konten werden beim Start automatisch angelegt. Das Passwort ist für alle drei `Test1234!`.

| Rolle | E-Mail |
|---|---|
| Gast | gast@sparrenhof.test |
| Mitarbeiter | mitarbeiter@sparrenhof.test |
| Hotelleitung | leitung@sparrenhof.test |

Zimmer, Preise, Gäste und Buchungen sind ebenfalls als Testdaten vorhanden.

## Funktionen

Ohne Anmeldung: Hotelseite, Zimmerkategorien, Zimmersuche und Registrierung.

Gast: Zimmer buchen, eigene Buchungen verwalten, Profil pflegen und die Zimmerreinigung steuern.

Mitarbeiter: Buchungen erfassen, ändern und stornieren, Gäste verwalten, Check-in und Check-out, Verfügbarkeit, Belegungsübersicht und Zimmerstatus.

Hotelleitung: zusätzlich zu den Funktionen der Mitarbeiter die Verwaltung von Zimmern, Preisen, Kosten und Mitarbeitern sowie Statistiken.

## E-Mails ansehen

Die Anwendung verschickt keine echten E-Mails. Alle Nachrichten, zum Beispiel der Bestätigungslink bei der Registrierung, landen in Mailpit: http://localhost:8025

## Ordner

- `src`: Quellcode und Tests
- `UML-Diagramme`: UML-Diagramme und Relationenmodell als PlantUML-Dateien, ER-Modell als draw.io-Datei