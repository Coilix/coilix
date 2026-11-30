# 0062: Alias `ResourceIO` i `ServiceLifecycle`

- Status: proponowana
- Data: 2026-11-30
- Task: COILIX-00036
- Rozwija: 0032 (beany z `IO` i `Resource`), 0033 (metody cyklu życia w `IO`), 0043 (`IO`, `Resource` i fs2)

## Kontekst

Od ADR 0043 wszystko, co trzeba zamknąć, jest w Coilix zasobem `Resource[IO, A]`: beany, klienci Kafki, konsumenci, kontekst. Zapis powtarza się w API, przewodnikach i kodzie aplikacji. Implicits miały `LifecycleResource[A[_[_]]]`: serwis z `init` i `close` generycznymi po `F[_]` z klasą typu, `Self`, `NotSingleton` i `resourceName`, a `Resource.lifecycle(instance)` robił z niego zasób.

W kontenerze Coilix są już dwie drogi do startu i zatrzymania serwisu: metody `@PostConstruct`/`@PreDestroy` (także zwracające `IO[Unit]`) i beany z `Resource`. Trzecia, niezależna droga dla traitu cyklu życia dublowałaby je.

## Decyzja

- **`type ResourceIO[A] = Resource[IO, A]`** w `dev.coilix.common`, używany w publicznym API modułów, przykładach i demo. To ten sam typ, więc zmiana jest źródłowo i binarnie zgodna, a `Resource[IO, A]` dalej działa. Nazwa `RIO` odpada, bo w ZIO znaczy co innego. Alias nadaje się też tam, gdzie wcześniej była lambda typów: `EitherT[ResourceIO, E, A]`, `logF[ResourceIO]`.
- **Trait `ServiceLifecycle`** w `common` z `start: IO[Unit]` i `stop: IO[Unit]` (domyślnie nic nie robią), bez parametru klasy typu, `Self`, `NotSingleton` i `resourceName`: nazwę serwisu zna kontener i logger.
- **W kontenerze to te same metody cyklu życia, nie trzecia droga.** `AnnotatedLifecycleMethodScanner` dokłada `start` do metod inicjalizacji, a `stop` do metod zamknięcia beana, który rozszerza trait, po metodach z adnotacjami tego samego rodzaju. Dalej działają jak metody zwracające `IO[Unit]`: bean jest efektowy, tworzony przy starcie, `@Lazy` i `@Prototype` są błędem startu, błąd `start` zatrzymuje start, a błąd `stop` trafia do logu.
- **Bean z `Resource` zostawia `start` i `stop` swojemu zasobowi.** `LifecycleMethods.ownedBy(BeanResult.Managed)` je pomija, więc `@Bean def kiosk: ResourceIO[Kiosk] = ResourceIO.lifecycle(Kiosk())` startuje serwis raz. Bean z `IO` (`BeanResult.Deferred`) i zwykły bean dostają je od kontenera.
- **Poza kontenerem** (testy, biblioteki, kod składany ręcznie) `ResourceIO.lifecycle(service)` i `ResourceIO.lifecycleEval(create)` robią zasób, który startuje serwis przy pozyskaniu i zatrzymuje przy zwolnieniu. Serwis, którego `start` padł, nie jest zatrzymywany, jak w `Resource.make`.

| implicits | Coilix |
|---|---|
| `LifecycleResource[A[_[_]]]` z `init[F]`/`close[F]` | `ServiceLifecycle` ze `start`/`stop` w `IO` |
| `Self`, `NotSingleton`, `resourceName` | brak: tożsamość daje kontener |
| `Resource.lifecycle[F, A, R](instance)` | `ResourceIO.lifecycle(instance)`, `ResourceIO.lifecycleEval(io)` |
| tylko ręcznie składane zasoby | też beany kontenera, przez skaner metod cyklu życia |

## Konsekwencje

- Serwis aplikacji wybiera między adnotacjami a traitem, a kontener traktuje oba tak samo. Trait daje typowany kontrakt i działa też bez kontenera.
- `LifecycleMethodScanner` podmieniony w configu musi sam rozpoznać trait, jeśli ma go wspierać.
- Kontrole przed startem całej aplikacji (np. tematy Kafki) to inna potrzeba niż cykl życia jednego serwisu: COILIX-00037.
