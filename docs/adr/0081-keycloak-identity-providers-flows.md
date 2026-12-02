# 0081: Dostawcy tożsamości, przepływy uwierzytelniania i wymagane akcje w kliencie Admin API

- Status: proponowana
- Data: 2026-12-02
- Task: COILIX-00042 (krok 5, część 1)
- Rozwija: 0078 (klient Admin API Keycloaka), 0080 (klienci)

## Kontekst

Opiekun postanowił pokryć całe Admin API Keycloaka, także obszary, których biblioteka `pawelwojcik7/keycloak` nie miała, z dokumentacją OpenAPI Keycloaka jako źródłem prawdy. Pierwsza część kroku 5 to logowanie: dostawcy tożsamości, przepływy uwierzytelniania i wymagane akcje.

## Decyzja

- **`IdentityProvidersApi`** (`/identity-provider`): lista z `IdentityProviderQuery`, CRUD po aliasie, `importConfig` z dokumentu discovery, eksport jako tekst (`AdminRequest.text`, np. deskryptor SAML), przeładowanie kluczy, opis typu dostawcy, typy mapperów, mappery (CRUD, id z `Location`) i uprawnienia zarządzania. `IdentityProvider` to jeden typ do odczytu i zapisu, bo Keycloak zastępuje dostawcę całą reprezentacją; sekret w `config` Keycloak zwraca zamaskowany.
- **`AuthenticationApi`** (`/authentication`): przepływy (CRUD, kopia), wykonania przepływu (lista `ExecutionInfo`, zmiana wymagania jej odesłaniem, dodanie authenticatora i podprzepływu, wykonanie po id, kolejność), ustawienia authenticatorów (`AuthenticatorConfig` i opisy) oraz listy dostawców authenticatorów, authenticatorów klientów, formularzy i akcji formularzy. Dodanie podprzepływu zwraca id nowego przepływu, które wykonanie nosi jako `flowId` (tak odpowiada Keycloak).
- **`RequiredActionsApi`**: lista, odczyt, zmiana, usunięcie, niezarejestrowane, rejestracja, kolejność, ustawienia i ich opis.
- **Modele** odpowiadają schematom OpenAPI Keycloaka 26.8.2 bez pól przestarzałych; powiązania dostawców z organizacjami przyjdą z organizacjami.

## Konsekwencje

- Zostają: komponenty i dostawcy użytkowników (LDAP), profil użytkownika, wykrywanie ataków, informacje o serwerze, usługi autoryzacji, organizacje i drobne operacje istniejących obszarów.
