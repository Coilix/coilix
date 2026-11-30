# 0065: Kodek protobuf w rdzeniu

- Status: proponowana
- Data: 2026-11-30
- Task: COILIX-00038
- Zastępuje: część ADR 0064 o `ClusterCodec`
- Rozwija: 0059 (kodeki tematów Kafki), 0064 (wywołania między replikami)

## Kontekst

`ClusterCodec` z ADR 0064 zapisywał pola po kolei, bez nazw i numerów, więc wszystkie repliki musiały mieć identyczne typy. W trakcie rolling update stara i nowa wersja się nie rozumieją. Implicits i bulldozer używają protobuf (biblioteka `zero-deps/proto`, numery pól z `@N`, pliki `.proto`), a bulldozer zapisuje w nim wiadomości Kafki, które po migracji na Coilix trzeba dalej czytać. Opiekun chce mieć protobuf w projekcie i transport klastra na gRPC, a stack będzie miał operatora z podami API i podami procesorów, które rozmawiają ze sobą.

## Decyzja

- **`ProtoCodec[A]` w `common`**, pakiet `dev.coilix.common.proto`, bo korzystają z niego `cluster` (rdzeń), `kafka` i później `web`. Format to protobuf: pola z numerem i typem w drucie, liczby jako varint, tekst, bajty i wiadomości z długością, `double`/`float` stałej długości. Własna implementacja bez zależności (format jest prosty i stabilny), więc rdzeń nie dostaje biblioteki zewnętrznej. Z implicits przenosimy koncepcje (numery pól w adnotacji, generator `.proto`), nie kod ani `zero-deps/proto`.
- **`@ProtoNumber(n)`** na parametrach case class i przypadkach enumów (adnotacja Scali, bo `common` nie widzi `02_annotations`). Makro czyta numery w czasie kompilacji i zatrzymuje ją, gdy numeru brakuje, powtarza się albo wychodzi poza zakres protobuf (1…536870911 bez 19000…19999).
- **Wyprowadzanie przez `derives ProtoCodec`**: case class → wiadomość, enum bez pól → enum protobuf (wartość brakującego pola to przypadek o numerze 0, inaczej pole jest wymagane), enum z polami → wiadomość z `oneof`. Bez rejestru i obiektów towarzyszących jak `ProtoObject` w implicits.
- **Zgodność wersji** jak w protobuf: nieznane pola są pomijane, brakujące dostają wartość domyślną (`0`, `""`, `false`, `None`, pusta lista, pusta mapa). Brak wiadomości albo enuma bez wartości 0 to błąd ze ścieżką pola (`Holder.line: missing`). Pole `repeated` z liczbami jest pisane jako packed, a czytane w obu postaciach.
- **Typy gotowe**: `Int` (`int32`), `Long` (`int64`), `Boolean`, `Double`, `Float`, `String`, `IArray[Byte]` (`bytes`), `Unit` (`google.protobuf.Empty`), `UUID` i `BigDecimal` jako tekst, `Instant` (`google.protobuf.Timestamp`), `FiniteDuration` (`google.protobuf.Duration`), `Option` (`optional`), `List` (`repeated`), `Map` (`map`), `imap` dla własnych typów i `ProtoCodec.scalar` dla pozostałych.
- **Wartość prosta na najwyższym poziomie** (np. odpowiedź `Int` endpointu) jest polem 1 wiadomości, bo protobuf przesyła tylko wiadomości.
- **`ProtoFile.render(pakiet, kodeki*)`** pisze plik `proto3` z wiadomościami, enumami i importami typów standardowych.
- **Użycie**: `ClusterEndpoint` bierze `ProtoCodec` żądania i odpowiedzi (`ClusterCodec` usunięty przed wydaniem), Kafka dostaje `TopicCodec.proto`, demo zapisuje na temacie `workshop.check-ins` wiadomość `CheckInAnnouncement`.

## Konsekwencje

- Repliki różnych wersji rozmawiają w trakcie rolling update, dopóki pola zachowują numery.
- Wiadomości Kafki bulldozera da się czytać kodekami Coilix, gdy case classy dostaną te same numery pól.
- Transport gRPC klastra (`cluster-grpc`, COILIX-00027) przenosi bajty `ProtoCodec`, więc nie potrzebuje generowania kodu z `.proto`.
- Kierunek odwrotny, czyli kod Scali z obcych plików `.proto`, nie jest objęty.
