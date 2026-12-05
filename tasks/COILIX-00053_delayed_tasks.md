# COILIX-00053: Opóźnione wykonanie zadań (`DelayedTasks`)

## Cel

„Wykonaj później i przeżyj restart” jako ogólny mechanizm frameworka. Aplikacja używa go m.in. do komend zaplanowanych taśmy CQRS i do ponowień efektów, które nie przeszły po zapisie (`OutcomeEffects.recover`, COILIX-00051). Taśma o nim nie wie.

## Zakres

1. `DelayedTasks[T]` z `schedule(task, at: Instant)` i `cancel(id)`; zadanie ma kodek (SPI jak `CommandCodec`) i wykonawcę `DelayedTaskHandler[T]` (bean aplikacji, zwraca `IO`).
2. Trwałość przez SPI `DelayedTaskStore[T]`; framework daje implementację w pamięci do testów i demo, aplikacja własną (np. na swojej bazie).
3. Wykonawca: hashed timing wheel w pamięci dla bliskich terminów i okresowe dociąganie ze store'a zadań z najbliższego okna; zadanie usuwane ze store'a po udanym wykonaniu, ponowienia według `RetryPolicy`.
4. W klastrze wykonawca działa na podach procesorów, z podziałem zadań po kluczu (bez dwóch wykonań tego samego zadania).
5. Adapter dla taśmy: zadanie „wyślij komendę” przez `CommandBus` z zachowanym `CommandOrigin`.
6. Metryki (zaplanowane, wykonane, opóźnienie względem terminu, nieudane), demo, przewodnik w obu językach, ADR.

## Do ustalenia przy implementacji

- Moduł: rdzeń (`06_concurrency` dla koła i SPI) albo osobny moduł funkcji.
- Gwarancja wykonania: co najmniej raz (handler musi być idempotentny) czy z blokadą w store.
