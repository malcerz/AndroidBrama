# AutoBrama (AndroidBrama) 🚗🚪📞

**AutoBrama** to inteligentna aplikacja dla systemu Android automatyzująca otwieranie bram wjazdowych, szlabanów i garaży za pomocą połączenia telefonicznego (GSM/CLIP). Aplikacja monitoruje lokalizację GPS w tle i po wjechaniu w zdefiniowany promień automatycznie wybiera numer telefonu przypisany do danej bramy.

Dzięki integracji z **Android Auto** aplikacja może uruchamiać śledzenie GPS **wyłącznie wtedy, gdy telefon jest połączony z samochodem**, utrzymując lekki serwis czuwania, który nie pobiera GPS poza pojazdem. Serwis wyświetla powiadomienie także podczas oczekiwania na Android Auto. Posiada również przełącznik trybu testowego do działania bez auta.

---

## 📱 Zrzuty ekranu

| Ekran główny (Sloty i status na żywo) | Wybór punktu na mapie OpenStreetMap | Tryb testowy (bez auta) |
|:---:|:---:|:---:|
| ![Ekran główny](Raporty/screenshot_multislot_live.png) | ![Mapa OSM](Raporty/screenshot_map_dialog.png) | ![Tryb testowy](Raporty/screenshot_no_car_mode.png) |

---

## ✨ Główne funkcjonalności

1. **Obsługa 3 niezależnych lokalizacji (slotów):**
   - Każdy slot posiada:
     - Własną edytowalną nazwę (np. *Dom*, *Firma*, *Działka*),
     - Dedykowany numer telefonu z przyciskiem szybkiego testu połączenia,
     - Indywidualne współrzędne geograficzne (szerokość i długość),
     - Niezależne pole ręcznego wpisu promienia aktywacji (0–500 m, co 1 m) i opcjonalny suwak,\n     - Ręcznie ustawiana histereza dla każdej bramy (0–2000 m, domyślnie 150 m),
     - Przełącznik aktywności slotu.

2. **Interaktywny wybór na mapie (OpenStreetMap / `osmdroid`):**
   - Pełna funkcjonalność mapy bez konieczności posiadania płatnego klucza Google Maps API.
   - Automatyczne centrowanie na bieżącej pozycji GPS z dużym powiększeniem (zoom 18.0).
   - Wskazywanie punktu bramy bezpośrednio tapnięciem palca na mapie.
   - Wizualizacja strefy aktywacji w postaci dynamicznego okręgu o zadanym promieniu.

3. **Optymalizacja baterii i detekcja Android Auto:**
   - Wykorzystanie biblioteki `androidx.car.app.connection` (`CarConnection`).
   - Po włączeniu automatyzacji aplikacja utrzymuje Foreground Service w stanie czuwania. GPS włącza się przy projekcji (`CONNECTION_TYPE_PROJECTION`) i wyłącza po rozłączeniu. Nie wymaga ponownego uruchamiania usługi z tła po każdym wejściu do auta.
   - **Przełącznik „Wymagaj Android Auto”**: możliwość wyłączenia wymogu samochodu jednym kliknięciem w celu przetestowania działania pieszo lub w emulatorze.

4. **Niezawodna usługa w tle (`Foreground Service`):**
   - Działa jako usługa typu `location` (`FOREGROUND_SERVICE_TYPE_LOCATION`) z powiadomieniem ciągłym.
   - Automatyczne otwieranie korzysta tylko z nowego satelitarnego fixu `LocationManager.GPS_PROVIDER`; odczyty Wi-Fi, sieciowe, Fused oraz pozycje zapamiętane nie mogą uruchomić połączenia. Po utracie fixu nie ma automatycznego otwierania.
   - Ciągłe powiadomienie informuje kierowcę o najbliższej bramie i odległości w czasie rzeczywistym.

