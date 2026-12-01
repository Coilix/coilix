# COILIX-00024: Serializacja JSON: uchwyty, opis kształtu i most do HTTP

> Projekt uzgodniony z opiekunem 2026-12-01 (ADR 0072). Zachowuje tradycję uchwytów z implicits (`EncoderObject`, `DecoderObject`, `JsonObject`, `ValueObject`), a opis zmian kształtu jest wspólny dla JSON i GraphQL (COILIX-00025).

## Cel

Typ dostaje jeden uchwyt odpowiadający temu, czego potrzebuje, zamiast osobnych instancji encodera, decodera i typów GraphQL. Uchwyt rozkłada się na wszystkie potrzebne `given` (także dla `Option`, `List` i `Seq`). Zmiany kształtu (usunięte, przemianowane albo dodane pole) opisuje się raz, sprawdza makrem i działają we wszystkim, co uchwyt daje.

## Stan obecny

- `@ValueType`, `@Enumerated`, `EditOption` i `Secret` są w rdzeniu (COILIX-00022), bez integracji z żadną biblioteką JSON.
- Implicits (`org.optimus.marshaling.value`) ma hierarchię `EncoderObject`/`DecoderObject` → `JsonObject`, `InputObject`/`OutputObject` (Sangria) → `ValueObject`, companion `extends …` z `lazy val valueOps = ValueOps.derive()()()`, `AnyValObject` dla typów wartości, kodeki `EditOption` (`null` = bez zmiany, `{"value": null}` = wyczyść, `{"value": x}` = ustaw) i `EncodingSupport`/`DecodingSupport` na polach jako stringach, osobno dla JSON i Sangrii.

## Zakres

### 1. Uchwyty

| Potrzeba | Uchwyt | Moduł |
|---|---|---|
| tylko wysyłany | `EncoderObject` | `json` |
| tylko przyjmowany | `DecoderObject` | `json` |
| w obie strony | `JsonObject` | `json` |
| GraphQL wejście | `InputObject` (decoder + typ wejściowy) | GraphQL (COILIX-00025) |
| GraphQL wyjście | `OutputObject` (encoder + typ wyjściowy) | GraphQL (COILIX-00025) |
| wszystko | `ValueObject` | GraphQL (COILIX-00025) |

```scala
case class Person(name: String, age: Int) derives JsonObject

case class Vehicle(vin: Vin, internalId: Long, registeredAt: Instant)

object Vehicle extends JsonObject[Vehicle] {
  override lazy val shape = Shape[Vehicle]
    .removeField(_.internalId)
    .renameField(_.registeredAt, "since")
}
```

- Domyślnie `derives <Uchwyt>` bez companiona. Gdy trzeba zmienić kształt, companion `extends <Uchwyt>[A]` z `shape`.
- Moduł `json` stoi na circe (jak implicits i bulldozer, a Sangria też na nim stoi).

### 2. Typy rdzenia

- `@ValueType`: kodek z jedynego pola, bez companiona.
- `@Enumerated`: kodek po nazwie przypadku.
- `EditOption[T]`: format z implicits; brak pola też znaczy „bez zmiany”.
- `Secret`: tylko decoder. Kodowanie typu z polem `Secret` to błąd kompilacji z podpowiedzią (usuń pole przez `Shape` albo użyj osobnego typu odpowiedzi).

### 3. Opis kształtu (`Shape`)

- `removeField(_.f)`, `renameField(_.f, "nazwa")`, `addField("nazwa", stała albo A => V)`, `beforeEncode(A => A)`, `afterDecode(A => A)`.
- Pola wskazuje się selektorem `_.field` sprawdzanym makrem; string tylko dla pól, których klasa nie ma.
- Symetria: gdy uchwyt dekoduje, a pole usunięto albo przemianowano przy kodowaniu, makro wymaga wartości domyślnej, `Option`/`EditOption` albo uzupełnienia. Inaczej błąd kompilacji.
- `Shape` leży w `common` (bez zależności), bo czytają go `json` i moduł GraphQL, które nie mogą zależeć od siebie.

### 4. Sealed traity

`TypeEncoding.Wrapped` (domyślnie, `{"Electric": {...}}`, odpowiada `@oneOf` w GraphQL) i `TypeEncoding.Discriminator("type")` dla klientów REST.

### 5. Most do HTTP (`web-circe`)

`BodyReader`/`BodyWriter` dla `application/json` z uchwytów; błędy dekodowania jako 400 Problem Details ze ścieżką pola. `@implicitNotFound` podpowiada uchwyt.

## Proponowany projekt

| Moduł | Poziom | Zawartość |
|---|---|---|
| `common` | rdzeń | `Shape`, makro selektora pól, `TypeEncoding` |
| `json` | funkcja | uchwyty `EncoderObject`, `DecoderObject`, `JsonObject` na circe, kodeki typów rdzenia |
| `web-circe` | integracja (`web`, `json`) | most do HTTP |

## Kroki (osobne PR-y)

1. Uchwyty `EncoderObject`/`DecoderObject`/`JsonObject` przez `derives`, kodeki typów rdzenia z pkt 2 i most `web-circe` (krok 2 COILIX-00023). Zrobione (ADR 0075); sealed traity w formie `Wrapped` już w tym kroku.
2. `Shape` z companionem `extends <Uchwyt>[A]` i sprawdzaniem symetrii, sealed traity w obu strategiach.

## Kryteria akceptacji

1. Case class z `derives JsonObject` z polami `@ValueType`, `@Enumerated` i `EditOption` koduje się i dekoduje bez dodatkowego kodu.
2. `derives EncoderObject` daje tylko encoder, a próba dekodowania jest błędem kompilacji.
3. Typ z polem `Secret` nie daje się zakodować (błąd kompilacji), a daje się zdekodować.
4. `removeField`, `renameField`, `addField`, `beforeEncode`, `afterDecode` działają; selektor nieistniejącego pola i niesymetryczny uchwyt dają błąd kompilacji.
5. Endpoint z COILIX-00023 przyjmuje i zwraca JSON przez `web-circe`.
6. Licencje nowych zależności przechodzą `sbt checkLicenses`.

## Poza zakresem

- Uchwyty GraphQL (`InputObject`, `OutputObject`, `ValueObject`) w COILIX-00025.
- Biblioteki JSON inne niż circe, mapowanie kolumn bazy danych.

## Ryzyka i otwarte pytania

- `given` dla każdego typu z `@ValueType`: potwierdzić, że kompilator po cichu odrzuca kandydata bez adnotacji.
- Zakres przeniesienia makr z implicits (`OxMacro`): które części są ogólne, a które związane z Sangrią.
