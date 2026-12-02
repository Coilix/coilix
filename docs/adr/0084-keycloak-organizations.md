# 0084: Organizacje w kliencie Admin API i ciała formularzy

- Status: proponowana
- Data: 2026-12-02
- Task: COILIX-00042 (krok 5, część 4)
- Rozwija: 0078 (klient Admin API Keycloaka), 0081 (dostawcy tożsamości)

## Kontekst

Organizacje Keycloaka (`/admin/realms/{realm}/organizations`, realm z `organizationsEnabled`) grupują użytkowników firm klientów: mają domeny, atrybuty, członków zarządzanych i niezarządzanych, zaproszenia e-mail, powiązanych dostawców tożsamości i od Keycloaka 26 własne drzewo grup z mapowaniami ról. Biblioteka `pawelwojcik7/keycloak` tego obszaru nie miała. Sprawdzenie na Keycloaku 26.8.2 pokazało, że:

- zaproszenia (`members/invite-user`, `members/invite-existing-user`) przyjmują ciało `application/x-www-form-urlencoded`, a bez ustawień SMTP realmu kończą się `500`,
- dodanie członka i dostawcy tożsamości przyjmuje sam identyfikator jako tekst JSON, a zmiana typu członkostwa samą nazwę typu,
- grupy organizacji nie pokazują się wśród grup realmu, a ścieżka grupy idzie w kolejnych segmentach (`group-by-path/engineering/backend`),
- `PUT` dostawcy tożsamości nie zmienia jego powiązań z organizacjami (`organizationLinks`), więc pole może być w modelu `IdentityProvider`.

## Decyzja

- **`AdminBody.Form`** i **`AdminRequest.withForm`**: pola formularza z wartością, wysyłane przez `UrlForm` http4s.
- **`RealmApi.organizations`** daje `OrganizationsApi`: lista z `OrganizationQuery` (`search`, `exact`, atrybuty w `q`, `identityProvider`) i `Page`, liczba, tworzenie z `NewOrganization` (id z `Location` jako `OrganizationId`), odczyt, zastąpienie `Organization`, usunięcie i organizacje użytkownika.
- **`OrganizationMembersApi`**: lista z `MemberQuery` (z `MembershipType`), liczba, dodanie, odczyt `Member`, usunięcie, zmiana typu członkostwa, grupy i organizacje członka oraz zaproszenia `invite` (`NewInvitation`, opcjonalnie `client_id`) i `inviteExisting`.
- **`InvitationsApi`** (lista z `InvitationQuery`, odczyt `Invitation` z `InvitationStatus`, wycofanie, ponowna wysyłka), **`OrganizationIdentityProvidersApi`** (lista, powiązanie, odczyt, zmiana `OrganizationLink`, odłączenie, grupy dostawcy) i **`OrganizationGroupsApi`** (jak grupy realmu: lista z `GroupQuery`, tworzenie, podgrupy, ścieżka, zmiana, usunięcie, członkowie i `RoleMappingsApi`).
- Testy integracyjne na Keycloaku 26.8.2 wysyłają zaproszenia na serwer SMTP GreenMail w JVM testu (zależność testowa, Apache-2.0), osiągalny z kontenera przez `host.testcontainers.internal`.

## Konsekwencje

- Realm `shop` testów integracyjnych ma ustawienia SMTP i włączone organizacje.
- Zostają drobne operacje istniejących obszarów (zgody, impersonacja, sesje offline, lokalizacja, polityki klientów, częściowy import i eksport, workflows) i introspekcja lekkich tokenów w `keycloak`.
