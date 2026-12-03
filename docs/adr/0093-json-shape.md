# 0093: Opis kształtu (`Shape`) czytany makrem i dyskryminator typów zamkniętych

- Status: proponowana
- Data: 2026-12-03
- Task: COILIX-00024 (krok 2)
- Rozwija: 0072 (projekt JSON), 0075 (uchwyty JSON)

## Kontekst

ADR 0072 przewidział opis zmian kształtu (`Shape`) wspólny dla JSON i przyszłego GraphQL, z companionem `extends <Uchwyt>[A]` i `override lazy val shape`, oraz `TypeEncoding.Wrapped`/`Discriminator("type")` dla typów zamkniętych. Kryteria COILIX-00024 wymagają, żeby selektor nieistniejącego pola i niesymetryczny uchwyt były błędami kompilacji. Makro wyprowadzające uchwyt musiałoby wtedy znać opis w czasie kompilacji. Ciało obiektu, który dziedziczy po uchwycie, nie jest dostępne dla makra wywołanego w jego rodzicu, a wartość `val` jest znana dopiero w runtime.

Klienci REST często oczekują rodzaju przypadku w polu obok jego pól, a kod aplikacji chce mieć ten rodzaj jako typowaną wartość, np. enum, który posłuży też innym formatom. Makro nie widzi ciał klas przypadków (kompilator nie zachowuje ich drzew bez `-Yretain-trees`), widzi za to typy ich członków.

## Decyzja

- **`Shape[A]` w `common`** (`dev.coilix.common.shape`) to opis zmian jako zwykłe wywołania: `removeField(_.f)` i `removeField(_.f, readAs)`, `renameField(_.f, "nazwa")`, `addField("nazwa", A => V)`, `beforeEncode` i `afterDecode`. Wartość trzyma kroki jako dane (`ShapeStep`), ale formaty jej nie interpretują w runtime.
- **`ShapeReader`** w `common` czyta drzewo wywołań od `Shape[A]` w czasie kompilacji i daje `ShapeDescription` z nazwami pól i wyrażeniami funkcji do wstawienia w kod. Selektor musi wskazywać pole konstruktora wprost, a nazwy muszą być literałami. Opis trzymany w `val` albo budowany innym kodem to błąd kompilacji z podpowiedzią. Ten sam czytnik posłuży modułowi GraphQL.
- **Zamiast companiona dziedziczącego po uchwycie: `given` z `shaped`.** `JsonObject.shaped(Shape[A]...)`, `EncoderObject.shaped` i `DecoderObject.shaped` to makra z parametrem `inline`, więc widzą opis tak, jak go napisano. Companion daje uchwyt jako `given JsonObject[A] = JsonObject.shaped(...)`. To odstępstwo od składni z ADR 0072, wymuszone przez kontrole w czasie kompilacji.
- **Kontrole makra:** selektor spoza pól konstruktora, nazwa zapisywana dwa razy (po zmianie nazwy albo dodaniu pola) i pole usunięte z typu, który jest też czytany, bez wartości domyślnej, typu `Option`/`EditOption` albo `readAs`. Usunięte pole nie potrzebuje kodeka, więc kształt usuwa też `Secret` z zapisywanego typu. Kształt na typie zamkniętym, enumie i typie wartości to błąd kompilacji.
- **Typy zamknięte opisują adnotacje, a nie `Shape`** (zamiast `TypeEncoding` z ADR 0072), bo działają ze zwykłym `derives` i będą czytelne dla każdego formatu:
  - bez adnotacji: obiekt z jednym polem nazwanym od przypadku (`{"Electric":{...}}`), tak jak w ADR 0075;
  - `@Discriminator("type")` na traicie: pola przypadku z polem `type` nazywającym go (`{"type":"Electric",...}`, obiekt przypadku jako `{"type":"Portable"}`);
  - `@TypeName("electric", aliases = ...)` na przypadku zmienia jego nazwę w obu formach; aliasy przyjmuje tylko odczyt. To osobna adnotacja, a nie `@EnumName`, bo nazywa przypadek typu, a nie stałą enuma configu;
  - `@Discriminator` na abstrakcyjnym członku traitu bez parametrów: członek typu `String` albo enuma bez parametrów jest dyskryminatorem, a pole ma jego nazwę albo wartość adnotacji. Każdy przypadek podaje wartość w typie: `final val kind = "electric"` (typ stały) albo `val kind: Kind.Electric.type = Kind.Electric`. Wartość enuma zapisuje i czyta kodek enuma, więc obowiązują `@EnumName`, aliasy i `ignoreCase`.
- **Kontrole dyskryminatora:** brak nazwy pola na traicie, dyskryminator oznaczony dwa razy, członek innego typu niż `String` lub enum, przypadek bez wartości widocznej w typie (komunikat podaje gotową linię), powtórzona nazwa albo wartość, `@TypeName` obok typowanego dyskryminatora i pole przypadku o nazwie dyskryminatora to błędy kompilacji. Wartość enuma, której nie ma żaden przypadek, odrzuca odczyt z listą przypadków.

## Konsekwencje

- Zmiana kształtu nie wymaga osobnego typu odpowiedzi. Błędy opisu widać przy kompilacji, w miejscu opisu.
- Opisu nie da się złożyć z kawałków ani przekazać jako wartości. To cena kontroli w czasie kompilacji.
- `addField` i `beforeEncode` uchwyt tylko do odczytu pomija, a `afterDecode` uchwyt tylko do zapisu.
- Typowany dyskryminator z enumem wymaga jawnego typu singletonowego w każdym przypadku, bo kompilator poszerza typ `val kind = Kind.Electric` do `Kind`. W zamian rodzaj przypadku jest wartością w kodzie, sprawdzaną przy kompilacji.
