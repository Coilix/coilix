# COILIX-00038: Protobuf w rdzeniu

> Pomysł opiekuna z 2026-11-30: protobuf jest w implicits i w bulldozerze, warto mieć go w Coilix, a komunikację klastra oprzeć na gRPC.

## Cel

- Jeden kodek binarny dla całego frameworka: wywołania między replikami, wiadomości na tematach Kafki, później web.
- Format zgodny z protobuf, żeby repliki różnych wersji rozumiały się w trakcie rolling update, żeby wiadomości z tematów Kafki bulldozera dało się czytać po migracji i żeby usługi w innych językach dostały pliki `.proto`.

## Stan obecny

- implicits mają `marshaling/proto` na bibliotece `zero-deps/proto`: `ProtoObject[T]` w obiekcie towarzyszącym, `@N(numer)` na polach, `@SchemaVersion`, `ProtoEnum` na enumach numerowanych, generator plików `.proto` i rejestr `ProtoObjectRegistry`.
- Bulldozer używa tego w wiadomościach Kafki (`EntityChangeEvent`, `MutationRequest`, nagłówki tematów, `ProtoProducerFlow`) i trzyma pliki `.proto` w `application/src/main/resources/proto`.
- Coilix miał w #134 `ClusterCodec` bez nazw i numerów pól, który wymagał identycznych typów na wszystkich replikach.

## Zakres

1. `ProtoCodec[A]` w `common` (`dev.coilix.common.proto`): własna implementacja formatu protobuf bez zależności (varint, zigzag nie jest potrzebny dla `int32`/`int64`, fixed32/64, pola z długością), pomijanie nieznanych pól, wartości domyślne brakujących pól, pola `optional`, `repeated` (packed dla liczb, czytane też niepakowane) i `map`.
2. `@ProtoNumber(n)` na parametrach case class i przypadkach enumów, czytane makrem w czasie kompilacji; brak, powtórzenie albo numer spoza zakresu protobuf zatrzymuje kompilację.
3. `derives ProtoCodec`: case class → wiadomość, enum bez pól → enum protobuf, enum z polami → wiadomość z `oneof`.
4. Typy gotowe: liczby, `Boolean`, `String`, `IArray[Byte]`, `Unit` (`Empty`), `UUID` i `BigDecimal` jako tekst, `Instant` i `FiniteDuration` jako `Timestamp` i `Duration`.
5. `ProtoFile.render(pakiet, kodeki*)` pisze plik `proto3`.
6. `ClusterEndpoint` na `ProtoCodec` zamiast `ClusterCodec`, `TopicCodec.proto` dla Kafki, demo (`CheckInAnnouncement` na temacie `workshop.check-ins`), przewodnik „Protobuf”.

## Poza zakresem

- Generowanie kodu Scali z plików `.proto` (kierunek odwrotny). Jeśli będzie potrzebne do wiadomości z obcych usług, osobny task.
- Wersje schematu (`@SchemaVersion` z implicits): numery pól wystarczają do zgodności wstecznej, a wersja aplikacji jest w `Member.version`.
- Transport gRPC klastra: moduł `cluster-grpc` w COILIX-00027.

## Kryteria akceptacji

1. Bajty przykładów z przewodnika kodowania protobuf (`150` w polu 1, tekst w polu 2, packed w polu 4, `-1` jako `int32`) zgadzają się co do bajtu.
2. Wiadomość z nowym polem czyta się starą wersją i odwrotnie.
3. Brak numeru pola zatrzymuje kompilację z nazwą pola i typu.

## Status

Zrobiony w PR z ADR 0065.
