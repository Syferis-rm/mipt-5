# NotesApp – Code Review

Code review atliktas **atskiroje AI sesijoje** (ne toje, kuri generavo kodą).
Peržiūrėta: visi `app/src/main/java/lt/mipt/notes/**` failai, `app/src/main/res/**`,
`AndroidManifest.xml`, `build.gradle.kts`, `app/build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`.

Kritiškumo skalė: **Kritinė** (programėlė lūžta arba prarandami duomenys) → **Aukšta** → **Vidutinė** → **Žema**.

> Eilučių numeriai: neįgyvendintiems radiniams nurodyta dabartinė kodo eilutė;
> įgyvendintiems (✅) nurodyta eilutė **prieš** pakeitimą.

## Santrauka

| # | Kritiškumas | Failas:eilutė | Problema | Būsena |
|---|---|---|---|---|
| 1 | Kritinė | `data/JsonFileNoteRepository.kt:36-51`, `:66-71` | Sugadintas JSON numeta programėlę (ir gali užstrigti „crash loop“); neatomiškas įrašymas gali prarasti failą | ✅ **Įgyvendinta** |
| 2 | Aukšta | `ui/MainActivity.kt:68, 88-96`; `ui/NoteDetailActivity.kt:40, 86`; `ui/NoteEditActivity.kt:34, 64` | Visos DB / failų operacijos vykdomos pagrindinėje (UI) gijoje | ✅ **Įgyvendinta** |
| 3 | Vidutinė | `data/RepositoryProvider.kt:11-14`, `data/SqliteNoteRepository.kt:17` | Kiekvienas `get()` kuria naują `NotesDbHelper`, kuris niekada neuždaromas | ✅ Įgyvendinta kartu su #2 |
| 4 | Vidutinė | `data/NoteValidator.kt:8-11`, `res/layout/activity_note_edit.xml:37-58` | Nėra ilgio ribos; >2 MB užrašas SQLite'e nebeperskaitomas | ❌ |
| 5 | Vidutinė | `data/NotesDbHelper.kt:24-27` | `onUpgrade` ištrina lentelę – pakėlus `DB_VERSION` dings visi užrašai | ❌ |
| 6 | Vidutinė | `ui/NoteEditActivity.kt:74-75` | Jei redaguojamas užrašas nerastas (pvz., ištrintas sinchronizacijos metu), tyliai sukuriamas **naujas** užrašas | ❌ |
| 7 | Vidutinė | visas projektas | Nėra jokių unit testų (`NoteValidator`, `SyncManager` lengvai testuojami be Android) | ❌ |
| 8 | Žema | `data/SyncManager.kt:25-38` | „Last-write-wins“ pagal įrenginio laikrodį; esant vienodam `updatedAt` ir skirtingam turiniui, nepranešant laimi SQLite | ❌ |
| 9 | Žema | `data/SqliteNoteRepository.kt:47` | `db.insert()` grąžina -1 klaidos atveju, bet rezultatas ignoruojamas | ❌ |
| 10 | Žema | `ui/NoteDetailActivity.kt:93`, `ui/NoteEditActivity.kt:78` | Įrašymo / trynimo klaida (pvz., pilnas diskas) nėra pagaunama ir parodoma vartotojui | ❌ |
| 11 | Žema | `data/JsonFileNoteRepository.kt` | Kiekvienas `save`/`delete`/`getById` perskaito ir perrašo visą failą (O(n)) | ❌ |
| 12 | Žema | `AndroidManifest.xml:5` | `allowBackup="true"` be `dataExtractionRules` / `fullBackupContent` – neaišku, kas atsarginėse kopijose | ❌ |
| 13 | Žema | `ui/Insets.kt:11` + `AndroidManifest.xml:28` | `ime()` įtraukos ir `adjustResize` kartu – senesniuose Android klaviatūros tarpas gali būti dvigubas | ❌ |
| 14 | Žema | `app/build.gradle.kts:19` | Release build'e `isMinifyEnabled = false` | ❌ |

---

## Detalūs radiniai

### 1. [Kritinė] Sugadintas JSON failas numeta programėlę; neatomiškas įrašymas — ✅ ĮGYVENDINTA

**Kur:** `data/JsonFileNoteRepository.kt:36-51` (`readAll`), `:66-71` (`writeAll`).

**Problema:**
- `readAll()` kviečia `JSONArray(text)` / `getString(...)` be `try/catch`. Jei `notes.json` sugadintas (nutrūkęs įrašymas, ranka redaguotas failas, trūksta rakto), metamas `JSONException`.
  `MainActivity.onResume()` → `loadNotes()` → `getAll()` jo nepagauna, todėl programėlė lūžta.
- Pasirinkta saugykla išsaugoma `SharedPreferences`, todėl po kiekvieno paleidimo vėl atidaromas tas pats failas. Gaunamas **nuolatinis lūžimas paleidžiant** („crash loop“), o vartotojas net negali perjungti atgal į SQLite.
- `writeAll()` atsarginis kelias `file.delete(); tmp.renameTo(file)`: jei antras `renameTo` nepavyksta, senas failas jau ištrintas, todėl **prarandami visi duomenys**. Be to, nėra `fsync`, tad dingus maitinimui failas gali likti tuščias.
- `@Synchronized` saugo tik vieną egzempliorių, o `RepositoryProvider.get()` kiekvieną kartą kuria naują, todėl užraktas realiai nieko nesaugo.

