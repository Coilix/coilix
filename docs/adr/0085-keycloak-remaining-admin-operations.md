# 0085: Pozostałe operacje Admin API, ciała multipart i odpowiedzi binarne

- Status: proponowana
- Data: 2026-12-02
- Task: COILIX-00042 (krok 5, część 5)
- Rozwija: 0078 (klient Admin API Keycloaka), 0080 (klienci i zakresy), 0084 (ciała formularzy)

## Kontekst

Po organizacjach w kliencie brakowało drobnych operacji obszarów, które już były: zgód, impersonacji, sesji offline i kolejności danych logowania użytkownika, lokalizacji realmu, polityk i profili klientów, częściowego importu i eksportu, typów klientów, statystyk sesji, kończenia pojedynczej sesji, magazynów kluczy klientów, przykładowych tokenów ID, userinfo i SAML, ról przepuszczanych przez zakres klienta, konfiguracji adaptera i węzłów klienta. Porównanie z OpenAPI Keycloaka 26.8.2 i sprawdzenie na serwerze pokazało, że:

- wgranie klucza lub certyfikatu (`certificates/{attr}/upload`, `upload-certificate`, `identity-provider/upload-certificate`) przyjmuje `multipart/form-data` z polem `keystoreFormat` i plikiem,
- pobranie magazynu kluczy (`download`, `generate-and-download`) zwraca bajty PKCS12/JKS, których nie da się przenieść jako tekst,
- `client-session-stats` podaje liczby sesji jako tekst, a `partialImport` grupy bez `path` kończy błędem `500`,
- `client-types` wymaga funkcji podglądu `client-types` (bez niej `501`), a `client-templates` to dawna nazwa zakresów klientów.

## Decyzja

- **`AdminReply.content`** trzyma ciało odpowiedzi jako `ByteVector` (scodec-bits, zależność http4s), a `body` daje tekst UTF-8; `AdminRequest.bytes` czyta odpowiedź binarną.
- **`AdminBody.Multipart`** z `AdminFile` i **`AdminRequest.withMultipart`**: pola z wartością i pliki, wysyłane przez `Multiparts` http4s z losową granicą.
- **`RealmApi`**: `localization` (`LocalizationApi`), `clientPolicies` (`ClientPoliciesApi` z `ClientPolicies`, `ClientProfiles`), `partialExport` (JSON) i `partialImport` z `ImportPolicy` i `PartialImportResult`, `deleteSession`, `pushRevocation`, `clientSessionStats`, `credentialRegistrators`, `clientRegistrationPolicyProviders`, `convertClientDescription` (do `NewClient`) i `clientTypes`.
- **`UsersApi`**: zgody, sesje offline klienta, impersonacja, atrybuty spoza profilu, liczba grup, kolejność i wyłączanie danych logowania, typy danych logowania federacji i `resetPasswordEmail`.
- **`ClientsApi`**: magazyny kluczy (`KeyStoreSettings`, `KeyUpload`, `KeyStoreFormat`), przykładowe token ID, userinfo i odpowiedź SAML, role przepuszczane i zatrzymywane przez zakres, konfiguracja adaptera, węzły i nowy token rejestracji; `IdentityProvidersApi.uploadCertificate`.
- `client-templates` nie dostaje osobnego API, bo te same zasoby obsługuje `ClientScopesApi`.

## Konsekwencje

- Zmiana `AdminReply` jest niezgodna, ale moduł nie był jeszcze wydany.
- Z całego Admin API zostają workflows (funkcja podglądu Keycloaka) i introspekcja lekkich tokenów w `keycloak`.
