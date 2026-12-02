# 0082: Komponenty, federacja użytkowników, profil użytkownika, wykrywanie ataków i informacje o serwerze w kliencie Admin API

- Status: proponowana
- Data: 2026-12-02
- Task: COILIX-00042 (krok 5, część 2)
- Rozwija: 0078 (klient Admin API Keycloaka), 0081 (dostawcy tożsamości i przepływy)

## Kontekst

Druga część kroku 5 pokrywa federację użytkowników (LDAP), profil użytkownika, wykrywanie ataków i informacje o serwerze. Część tych endpointów (`/admin/serverinfo`, `user-storage/{id}/sync`, `testLDAPConnection`, `ldap-server-capabilities`, `user-storage/{id}/name`) nie występuje w specyfikacji OpenAPI Keycloaka 26.8.2, choć używa ich konsola admina i miała je biblioteka `pawelwojcik7/keycloak`.

## Decyzja

- **`ComponentsApi`**: lista z `ComponentQuery` (`name`, `parent`, `providerId`, `type`), tworzenie z id z `Location`, odczyt, zastąpienie, usunięcie i typy komponentów potomnych. Federacja LDAP, jej mappery i dostawcy kluczy to komponenty (`Component` z `config` jako mapą list).
- **`UserStorageApi`**: synchronizacja pełna i zmienionych użytkowników, synchronizacja mappera w obu kierunkach, usunięcie i odłączenie zaimportowanych użytkowników, nazwa federacji, test połączenia i logowania do LDAP (`LdapConnectionTest` z hasłem jako `Secret` i własnym enkoderem) i możliwości serwera LDAP.
- **`UserProfileApi`** (`UserProfileConfig`, `ProfileAttribute` z walidacjami, uprawnieniami, wymaganiem i selektorem, `ProfileGroup`), **`AttackDetectionApi`** (`BruteForceStatus`, zdjęcie blokady jednego i wszystkich) oraz `realm.testSmtp`.
- **`client.serverInfo`** (`ServerInfo` z `systemInfo`, `memoryInfo`, `profileInfo`, motywami, regułami polityki haseł, enumeracjami, typami komponentów i dostawcami jako `Json`).
- **Endpointy spoza specyfikacji** są sprawdzane testami integracyjnymi na Keycloaku 26.8.2. Testy pokazały też, że synchronizacja z nieosiągalnym serwerem LDAP kończy się sukcesem z zerem zaimportowanych użytkowników, a test połączenia zwraca błąd.

## Konsekwencje

- Zostają: usługi autoryzacji klientów, organizacje, drobne operacje istniejących obszarów (zgody, impersonacja, sesje offline, lokalizacja, polityki klientów, częściowy import i eksport, workflows) i introspekcja lekkich tokenów w `keycloak`.
