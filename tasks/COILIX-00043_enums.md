# COILIX-00043: Enumy zamiast tekstu o stałym zbiorze wartości

> Zlecone przez opiekuna 2026-12-02: przegląd całego projektu pod kątem enumów, otwarty enum dla Keycloaka zaakceptowany (ADR 0091).

## Cel

Wartości ze znanego zbioru są enumami, a nie tekstem: IDE podpowiada wartości, literówka w ustawieniach zatrzymuje start, a modele Keycloaka nie wymagają szukania nazw w jego dokumentacji. Zbiory należące do innego systemu są otwarte, żeby nowa wartość nie psuła odczytu.

## Stan obecny

- Zrobiony (ADR 0091): `@EnumOther` w configu i JSON, `EnumResolver.nameOf`/`valueOf`, otwarte enumy w modelach i API `keycloak-admin`, `HttpMethod` w `cors.allowed-methods`, `Acks`, `Compression`, `SaslMechanism`, `StoreType` w `kafka`, `JwsAlgorithm` w `keycloak`, demo (`ServiceTask`) i przewodniki.
- Zrobione osobno: ustawienia `processing` (`assignment`, `on-completion`, decyzje, `after-retries`, `stage`, `error-class`) jako enumy configu (`ShardAssignmentKind`, `CompletionAction`, `FailureDecisionKind`, `ErrorClass`, `FailureStage`) zamiast tekstu parsowanego w `match`.

## Kryteria akceptacji

1. Nieznana nazwa otwartego enuma trafia do `Other` i wraca bez zmian w configu i JSON; nieznana nazwa zamkniętego enuma zatrzymuje start z listą dozwolonych nazw.
2. Modele Keycloak Admin czytają odpowiedzi prawdziwego Keycloaka w kontenerze.
3. Demo używa otwartego enuma i ma test.
