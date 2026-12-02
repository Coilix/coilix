# 0086: Workflows w kliencie Admin API i odpowiedzi w JSON

- Status: proponowana
- Data: 2026-12-02
- Task: COILIX-00042 (krok 5, część 6)
- Rozwija: 0078 (klient Admin API Keycloaka), 0085 (pozostałe operacje)

## Kontekst

Keycloak 26 ma workflows (`/admin/realms/{realm}/workflows`), funkcję podglądu włączaną przez `--features=workflows`: kroki (`notify-user`, `disable-user` i inne) uruchamiane dla użytkownika po zdarzeniu (`user_created`, `user_authenticated`) albo według harmonogramu. Sprawdzenie na Keycloaku 26.8.2 pokazało, że:

- bez nagłówka `Accept` serwer odpowiada w YAML-u (`application/yaml`), a JSON daje tylko na prośbę,
- pola reprezentacji nazywają się `with`, `if`, `scheduled-at`, `batch-size`, `cancel-in-progress`, a ustawienia kroku to mapa tekstów (`with`), choć OpenAPI opisuje ją jako mapę list,
- aktywacja i dezaktywacja biorą typ zasobu `USERS` (jedyny w 26.8) i id użytkownika, a nieznany krok kończy się `400`,
- bez funkcji `workflows` endpointów nie ma (`404`).

## Decyzja

- **`HttpKeycloakAdminClient`** wysyła w każdym żądaniu `Accept: application/json, */*;q=0.5`: endpointy z JSON-em i YAML-em wybierają JSON, a te z tekstem albo bajtami odpowiadają jak dotąd.
- **`RealmApi.workflows`** daje `WorkflowsApi`: lista (`search`, `exact`, `Page`), tworzenie z id z `Location` (`WorkflowId`), odczyt z `includeId`, zastąpienie, usunięcie, `activate` (z `notBefore`) i `deactivate` dla użytkownika, `scheduled` dla użytkownika i `migrate` między krokami.
- Modele `Workflow`, `WorkflowStep` (z `StepStatus`), `WorkflowSchedule`, `WorkflowConcurrency` i `WorkflowState`; słowa kluczowe Scali i nazwy z myślnikami mapuje `RenamedFields` (`condition` → `if`, `settings` → `with`).
- Kontener testów integracyjnych ma włączoną funkcję `workflows`.

## Konsekwencje

- Workflows to funkcja podglądu, więc ich API może się zmienić z wersją Keycloaka; zmiana modelu pójdzie jak każda zmiana `0.x`.
- Z Admin API Keycloaka 26.8.2 klient pokrywa teraz wszystko poza `client-templates` (dawna nazwa zakresów klientów). Zostaje introspekcja lekkich tokenów w `keycloak`.
