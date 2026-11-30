# 0066: Grupy procesorów bez dynamicznego reshardingu

- Status: proponowana
- Data: 2026-11-30
- Task: COILIX-00026, COILIX-00027, COILIX-00039
- Zmienia: 0037 (przydział `coordinated` i `reshard`), 0021 i 0064 (członkostwo klastra)

## Kontekst

Szkice COILIX-00026 i COILIX-00027 zakładały, że repliki same uzgadniają przydział shardów: heartbeat i stany członków, koordynator z epoką, przydział `coordinated` przenoszący shardy z repliki, która odpadła, `reshard` w działającym klastrze protokołem dwufazowym i porównanie odcisków configu. Stack będzie miał operatora Kubernetes (COILIX-00039), jak bulldozer: aplikacja Coilix działa jako pody API i pody procesorów, a procesory w kilku grupach z własną liczbą replik i zasobami. Bulldozer działa od lat bez rozmów podów: numer poda ze StatefulSetu, liczba węzłów od operatora, a zmiana liczby replik to skalowanie grupy do zera i z powrotem.

## Decyzja

- **Bez dynamicznego reshardingu.** Zmiana liczby replik albo shardów grupy procesorów to zatrzymanie całej grupy przez operatora i podniesienie jej od nowa. Opiekun: dynamiczny resharding może spowodować więcej problemów niż korzyści.
- **Przydział shardów zawsze statyczny w obrębie grupy**: `round-robin`, `range`, `pinned`, `all`. Odpadają `coordinated`, `reshard`, epoka nadawana przez koordynatora, przekazanie sharda przy zmianie podziału, `max-shards-per-replica` i przejmowanie shardów po awarii innej repliki: Kubernetes restartuje pod z tym samym numerem.
- **Członkostwo klastra statyczne od operatora**: grupa poda (`coilix.cluster.group`), numer i liczba replik w grupie oraz adresy podów przychodzą z konfiguracji. Koordynator grupy to jej pod o numerze 0. Odpadają heartbeat, stany `Suspect`/`Down`/`Leaving`, wybór koordynatora, protokół dwufazowy i odciski configu.
- **Zostaje „zapytaj inny pod”** z ADR 0064 i 0065, do sterowania procesorami grupy i zbierania statusów z poda API albo z operatora. Transport sieciowy `cluster-grpc` powstaje przy pierwszym takim użyciu.

## Konsekwencje

- Mniej kodu i mniej trybów awarii: nie ma podziału sieci, w którym dwa koordynatory przydzielają shardy, ani stanu pośredniego w trakcie reshardingu.
- Zmiana liczby replik grupy zatrzymuje jej przetwarzanie na czas restartu. Dla przetwarzania w tle to wystarcza.
- Shardy poda, który padł, czekają na jego restart, zamiast przejść na inne pody.
- Procesory stanowe dalej blokują start przy zmianie `slotCount` bez migracji.