5. **Zabezpieczenie przed pętlą połączeń (Maszyna Stanów + Histereza):**
   - Dedykowana instancja `GateTriggerStateMachine` dla każdego aktywnego slotu.
   - Połączenie telefoniczne wykonywane jest **tylko raz** po wjechaniu w strefę (`dystans <= promień`).
   - Ponowne wyzwolenie następuje dopiero po opuszczeniu strefy na odległość `promień + ustawiona histereza` (domyślnie +150 m), co zapobiega powtarzaniu połączeń podczas manewrowania pod bramą. Pierwszy poprawny odczyt GPS już wewnątrz promienia może wyzwolić połączenie (np. 15 m przy promieniu 20 m). Po zgłoszeniu połączenia stan bramy zapisywany jest w DataStore i pozostaje zablokowany również po restarcie usługi; ponowne uzbrojenie wymaga opuszczenia strefy na `promień + histereza`. Od wersji 1.3.4 po uzyskaniu świeżego fixu satelitarnego do wejścia w strefę wystarczy zmierzony dystans <= ustawiony promień — brak ukrytej blokady dokładności GPS równej połowie promienia. Szacowana dokładność GPS jest pokazywana osobno w statusie. Dla bezpieczeństwa ponowne uzbrojenie wcześniej obsłużonej bramy nadal wymaga wiarygodnego wyjazdu poza promień + histerezę.
   - Gdy kilka stref się nakłada, jedno odświeżenie GPS może zlecić maksymalnie jedno połączenie. Wprowadzono ograniczenie kolejnych prób i kontrolę jakości pozycji GPS.

6. **Nowoczesny interfejs w Jetpack Compose (Material 3):**
   - Reaktywne zakładki dla slotów (`TabRow`).
   - Karta statusu połączenia i odległości na żywo.
   - Zapis danych w reaktywnym `Jetpack DataStore Preferences`.

---

## 🛠️ Architektura projektu

```
com.autobrama.app
├── connection
│   └── CarConnectionManager.kt      # Obserwator stanu projekcji Android Auto
├── data
│   ├── GateLocationSlot.kt          # Model 3 slotów bram z obsługą JSON
│   └── PreferencesManager.kt        # Magazyn ustawień Jetpack DataStore Preferences
├── receiver
│   └── CarConnectionReceiver.kt     # Odbiornik systemowych zdarzeń CarConnection
├── service
│   ├── ActiveGateStatus.kt          # Model stanu najbliższej bramy dla UI i powiadomień
│   └── AutoCallForegroundService.kt # Usługa Foreground GPS + obsługa maszyn stanów
├── statemachine
│   └── GateTriggerStateMachine.kt   # Maszyna stanów z histerezą per brama
└── ui
    ├── MainActivity.kt              # Główny ekran Compose (Material 3)
    ├── MainViewModel.kt             # ViewModel zarządzający stanem i logiką
    └── MapPickerDialog.kt           # Pełnoekranowy dialog mapy OpenStreetMap (osmdroid)
```

---

## 📶 Urządzenie Bluetooth LE jako warunek aktywacji

Wskazać można **dowolne urządzenie BLE** (np. lokalizator przy rowerze, radar, opaskę) – aplikacja nie jest związana z żadnym modelem.

1. Włącz wybrane urządzenie i Bluetooth w telefonie.
2. W AutoBrama wybierz **Wyszukaj urządzenia BLE (30 s)**, przyznaj uprawnienie **Urządzenia w pobliżu** i dotknij urządzenia na liście; zapisywany jest adres BLE i nazwa. Urządzenie jest rozpoznawane po adresie, a gdy pojawi się pod innym (losowym) adresem – po rozgłaszanej nazwie.
3. Włącz **Wymagaj urządzenia BT** i automatyzację.

**Wymagaj Android Auto** i **Wymagaj urządzenia BT** to dwa niezależne przełączniki; każdy włączony warunek uruchamia GPS sam z siebie (wystarczy jeden z nich). Gdy oba są wyłączone, GPS działa cały czas po włączeniu automatyzacji (tryb testowy).

Aplikacja pasywnie skanuje reklamy BLE i **nie łączy się z urządzeniem**. Obecność potwierdzają dwa sygnały reklamowe odebrane w odstępie co najmniej 2 sekund (w ciągu 20 sekund); potwierdzony sygnał jest ważny przez maksymalnie 40 sekund od ostatniej reklamy. Wyszukiwanie urządzeń (30 s) działa w trybie szybkim. Skan jest wznawiany po wyłączeniu i włączeniu Bluetooth oraz odświeżany co 25 minut; przy wyłączonej lokalizacji systemowej status BLE informuje, że skan nie działa. Nasłuch działa tylko przy włączonej automatyzacji. Sygnał BLE oznacza **obecność w pobliżu**, a nie potwierdzoną jazdę. Część urządzeń (np. lokalizatory typu Find My) często zmienia swój prywatny adres BLE – wtedy rozpoznanie opiera się na nazwie. Android może ograniczać skanowanie w tle. Android 12+ wymaga uprawnienia **Urządzenia w pobliżu** (do skanowania wystarcza BLUETOOTH_SCAN) oraz dokładnej lokalizacji.

