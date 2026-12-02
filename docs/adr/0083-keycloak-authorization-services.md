# 0083: Usługi autoryzacji klientów w kliencie Admin API

- Status: proponowana
- Data: 2026-12-02
- Task: COILIX-00042 (krok 5, część 3)
- Rozwija: 0078 (klient Admin API Keycloaka), 0080 (klienci i zakresy)

## Kontekst

Klient Keycloaka z `authorizationServicesEnabled` jest serwerem zasobów: ma zasoby, zakresy, polityki i uprawnienia (`/clients/{client-uuid}/authz/resource-server`). Biblioteka `pawelwojcik7/keycloak` tego obszaru nie miała. Specyfikacja OpenAPI Keycloaka 26.8.2 opisuje polityki tylko ogólnie (`POST /policy` z ciałem `string`, `AbstractPolicyRepresentation`), a pola reguły zależą od typu polityki i leżą obok pól wspólnych. Sprawdzenie na Keycloaku 26.8.2 pokazało też, że:

- endpointy typowane (`/policy/{type}`, `/policy/{type}/{id}`, `/permission/{type}/{id}`) przyjmują i zwracają pola swojego typu, a tworzenie zwraca `201` z całą polityką (z id), a nie `Location`,
- odczyt typowany polityki zagregowanej i uprawnienia pomija polityki, zasoby i zakresy, które trzeba czytać z `associatedPolicies`, `resources` i `scopes`,
- listy i wyszukiwanie dają `PolicyRepresentation` z regułą w `config` jako tekstami, a wyszukiwanie bez wyniku odpowiada `204`,
- nowa polityka może podać role, polityki, zasoby i zakresy po nazwie, a Keycloak odpowiada identyfikatorami,
- zasób ma pola `_id` i `icon_uri`.

## Decyzja

- **`ClientsApi.authorization(id)`** daje `AuthorizationApi`: ustawienia serwera zasobów (`settings`, `update`), eksport (`exportSettings`, z odwołaniami po nazwach) i import (`importSettings`) oraz serwisy `resources`, `scopes`, `policies` i `permissions`.
- **`AuthorizationResourcesApi`** i **`AuthorizationScopesApi`**: lista z `ResourceQuery` albo nazwą i `Page`, tworzenie zwracające obiekt z id, odczyt, wyszukanie po nazwie jako `Option`, zastąpienie, usunięcie, atrybuty, zakresy, zasoby i uprawnienia. `AuthorizationResource` czyta i pisze `_id` i `icon_uri` przez `RenamedFields`, a pola Scali to `id` i `iconUri`.
- **`PoliciesApi`** obsługuje polityki i uprawnienia (segment `policy` albo `permission`), bo Keycloak trzyma je jako jeden rodzaj obiektu. `Policy` ma pola wspólne i `PolicyRule`, zamknięty typ z przypadkami `Role`, `User`, `Client`, `Group`, `ClientScope`, `Time`, `Regex`, `Aggregate`, `ResourcePermission`, `ScopePermission` i `Custom` (typ dostawcy spoza listy z polami jako JSON). Kodek `Policy` spłaszcza regułę obok pól wspólnych z polem `type`, tak jak pisze ją Keycloak. `create` i `update` idą na endpointy typowane, `get` czyta typ z `summary`, potem politykę typowaną, a dla polityki zagregowanej i uprawnień uzupełnia regułę o identyfikatory polityk, zasobów i zakresów. Listy i wyszukiwanie zwracają `PolicySummary` z `config`; `evaluate` przyjmuje `PolicyEvaluation` z `EvaluatedResource` i zwraca decyzje dla zasobów i polityk.
- **Enumy** `PolicyLogic`, `DecisionStrategy`, `PolicyEnforcementMode` i `DecisionEffect` mają nazwy Keycloaka przez `@Enumerated` i `@EnumName`.
- Endpointy typowane, których nie ma w specyfikacji, sprawdzają testy integracyjne na Keycloaku 26.8.2: ochrona zasobu uprawnieniem zakresu z polityką zagregowaną, ocena dla użytkownika z rolą i bez niej oraz eksport i import ustawień do innego klienta.

## Konsekwencje

- Polityki JavaScript i inne typy dostawców serwera działają przez `PolicyRule.Custom`, bez typowanych pól.
- Zostają: organizacje, drobne operacje istniejących obszarów (zgody, impersonacja, sesje offline, lokalizacja, polityki klientów, częściowy import i eksport, workflows) i introspekcja lekkich tokenów w `keycloak`.
