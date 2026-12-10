# Užrašai (NotesApp)

Paprasta Android užrašų programėlė, parašyta Kotlin kalba. Užrašus galima kurti, peržiūrėti,
redaguoti ir trinti. Jie saugomi **dviem būdais**: SQLite duomenų bazėje arba JSON faile. Abi
saugyklas galima **sinchronizuoti** tarpusavyje vienu mygtuko paspaudimu.

Projektas sukurtas kaip MIPT praktikos darbas #4. Visą kodą ir dokumentaciją sugeneravo AI
(žr. skyrių [Kaip projektas kurtas su AI](#kaip-projektas-kurtas-su-ai)).

---

## Turinys

- [Funkcijos](#funkcijos)
- [Naudojimo instrukcija](#naudojimo-instrukcija)
- [Reikalavimai](#reikalavimai)
- [Kaip atidaryti, sukompiliuoti ir paleisti](#kaip-atidaryti-sukompiliuoti-ir-paleisti)
- [Projekto struktūra](#projekto-struktūra)
- [Technologijos](#technologijos)
- [Kodo peržiūra (code review)](#kodo-peržiūra-code-review)
- [Kaip projektas kurtas su AI](#kaip-projektas-kurtas-su-ai)

---

## Funkcijos

### Užrašų valdymas (CRUD)

| Veiksmas | Kur | Kaip |
|---|---|---|
| **Sukurti** | Pagrindinis ekranas | Mygtukas **+** apačioje dešinėje atidaro ekraną „Naujas užrašas“ |
| **Peržiūrėti** | Pagrindinis ekranas → užrašas | Paspaudus užrašą sąraše, atidaromas jo peržiūros ekranas |
| **Redaguoti** | Peržiūros ekranas | Pieštuko piktograma („Redaguoti“) viršutinėje juostoje |
| **Ištrinti** | Peržiūros ekranas | Šiukšliadėžės piktograma („Ištrinti“); prieš trinant prašoma patvirtinimo |

Kiekvienas užrašas turi **pavadinimą**, **turinį** ir **paskutinio pakeitimo laiką**.
Sąraše užrašai rodomi nuo naujausio; prie kiekvieno nurodyta, prieš kiek laiko jis keistas
(pvz., „prieš 5 min.“). Peržiūros ekrane rodoma saugykla ir tiksli pakeitimo data bei laikas.

### Du saugojimo būdai ir jų pasirinkimas

| Saugykla | Kas tai | Kur saugoma įrenginyje |
|---|---|---|
| **SQLite** (pagrindinė, numatytoji) | Duomenų bazė `notes.db`, lentelė `notes` | Programėlės vidinėje atmintyje (`databases/notes.db`) |
| **JSON failas** (antrinė) | Tekstinis failas `notes.json` | Programėlės vidinėje atmintyje (`files/notes.json`) |

- Saugykla pasirenkama pagrindinio ekrano viršuje esančiu perjungikliu **„Saugojimo vieta: SQLite | JSON failas“**.
- Sąraše rodomi tik **pasirinktos** saugyklos užrašai; nauji užrašai, pakeitimai ir trynimai
  taip pat atliekami **tik** joje. Kūrimo / redagavimo ekrane parašyta, į kurią saugyklą bus
  išsaugota („Saugoma į: …“).
- Pasirinkimas įsimenamas (`SharedPreferences`), todėl po programėlės paleidimo iš naujo
  atidaroma ta pati saugykla.
- Abi saugyklos yra programėlės vidinėje atmintyje: kitos programėlės jų nemato, o ištrynus
  programėlę jos ištrinamos kartu.
- JSON failas įrašomas **atomiškai** (`AtomicFile`): nutrūkus įrašymui senas failas lieka
  nepažeistas. Jei failas sugadintas ir jo nepavyksta perskaityti, programėlė nelūžta:
  failas pervadinamas į `notes.json.corrupt-<laikas>` (duomenis galima atkurti ranka),
  o saugykla pradedama tuščia.

### Sinchronizacija

Viršutinėje juostoje esantis mygtukas **„Sinchronizuoti“** (rodyklių piktograma) suvienodina
abiejų saugyklų turinį. Sinchronizacija yra **dvikryptė** ir veikia nepriklausomai nuo to, kuri
saugykla šiuo metu pasirinkta.

**Kaip sprendžiami konfliktai.** Kiekvienas užrašas turi unikalų identifikatorių (UUID), todėl
tas pats užrašas atpažįstamas abiejose saugyklose. Kiekvienam identifikatoriui:

1. Jei užrašas yra tik vienoje saugykloje, jis nukopijuojamas į kitą.
2. Jei abiejose versijos sutampa, niekas nekeičiama.
3. Jei versijos skiriasi, **laimi ta, kurios paskutinio pakeitimo laikas (`updatedAt`) naujesnis**
   („last-write-wins“).
4. Jei pakeitimo laikas vienodas, o turinys skiriasi, laimi SQLite versija.

Po sinchronizacijos abiejose saugyklose yra lygiai tie patys duomenys. Ekrano apačioje
parodomas rezultatas, pvz.: *„Sinchronizuota: 2 → SQLite, 1 → failas. Iš viso užrašų: 7“*.

**Kaip sinchronizuojami trynimai.** Ištrintas užrašas iš karto nepašalinamas. Jis pažymimas kaip
ištrintas (*tombstone*), paslepiamas iš sąrašo, o jo pakeitimo laikas atnaujinamas. Per
sinchronizaciją ši žymė perduodama į kitą saugyklą kaip įprastas pakeitimas, todėl ištrintas
užrašas **neatsiranda iš naujo** („neprisikelia“) iš kitos saugyklos, kurioje jis dar buvo.

> **Svarbu.** Konfliktai sprendžiami pagal **įrenginio laikrodį**. Programėlė skirta vienam
> įrenginiui ir sinchronizuoja dvi vietines saugyklas; tai nėra sinchronizacija su serveriu ar
> kitais įrenginiais. Jei tas pats užrašas buvo pakeistas abiejose saugyklose, išliks tik
> naujesnis pakeitimas, o apie konfliktą atskirai nepranešama.

### Validacija

Išsaugoti užrašo nepavyks, jei:

- **pavadinimas** tuščias arba sudarytas vien iš tarpų → „Pavadinimas negali būti tuščias“;
- **turinys** tuščias arba sudarytas vien iš tarpų → „Turinys negali būti tuščias“.

Klaida rodoma po atitinkamu lauku ir dingsta, kai tik pradedama rašyti. Tarpai pavadinimo ir
turinio pradžioje bei pabaigoje išsaugant pašalinami. Kol redaguojamas užrašas įkeliamas, mygtukas
„Išsaugoti“ neaktyvus, o paspaudus jį dar kartą užrašas antrą kartą neišsaugomas.

Ilgio ribos laukams nėra (žr. [CODE_REVIEW.md](CODE_REVIEW.md), #4).

### Lokalizacija

Programėlė išversta į dvi kalbas:

| Kalba | Failas |
|---|---|
| Anglų (numatytoji) | `app/src/main/res/values/strings.xml` |
| Lietuvių | `app/src/main/res/values-lt/strings.xml` |

Kalba parenkama **automatiškai pagal įrenginio kalbą**: jei įrenginyje nustatyta lietuvių kalba,
rodomi lietuviški tekstai, kitu atveju – angliški. Programėlės pavadinimas taip pat lokalizuotas
(„Notes“ / „Užrašai“). Kode nėra „įkoduotų“ (hardcoded) tekstų – visi tekstai yra `strings.xml`.

**Kaip pridėti naują kalbą** (pvz., vokiečių):

1. Sukurkite aplanką `app/src/main/res/values-de/` (vietoj `de` – kalbos
   [ISO 639-1 kodas](https://en.wikipedia.org/wiki/List_of_ISO_639_language_codes)).
2. Nukopijuokite į jį `app/src/main/res/values/strings.xml`.
3. Išverskite kiekvieno `<string>` tekstą. **Nekeiskite** atributo `name` ir palikite vietos
   rezervavimo žymes (`%1$s`, `%2$d` ir pan.) bei `\n`.
4. Android Studio galite naudoti **Translations Editor** (atverkite `strings.xml` →
   *Open editor*): ten matyti, kurių vertimų trūksta.
5. Sukompiliuokite programėlę ir įrenginyje pakeiskite sistemos kalbą (arba Android 13+
   *Nustatymai → Programos → Užrašai → Kalba*).

Jei kurio nors teksto vertimo nėra, Android automatiškai parodys anglišką tekstą iš `values/`.

---

## Naudojimo instrukcija

1. **Paleiskite programėlę.** Atsidaro užrašų sąrašas. Jei užrašų dar nėra, rodomas pranešimas
   „Saugykloje „SQLite“ dar nėra užrašų. Spauskite +, kad sukurtumėte.“
2. **Pasirinkite saugyklą.** Viršuje esančiu perjungikliu pasirinkite **SQLite** arba
   **JSON failas**. Sąrašas iš karto persijungia į pasirinktos saugyklos užrašus.
3. **Sukurkite užrašą.** Spauskite **+**, įveskite pavadinimą ir turinį, spauskite
   **Išsaugoti**. Pasirodo pranešimas „Užrašas išsaugotas“, ir grįžtama į sąrašą.
4. **Peržiūrėkite užrašą.** Paspauskite užrašą sąraše. Matysite visą jo tekstą, saugyklą ir
   pakeitimo laiką.
5. **Redaguokite.** Peržiūros ekrane spauskite pieštuko piktogramą, pakeiskite tekstą ir
   spauskite **Išsaugoti**.
6. **Ištrinkite.** Peržiūros ekrane spauskite šiukšliadėžės piktogramą ir patvirtinkite
   **Ištrinti** (arba **Atšaukti**).
7. **Sinchronizuokite.** Pagrindiniame ekrane spauskite rodyklių piktogramą viršutinėje juostoje.
   Apačioje pasirodys, kiek užrašų nukopijuota į kiekvieną saugyklą. Persijungę į kitą saugyklą
   pamatysite tuos pačius užrašus.
8. **Grįžimas atgal.** Rodyklė „atgal“ viršutinėje juostoje arba sistemos mygtukas „Atgal“
   uždaro ekraną be išsaugojimo.

---

## Reikalavimai

| Komponentas | Versija |
|---|---|
| Android įrenginys / emuliatorius | **Android 7.0 (API 24)** arba naujesnis |
| Android Studio | Naujausia stabili versija, palaikanti **Android Gradle Plugin 9.4.1** |
| JDK | **17** arba naujesnis (tinka Android Studio pridedamas JBR) |
| Android SDK | **API 35** (compileSdk / targetSdk) |
| Gradle | **9.6.0** (atsisiunčiamas automatiškai per Gradle Wrapper) |
| Internetas | Reikalingas pirmam kompiliavimui (atsisiunčiamos priklausomybės) |

---

## Kaip atidaryti, sukompiliuoti ir paleisti

### Android Studio

1. Atsisiųskite projektą (`git clone` arba ZIP) ir išarchyvuokite.
2. Android Studio pasirinkite **File → Open** ir nurodykite aplanką `NotesApp`
   (tą, kuriame yra `settings.gradle.kts`).
3. Palaukite, kol baigsis **Gradle Sync**. Jei Android Studio pasiūlys įdiegti trūkstamą
   SDK (API 35), sutikite. `local.properties` su SDK keliu sukuriamas automatiškai.
4. Jei sinchronizacija praneša apie netinkamą JDK: **Settings → Build, Execution, Deployment →
   Build Tools → Gradle → Gradle JDK** pasirinkite JDK 17+ (pvz., *jbr-17* arba *jbr-21*).
5. Sukurkite emuliatorių (**Device Manager → Create Virtual Device**, API 24+) arba prijunkite
   telefoną su įjungtu **USB debugging**.
6. Pasirinkite konfigūraciją **app** ir spauskite **Run ▶** (`Shift+F10`).

### Komandinė eilutė

Projekto aplanke (`NotesApp`):

```powershell
.\gradlew.bat assembleDebug
```

Sukompiliuotas APK: `app/build/outputs/apk/debug/app-debug.apk`.
Įdiegti į prijungtą įrenginį ar paleistą emuliatorių:

```powershell
.\gradlew.bat installDebug
```

macOS / Linux sistemose naudokite `./gradlew` vietoj `.\gradlew.bat`. Reikia, kad būtų nustatytas
`JAVA_HOME` (JDK 17+) ir `ANDROID_HOME` arba `local.properties` su `sdk.dir`.

---

## Projekto struktūra

```
NotesApp/
├── build.gradle.kts              # Šakninis Gradle failas (AGP 9.4.1)
├── settings.gradle.kts           # Modulių ir repozitorijų nustatymai
├── gradle.properties
├── gradlew, gradlew.bat, gradle/ # Gradle Wrapper (Gradle 9.6.0)
├── CODE_REVIEW.md                # Kodo peržiūros ataskaita
├── README.md                     # Šis failas
└── app/
    ├── build.gradle.kts          # Programėlės modulis: SDK versijos, priklausomybės
    └── src/main/
        ├── AndroidManifest.xml   # 3 Activity aprašymai
        ├── java/lt/mipt/notes/
        │   ├── data/             # Duomenų sluoksnis
        │   │   ├── Note.kt                    # Užrašo modelis (UUID, pavadinimas, turinys, updatedAt, deleted)
        │   │   ├── NoteRepository.kt          # Bendras saugyklų interfeisas
        │   │   ├── SqliteNoteRepository.kt    # SQLite saugykla
        │   │   ├── NotesDbHelper.kt           # SQLite lentelės kūrimas, vienas helperis procesui
        │   │   ├── JsonFileNoteRepository.kt  # JSON failo saugykla (AtomicFile)
        │   │   ├── StorageType.kt             # SQLITE / FILE
        │   │   ├── RepositoryProvider.kt      # Saugyklos kūrimas ir pasirinkimo įsiminimas
        │   │   ├── SyncManager.kt             # Dvikryptė sinchronizacija
        │   │   └── NoteValidator.kt           # Įvesties validacija
        │   └── ui/               # Vartotojo sąsaja
        │       ├── MainActivity.kt            # Sąrašas, saugyklos perjungiklis, sinchronizacija, „+“
        │       ├── NoteDetailActivity.kt      # Peržiūra, redagavimas, trynimas
        │       ├── NoteEditActivity.kt        # Kūrimas / redagavimas su validacija
        │       ├── NotesAdapter.kt            # RecyclerView adapteris
        │       ├── Extras.kt, StorageLabels.kt, Insets.kt  # Pagalbinės funkcijos
        └── res/
            ├── layout/           # Ekranų išdėstymai (activity_*.xml, item_note.xml)
            ├── menu/             # Viršutinės juostos meniu
            ├── drawable/         # Vektorinės piktogramos
            ├── values/           # Angliški tekstai, tema
            └── values-lt/        # Lietuviški tekstai
```

**Architektūra trumpai.** Abi saugyklos realizuoja tą patį `NoteRepository` interfeisą, todėl
ekranai ir `SyncManager` nepriklauso nuo konkrečios saugyklos. Visos duomenų bazės ir failo
operacijos vykdomos fone (`lifecycleScope` + `Dispatchers.IO`), kad sąsaja nestrigtų.

---

## Technologijos

- **Kotlin**, Android SDK (minSdk 24, compileSdk / targetSdk 35), Java 17
- **Android Gradle Plugin 9.4.1**, **Gradle 9.6.0** (Kotlin DSL)
- **SQLite** (`SQLiteOpenHelper`) – pagrindinė saugykla
- **org.json** + **AndroidX `AtomicFile`** – JSON failo saugykla
- **Kotlin Coroutines** per `androidx.lifecycle:lifecycle-runtime-ktx` (`lifecycleScope`)
- **AndroidX**: AppCompat, Core KTX, RecyclerView (`ListAdapter` + `DiffUtil`), ConstraintLayout
- **Material Components** (Material 3 `DayNight` tema – šviesus / tamsus režimas pagal sistemą, `MaterialButtonToggleGroup`,
  `FloatingActionButton`, `TextInputLayout`, `Snackbar`, `MaterialAlertDialog`)
- **ViewBinding**, edge-to-edge rodymas
- `SharedPreferences` – pasirinktos saugyklos įsiminimas

---

## Kodo peržiūra (code review)

Išsami kodo peržiūra pateikta faile **[CODE_REVIEW.md](CODE_REVIEW.md)**. Joje rasta 14 pastabų
(nuo kritinių iki žemo prioriteto). Pagal ją jau ištaisyta:

- sugadintas JSON failas nebenumeta programėlės, failas įrašomas atomiškai (#1);
- visos duomenų bazės ir failo operacijos perkeltos iš UI gijos į foną (#2);
- naudojamas vienas bendras SQLite helperis (#3).

Kiti radiniai (pvz., nėra ilgio ribos, nėra unit testų, `onUpgrade` ištrina duomenis) palikti
kaip žinomi apribojimai ir aprašyti ataskaitoje.

---

## Kaip projektas kurtas su AI

Projektas sukurtas naudojant AI asistentą (**Claude Code**). Pagal užduoties reikalavimus kodas
rankomis nebuvo rašomas ar redaguojamas, o skirtingi darbo etapai atlikti **atskirose AI
sesijose**, kad kiekviename etape AI dirbtų „šviežia galva“ ir netikrintų pats savęs:

| Etapas | Sesija | Rezultatas |
|---|---|---|
| **Kodo generavimas** | Pagrindinė sesija | Visas Android projektas: 3 ekranai, dvi saugyklos, sinchronizacija, validacija, EN / LT lokalizacija |
| **Kodo peržiūra (review)** | Atskira sesija | `CODE_REVIEW.md` ir pagal jį įgyvendinti svarbiausi pataisymai (#1–#3); patikrinta, kad projektas kompiliuojasi (`assembleDebug`) |
| **Dokumentacija** | Atskira sesija | Šis `README.md`, parašytas perskaičius kodą ir `CODE_REVIEW.md` |
| **Versijų kontrolė (git)** | Atskira sesija | Git repozitorija, commit'ai ir įkėlimas į GitHub repozitoriją `mipt-5` |

Žmogaus vaidmuo – formuluoti užduotis AI, peržiūrėti rezultatus ir priimti sprendimus.
