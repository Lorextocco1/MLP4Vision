<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" width="128" height="128" alt="MLP4Vision Icona" />
  <h1>MLP4Vision</h1>
  <p>
    <strong>Portale Android per scaricare e guardare in 1080p tutte le nove stagioni di <em>My Little Pony: Friendship is Magic</em> (G4).</strong>
  </p>
  <p>
    <sub><em>MLP</em> (My Little Pony) · <em>4</em> (Generazione 4) · <em>4Vision</em> ("for vision", pensato per essere visto e collezionato ovunque)</sub>
  </p>
  <p>
    <img src="https://img.shields.io/badge/Platform-Android%207.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 7.0+" />
    <img src="https://img.shields.io/badge/Kotlin-Compose%20Material%203-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin & Jetpack Compose" />
    <img src="https://img.shields.io/badge/Engine-Seal%20(yt--dlp%20%2B%20FFmpeg)-FF0000?style=flat-square" alt="Seal Engine" />
    <img src="https://img.shields.io/badge/Player-AndroidX%20Media3-4285F4?style=flat-square" alt="Media3 ExoPlayer" />
  </p>
</div>

---

## Una nota personale

> Sarò sincero con voi: sono un Brony da a malapena tre mesi e ho dovuto recuperarmi davvero tanto. E più ci penso, più non so... credo che fosse destino che mi appassionassi, tanto che mi sono portato l'intera serie nel giro di due settimane — 9 giorni per essere precisi.
>
> Poi ho scandagliato YouTube in cerca di qualsiasi cosa a tema MLP, e quello che mi sono ritrovato davanti è una community mastodontica fatta di artisti, musicisti e animatori di enorme talento che hanno messo tanta dedizione in quello che fanno.
>
> Prima di questa esperienza ero sicuro di non avere quasi nessun pregiudizio, soprattutto sul materiale specificamente targato come femminile, ma dopo ho iniziato a notare che sì, ce ne avevo qualcuno anch'io, solo che non me ne sono mai reso conto. Ed essendo un programmatore da più o meno un anno, anche se piccolo, vorrei portare il mio contributo a questa enorme community di noi Brony tramite un portale Android che contiene attualmente tutte le nove stagioni della quarta generazione di MLP. Spero in futuro di ampliare questo campo, magari includendo speciali o lavori della community che mi hanno stupito.
>
> La cosa più strana è che già da piccolo mi ero approcciato brevemente a questa serie — una o due puntate, non me le ricordo neanche quali — e mi ero anche scaricato, senza rendermene conto, una fan cover di Chrysalis. Una cosa è sicura: questo ottobre sarà un ottobre da ricordare per sempre.
>
> Questo è il mio regalo per voi. Buon Natale!

---

## Come funziona

**MLP4Vision** raccoglie in un'unica applicazione Android tutte e **9 le stagioni** della quarta generazione (*My Little Pony: L'amicizia è magica*).

1. **Scegli una stagione**: accedi a una qualsiasi delle 9 stagioni per caricare automaticamente la lista completa degli episodi con titolo, copertina e durata.
2. **Scarica in locale**: puoi scaricare un singolo episodio direttamente dalla sua scheda oppure avviare il **download completo dell'intera stagione** con un solo tocco.
3. **Guarda offline dal player integrato (o da qualsiasi app)**: una volta scaricati, gli episodi sono subito riproducibili dentro MLP4Vision e vengono salvati nella memoria pubblica del telefono, ordinati per stagione e numero di episodio.

---

## Motore di download (Seal)

L'estrazione delle playlist e il download degli episodi sono affidati al motore di **Seal** (`youtubedl-android`), basato su **yt-dlp**, **FFmpeg** e **aria2c**.

Il motore è configurato utilizzando i parametri di formato e codec standard di Seal, con regole dedicate per questa serie:
- **Risoluzione massima:** `1080p`
- **Audio:** qualità massima disponibile
- **Sottotitoli:** disattivati (nessun file di sottotitoli scaricato o incorporato)

---