**Kaip ištaisyta:**
- Įrašymas per `androidx.core.util.AtomicFile`: `startWrite()` → `finishWrite()` (fsync ir atominis pervadinimas), o klaidos atveju `failWrite()`. Senas failas lieka nepaliestas. `readFully()` pats atkuria ankstesnę versiją, jei įrašymas buvo nutrauktas.
- `readAll()` pagauna `JSONException`: sugadintas failas **neištrinamas**, o pervadinamas į `notes.json.corrupt-<laikas>` (duomenis galima atkurti ranka), įrašomas `Log.w`, ir saugykla pradedama tuščia. Programėlė nebelūžta.
- Tuščiu sąrašu laikomas tik `FileNotFoundException` (failo dar nėra). Kitos `IOException` metamos toliau, kad laikina skaitymo klaida nesukeltų `save()`, kuris perrašytų failą vien naujuoju užrašu.
- Vienas bendras `LOCK` (companion object) visiems egzemplioriams; po juo vyksta ir skaitymas, ir rašymas.

### 2. [Aukšta] DB ir failų operacijos pagrindinėje gijoje — ✅ ĮGYVENDINTA

**Kur (prieš pakeitimą):** `ui/MainActivity.kt:68` (`getAll`), `:88-96` (`sync`); `ui/NoteDetailActivity.kt:40` (`getById`), `:86` (`delete`); `ui/NoteEditActivity.kt:34` (`getById`), `:64` (`save`).

**Problema:** SQLite užklausos, JSON failo skaitymas / rašymas ir ypač sinchronizacija (dvi pilnos saugyklos perrašymo operacijos) vykdomi UI gijoje. Kai užrašų daug arba diskas lėtas, UI stringa, o galiausiai gaunamas ANR („Application Not Responding“). Tai prieštarauja Android gairėms (`StrictMode` tai fiksuotų).

**Kaip ištaisyta:**
- Pridėta priklausomybė `androidx.lifecycle:lifecycle-runtime-ktx:2.8.7` (`lifecycleScope` ir korutinos).
- Visos saugyklos operacijos vykdomos per `lifecycleScope.launch { withContext(Dispatchers.IO) { ... } }`; UI atnaujinamas pagrindinėje gijoje. Kai Activity sunaikinama, korutina automatiškai atšaukiama.
- `MainActivity`: naujas `loadNotes()` atšaukia ankstesnį nebaigtą įkėlimą (`loadJob`), todėl greitai perjungiant saugyklą senas rezultatas neperrašo naujo. Įkėlimo klaida rodoma Snackbar'e (`load_failed`, EN + LT), o ne numeta programėlę. Pakartotiniai „Sinchronizuoti“ paspaudimai, kol sinchronizacija vyksta, ignoruojami.
- `NoteEditActivity`: kol redaguojamas užrašas įkeliamas, mygtukas „Išsaugoti“ išjungtas, kad redagavimas netaptų naujo užrašo kūrimu. Paspaudus jis vėl išjungiamas, tad dvigubas paspaudimas nebesukuria dviejų užrašų.
- `NoteDetailActivity`: skaitymas `onResume` ir trynimas vyksta fone.

### 3. [Vidutinė] Naujas `NotesDbHelper` kiekvienam `RepositoryProvider.get()` — ✅ įgyvendinta kartu su #2

**Problema:** kiekvienas `get()` sukuria naują `SqliteNoteRepository` su nauju `SQLiteOpenHelper`, kuris niekada neuždaromas. Atsiranda keli connection pool'ai tam pačiam failui, „leaked SQLiteConnection“ įspėjimai ir, kai rašoma iš kelių gijų (o po #2 taip ir yra), galima `SQLiteDatabaseLockedException`.

**Kaip ištaisyta:** `NotesDbHelper` konstruktorius tapo `private`, pridėtas thread-safe `getInstance(context)` (vienas helperis procesui, `applicationContext`). Toks helperis gyvena visą procesą ir uždaryti jo nereikia (tai rekomenduojamas Android modelis). Šis pakeitimas atliktas kartu su #2, nes be jo #2 sukurtų lygiagretaus rašymo riziką.

### 4. [Vidutinė] Validacija be ilgio ribos
`NoteValidator` tikrina tik tuštumą. Android `CursorWindow` riba yra ~2 MB eilutei: įklijavus labai ilgą tekstą, įrašymas pavyksta, bet `query()` meta `SQLiteBlobTooBigException`, ir užrašų sąrašo nebeįmanoma atidaryti. JSON saugykloje didelis failas perrašomas kiekvieno `save` metu.
**Pasiūlymas:** `NoteValidator` pridėti `TITLE_TOO_LONG` (pvz., 200 simbolių) ir `CONTENT_TOO_LONG` (pvz., 100 000), o XML pridėti `app:counterEnabled="true"`, `app:counterMaxLength` ir `android:maxLength`. Klaidų tekstus pridėti EN ir LT kalbomis.