### Warunek fixu satelitarnego (od 1.3.3)

Android Auto **lub** wybrane urządzenie BT mogą uruchomić nasłuch satelitarnego GPS; jednak brama zadzwoni wyłącznie na podstawie **nowego fixu GPS_PROVIDER** z dokładnością odpowiednią do ustawionego promienia. Fix musi pochodzić z bieżącej sesji monitorowania i mieć maksymalnie 8 s. Bez satelitarnego fixu, np. w hali garażowej, połączenie nie będzie wykonywane. Opcja czasowej karencji BT została usunięta z działania i formularza; jej wartość w starszym JSON pozostaje rozpoznawana tylko dla zgodności wstecznej. Ponowne otwieranie tej samej bramy wciąż wymaga wyjazdu poza próg promień + histereza.

Promień można wpisać ręcznie w zakresie 0–500 m (wcześniejszy dolny limit 20 m został usunięty). **Mały promień 1–10 m jest wrażliwy na błąd pozycji GNSS: może otworzyć bramę wcześniej lub później niż wynika z rzeczywistej odległości. Sam FIX GPS nie oznacza metrowej dokładności ani nie daje pewności, że użytkownik znajduje się na zewnątrz. Ustawienie 0 m praktycznie uniemożliwia automatyczne otwarcie.**

### Ponowne uzbrajanie po utracie BT/Android Auto (od 1.3.2)

Jeśli brama została wcześniej obsłużona, jej blokada jest zapisywana na dysku. Po zniknięciu urządzenia BT/Android Auto aplikacja **nie dzwoni**, ale na czas istnienia aktywnej blokady co około 2 minuty pobiera energooszczędne położenie, aby wykryć wyjazd. Po **dwóch świeżych pomiarach** co najmniej 15 s od siebie, kiedy nawet po uwzględnieniu dokładności telefon jest poza progiem `promień + histereza + 20 m`, zapis blokady jest usuwany. Po zwolnieniu ostatniej blokady dodatkowe monitorowanie ustaje. Przy wykryciu BT lub Android Auto uruchamia się dotychczasowe normalne monitorowanie i nadal obowiązują zasady odległości, fixu GPS oraz dzwonienia. **Tryb obserwowania wyjazdu nigdy nie może wywołać połączenia.** Gdy system nie dostarcza nowych lokalizacji (lub ubije Foreground Service), uzbrojenie nie jest gwarantowane.

Lista wykrytych urządzeń zachowuje kolejność wykrycia (nowe są dopisywane na końcu), urządzenia bez nazwy są domyślnie ukryte. Status pokazuje, kiedy wybrane urządzenie było ostatnio słyszane.

## Aktualizacje z GitHub Releases (od 1.3.5)

Aplikacja sprawdza **najnowsze stabilne wydanie** w `malcerz/AndroidBrama` przy wejściu na ekran (odstęp co najmniej 6 godzin) i w tle przez WorkManager mniej więcej co 24 godziny, gdy jest Internet. Ustawienie „Sprawdzaj automatycznie” można wyłączyć. Dostępna aktualizacja jest sygnalizowana powiadomieniem Androida, o ile przyznano uprawnienie do powiadomień. Można także nacisnąć **Sprawdź teraz**.

Po naciśnięciu **Pobierz i zainstaluj** AutoBrama pobiera wyłącznie oficjalny, produkcyjny `AndroidBrama-vX.Y.Z.apk` z wydania (pomijając debug/prerelease), weryfikuje SHA-256 zgodny z metadanymi GitHub oraz uruchamia systemowy instalator Androida poprzez prywatny FileProvider. W Androidzie 8+ trzeba jednorazowo dopuścić instalowanie z tego źródła i **potwierdzić każdą instalację**; bez roota i uprawnień systemowych cicha instalacja nie jest dozwolona. Dotychczasowe ustawienia pozostają przy aktualizacji podpisanej **tym samym** kluczem developerskim. Nie usuwaj aplikacji przed aktualizacją. Brak lub błąd sumy kontrolnej blokuje instalację. Komunikacja sieciowa nie uruchamia automatyzacji bramy ani nie wywołuje połączeń telefonicznych.

## 💾 Eksport i import ustawień

W głównym ekranie wybierz **Eksport JSON**, aby zapisać plik `AndroidBrama-ustawienia.json` przez systemowy wybór dokumentu Android. **Import JSON** pozwala wybrać taki plik, sprawdza jego strukturę i zawartość, a przed zastąpieniem konfiguracji wymaga potwierdzenia.