## Organizzazione dei file su dispositivo

Ogni episodio scaricato viene pubblicato direttamente nella cartella pubblica **`Download`** del telefono (tramite `MediaStore.Downloads` su Android 10+ senza richiedere permessi invasivi sullo storage), all'interno di una directory dedicata e suddivisa per stagione.

Tutti i file ricevono automaticamente un **prefisso numerico a due cifre** prima del titolo dell'episodio, così da restare sempre in ordine cronologico anche aprendoli da un file manager esterno, dalla galleria o da altri lettori multimediali:

```text
Download/
└── MLP4Vision/
    ├── Stagione 01/
    │   ├── 01 - Titolo episodio 1.mp4
    │   ├── 02 - Titolo episodio 2.mp4
    │   └── ...
    ├── Stagione 02/
    │   └── ...
    └── Stagione 09/
        └── ...
```

---

## Funzionalità principali

- **Catalogo completo (Stagioni 1–9)** con caricamento dinamico delle playlist, aggiornamento manuale e barra di avanzamento dei download per stagione.
- **Download singolo o di gruppo**: pulsante dedicato su ciascuna locandina e download batch per scaricare l'intera stagione in coda, con possibilità di annullamento in qualsiasi momento.
- **Notifiche di download nella barra di stato**: gestione tramite *Foreground Service* Android per continuare i download in background mostrando percentuale di avanzamento e notifica di completamento.
- **Player video integrato a schermo intero**:
  - Controlli centrali **Play / Pausa** e cambio rapido episodio **Precedente / Successivo**;
  - **Doppio tap** sul lato sinistro o destro per andare indietro o avanti di **5 secondi**;
  - **Scorrimento verticale** sul lato sinistro per regolare il **volume** e sul lato destro per regolare la **luminosità**;
  - **Tendina rapida degli episodi** in alto a destra per saltare subito a qualsiasi altra puntata scaricata della stessa stagione;
  - **Modalità Picture-in-Picture (PiP)** automatica quando esci dall'app mentre stai guardando un episodio;
  - **Controlli multimediali nel pannello delle notifiche** e sulla schermata di blocco tramite `MediaSession`.
- **Tracciamento puntate viste e ripresa esatta (persistente)**:
  - Selettore di filtro per ogni stagione: **Tutte**, **Da vedere**, **In sospeso** e **Viste**;
  - Salvataggio persistente locale del minuto esatto di riproduzione e dello stato di completamento, così ogni puntata riprende dal punto in cui è stata messa in pausa anche dopo la chiusura totale dell'app o il riavvio del telefono;
  - Possibilità di contrassegnare o rimuovere manualmente lo stato di puntata vista sia dalle schede episodio sia dal player.

---

## Software e librerie utilizzate

| Tecnologia | Ruolo nel progetto |
| :--- | :--- |
| **Kotlin** | Linguaggio principale dell'applicazione |
| **Jetpack Compose & Material 3** | Interfaccia utente nativa Android ed edge-to-edge |
| **Seal (`youtubedl-android`: `library`, `ffmpeg`, `aria2c`)** | Estrazione playlist, muxing e download video 1080p con audio massimo |
| **AndroidX Media3 (`ExoPlayer`, `MediaSession`, `UI`)** | Riproduzione locale, controlli di notifica e Picture-in-Picture |
| **Jetpack DataStore (Preferences)** | Persistenza su disco dei progressi di visione, timestamp di ripresa e preferenze |
| **Coil (`coil-compose`)** | Caricamento e caching delle locandine degli episodi |
| **Kotlin Coroutines & Flow** | Gestione asincrona di download, playlist e stato del player |
| **Gradle (Kotlin DSL)** | Sistema di build Android (`minSdk 24` / Android 7.0 – `targetSdk 37`) |

---

## Compilazione da sorgente

```bash
# Clona il repository
git clone <url-del-repository>
cd MLP4Vision

# Esegui i test unitari locali
./gradlew :app:testDebugUnitTest

# Compila l'APK di debug
./gradlew :app:assembleDebug
```
