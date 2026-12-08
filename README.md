# Shelly BLE

Applicazione Android leggera in Kotlin e Jetpack Compose per il controllo locale tramite **Bluetooth Low Energy (BLE RPC)** dei dispositivi **Shelly Gen2+**.

- **Pacchetto Android**: `com.shellyble.app`
- **Versione corrente**: `1.0.0`

## Funzionalità principali

- **Scansione e connessione BLE**: filtro rapido *Solo Shelly* / *Tutti BLE*, rilevamento UUID GATT Shelly RPC (`5f6d4f53-5f52-5043-5f53-56435f49445f`) e stato connessione con icona BLE lampeggiante durante scansione/connessione.
- **Controllo Relè e Telemetria**: comando `Switch.Toggle`, lettura stato uscita (`output`) e temperatura interna del dispositivo (`tC`).
- **Gestione Rete Wi-Fi & AP**: attivazione/disattivazione **Access Point** (`AP ON` / `AP OFF`) e **Station Wi-Fi** (`STA ON` / `STA OFF`) con stato visivo verde/giallo e visualizzazione dell'indirizzo IP STA.
- **Verifica manuale stato**: controlli dedicati per forzare `Stato Relè`, `Wi-Fi Status` e `Wi-Fi Config`.
- **Console RPC BLE**: log cronologico selezionabile con lunghezza dei frame RX/TX, pulsante **Esporta** (condivisione testo) e **Pulisci**.

## Scaricare l'APK pronto all'installazione

Ad ogni `push` sul branch principale (`main` / `master`) o su un tag `v*`, la GitHub Action `.github/workflows/release-apk.yml` esegue i test, compila l'APK Release firmato e lo pubblica automaticamente nella sezione **Releases** del repository (`ShellyBLE-v1.0.0.apk`).

1. Apri la scheda **Releases** del repository GitHub.
2. Scarica il file `.apk` allegato all'ultima release.
3. Installalo direttamente sullo smartphone Android.