W pliku przechowywane są ustawienia trzech bram: nazwy, numery, współrzędne, promienie aktywacji, histerezy poszczególnych bram, historyczne wartości karencji (ignorowane w nowej wersji), a także ustawienie automatyzacji, wymóg Android Auto oraz wybrane urządzenie BLE (adres, nazwa, wymóg). Nie zapisujemy zgód systemowych ani historii połączeń. **Plik zawiera prywatne dane – nie udostępniaj go publicznie.** Starsze pliki JSON bez pola histerezy są nadal obsługiwane i otrzymują domyślne 150 m. Starsze pliki zachowują kompatybilność, ale pole karencji i historyczna opcja Czekaj na GPS nie wpływają już na działanie: fix satelitarny jest teraz zawsze wymagany. Po imporcie włączenie automatyzacji może rozpocząć monitorowanie, jeśli system pozwoli uruchomić usługę.

## ⚠️ Android 11+ i ograniczenia systemowe

Przyznaj aplikacji dokładną lokalizację oraz (dla niezawodności przy ponownym uruchamianiu z tła) ustaw w uprawnieniach lokalizacji **Zezwalaj zawsze**. Android 12+ i nowsze systemy ograniczają startowanie usług GPS z tła; po ubiciu procesu przez system automatyczne wznowienie nadal może wymagać otwarcia aplikacji. Nie ma gwarancji działania połączenia GSM w każdej konfiguracji systemu i telefonu.

Automatyczne wybieranie numeru wykorzystuje `TelecomManager.placeCall`; poprawne zgłoszenie żądania **nie potwierdza**, że sieć GSM zestawiła połączenie. Zadbaj o uprawnienie `CALL_PHONE`, aktywną kartę SIM i przeprowadź test z zablokowanym ekranem oraz podłączonym Android Auto.

---

## 🔒 Wymagane uprawnienia

Aplikacja deklaruje w `AndroidManifest.xml` następujące uprawnienia:
- `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` – precyzyjny odczyt GPS do detekcji strefy bramy.
- `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_LOCATION` – działanie w tle z typem lokalizacji.
- `CALL_PHONE` – automatyczne wykonywanie połączenia telefonicznego pod numer bramy (`Intent.ACTION_CALL`).
- `POST_NOTIFICATIONS` – wyświetlanie stałego powiadomienia o stanie monitorowania (Android 13+).\n- `ACCESS_BACKGROUND_LOCATION` – opcjonalne uprawnienie do monitorowania i odzyskiwania usługi z tła (wymaga osobnego przyznania w ustawieniach).
- `INTERNET` & `ACCESS_NETWORK_STATE` – pobieranie kafelków mapy OpenStreetMap.

---

## 🚀 Kompilacja i uruchomienie

### Wymagania:
- **Android Studio** (Ladybug / Iguana lub nowszy)
- **JDK 17+** (zalecany wbudowany JBR Android Studio)
- **Android SDK:** `compileSdk 36`, `targetSdk 36`, `minSdk 26` (Android 8.0+)

### Budowanie z linii poleceń:

1. **Skompilowanie wersji debug i uruchomienie testów jednostkowych:**
   ```bash
   ./gradlew test assembleDebug
   ```

2. **Skompilowanie wersji Release (APK; obecnie podpisanej kluczem debug – tylko do testów):**
   ```bash
   ./gradlew assembleRelease
   ```
   Wygenerowany plik APK znajdziesz w: `app/build/outputs/apk/release/app-release.apk`

3. **Skompilowanie paczki Google Play Bundle (AAB):**
   ```bash
   ./gradlew bundleRelease
   ```
   Wygenerowany plik AAB znajdziesz w: `app/build/outputs/bundle/release/app-release.aab`

4. **Instalacja na urządzeniu / emulatorze przez ADB:**
   ```bash
   adb install -r app/build/outputs/apk/release/app-release.apk
   ```

---

## 🧪 Testowanie bez samochodu

1. Na ekranie głównym aplikacji upewnij się, że przełącznik **„Wymagaj Android Auto”** jest wyłączony.
2. Włącz główny przełącznik **„Automatyzacja otwierania bram”**.
3. Na pasku powiadomień pojawi się ikona usługi informująca o monitorowaniu strefy.
4. Możesz przetestować wjazd w strefę pieszo lub w emulatorze, wysyłając koordynaty GPS:
   ```bash
   adb emu geo fix <długość_geo> <szerokość_geo>
   ```

---

## 📄 Licencja

Projekt udostępniony na licencji MIT (lub dowolnej wybranej przez autora).
