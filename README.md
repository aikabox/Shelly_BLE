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

## Configurazione firma persistente (consigliata per aggiornamenti in-place)

Per aggiornare l'app sullo smartphone nelle versioni successive **senza doverla disinstallare prima**, l'APK deve essere firmato sempre con lo stesso keystore.

### Metodo rapido direttamente su GitHub (senza comandi su PC)

1. Nel tuo repository GitHub vai su **Actions → Generate Release Signing Key → Run workflow**.
2. Al termine dell'esecuzione, scarica l'artifact **`signing-secrets-to-copy`** dalla pagina del run e apri `signing-secrets.txt`.
3. Vai su **Settings → Secrets and variables → Actions → New repository secret** e salva i 3 valori indicati nel file:
   - `STORE_PASSWORD`
   - `KEY_PASSWORD`
   - `UPLOAD_KEYSTORE_BASE64`
4. Per sicurezza, elimina poi l'artifact (o l'esecuzione del workflow) dalla scheda **Actions**.

### Metodo alternativo da PC

1. Genera un keystore una sola volta (alias obbligatorio `upload`):

```bash
keytool -genkeypair -v \
  -keystore my-upload-key.jks \
  -alias upload \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

2. Converti `my-upload-key.jks` in Base64 su una singola riga:
   - **Linux**: `base64 -w 0 my-upload-key.jks`
   - **macOS**: `base64 -i my-upload-key.jks | tr -d '\n'`
   - **Windows (PowerShell)**: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("my-upload-key.jks"))`
3. Salva `UPLOAD_KEYSTORE_BASE64`, `STORE_PASSWORD` e `KEY_PASSWORD` nei **Repository secrets** di GitHub.

> Se i 3 Secrets non sono ancora configurati, il workflow di Release genera comunque automaticamente un keystore temporaneo al volo per produrre un APK installabile fin dal primo push.

## Build e test locali

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```