### 5. [Vidutinė] `onUpgrade` ištrina duomenis
`DROP TABLE` ir `onCreate` tinka tik kūrimo metu. Pirmą kartą pakėlus `DB_VERSION`, visi vartotojo užrašai būtų ištrinti.
**Pasiūlymas:** rašyti inkrementines migracijas (`if (oldVersion < 2) ALTER TABLE ...`) arba pereiti prie Room su `Migration`.

### 6. [Vidutinė] Redaguojamas, bet nerastas užrašas tampa nauju
Jei `getById` grąžina `null` (užrašas ištrintas kitame lange ar sinchronizacijos metu), `save()` sukuria naują užrašą su nauju UUID.
**Pasiūlymas:** kai `NOTE_ID` perduotas, bet užrašas nerastas, parodyti `note_not_found` ir uždaryti ekraną.

### 7. [Vidutinė] Nėra testų
`NoteValidator` ir `SyncManager` yra gryna Kotlin logika, kurią lengva testuoti (pvz., `FakeNoteRepository` atmintyje).
**Pasiūlymas:** pridėti `testImplementation("junit:junit:4.13.2")` ir testus: tuščias / tarpų pavadinimas; sinchronizacija, kai užrašas yra tik vienoje pusėje; naujesnis `updatedAt` laimi; tombstone prasiskverbia į abi puses.

### 8. [Žema] Sinchronizacijos konfliktai
Lyginama tik pagal `updatedAt` (įrenginio laikrodis). Esant vienodam laikui ir skirtingam turiniui, tyliai laimi SQLite, o skaičiuojamas „→ failas“ pakeitimas. Vienam įrenginiui to pakanka; tai reikėtų dokumentuoti README.

### 9. [Žema] Ignoruojamas `insert()` rezultatas
`replaceAll` naudoja `db.insert`, kuris klaidos atveju grąžina -1, o ne meta išimtį.
**Pasiūlymas:** naudoti `insertOrThrow`, kad transakcija būtų atšaukta ir sinchronizacija praneštų apie klaidą.

### 10. [Žema] Nepagautos įrašymo / trynimo klaidos
`save` ir `delete` korutinose neturi `try/catch`. Prieš pakeitimą buvo taip pat, tik klaida įvykdavo UI gijoje.
**Pasiūlymas:** pagauti `Exception` ir parodyti Toast / Snackbar, neuždarant ekrano, kad vartotojas neprarastų įvesto teksto.

### 11. [Žema] JSON saugyklos našumas
Kiekviena operacija perskaito ir perrašo visą failą. Mokomajam projektui tai priimtina, bet verta paminėti.

### 12–14. [Žema] Konfigūracija
- `allowBackup="true"` be taisyklių: verta aiškiai nurodyti `android:dataExtractionRules` (API 31+) ir `fullBackupContent`.
- `Insets.kt` prideda `ime()` padding, o `NoteEditActivity` taip pat turi `adjustResize`. Su `enableEdgeToEdge` API 30+ tai veikia, bet senesniuose įrenginiuose reikėtų patikrinti, ar tarpas nėra dvigubas.
- `isMinifyEnabled = false` release build'e: APK didesnis, kodas neobfuskuotas.

### Kas gerai
- Aiškus `NoteRepository` interfeisas: abi saugyklos keičiamos viena kita, o `SyncManager` nepriklauso nuo konkrečios realizacijos.
- Tombstone trynimas teisingai neleidžia ištrintiems užrašams „prisikelti“ po sinchronizacijos.
- SQL užklausose naudojami parametrai (`?`), todėl SQL injekcija negalima.
- `ViewBinding`, `ListAdapter` + `DiffUtil`, edge-to-edge ir pilnas EN / LT lokalizavimas (nėra hardcoded tekstų).
- UUID identifikatoriai leidžia tą patį užrašą atpažinti abiejose saugyklose.

---

## Įgyvendinti pakeitimai (santrauka)

| Pakeitimas | Pakeisti failai |
|---|---|
| #1 JSON atsparumas ir atominis įrašymas | `data/JsonFileNoteRepository.kt` |
| #2 I/O fone (+ #3 bendras DB helperis) | `app/build.gradle.kts`, `ui/MainActivity.kt`, `ui/NoteDetailActivity.kt`, `ui/NoteEditActivity.kt`, `data/NotesDbHelper.kt`, `data/SqliteNoteRepository.kt`, `res/values/strings.xml`, `res/values-lt/strings.xml` |

**Patikra:** `./gradlew assembleDebug` (JBR iš Android Studio, Gradle 9.6.0, AGP 9.4.1): **BUILD SUCCESSFUL**, be Kotlin įspėjimų.
Programėlė emuliatoriuje / įrenginyje po pakeitimų **nebuvo** paleista, o unit testų projekte nėra (žr. #7).
