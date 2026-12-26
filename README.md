# Monete

App Android personale che riconosce con la fotocamera monete in **euro**, **lire** (Repubblica, 1946-2001) e **franchi svizzeri**, e tiene l'album della collezione.

**Installazione:** scarica `Monete.apk` dalla sezione [Releases](../../releases/latest). Android chiede di consentire l'installazione da questa fonte.

Il riconoscimento non è ancora stato misurato su monete vere.

La chiave che firma l'app (`app/monete.keystore`) è pubblica: installa solo gli APK di questa repository.

## Che cosa fa

- **Foto:** due scatti guidati, fino a 6 monete proposte, anno letto dalla moneta e sempre correggibile.
- **Album:** incavi pieni e vuoti, possedute e mancanti, per paese, valore e anno.
- **Errori di conio:** elenco degli errori noti con le fonti, controllo automatico di asse ruotato, conio decentrato, mappa sbagliata e lati di valori diversi, confronto con una moneta normale.
- **Impara:** ogni foto confermata diventa un riferimento in più.
- **Senza internet** dopo la prima preparazione. Le foto restano sul telefono.

Al primo avvio l'app scarica le immagini da Banca centrale europea, Swissmint e Wikimedia Commons, e il modello DINOv2 da Hugging Face. Nessuna di queste immagini è in questa repository.

## Prove

```
python3 tools/make_catalog.py       # rigenera catalogo ed errori
./core-test/run.sh                  # motore, con monete disegnate al computer
python3 ui-test/test_ui.py          # interfaccia, serve Playwright
```
