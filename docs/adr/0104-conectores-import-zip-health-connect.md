# ADR 0104 — Conectores de importação: ZIP (fatia A) e Health Connect ExerciseSession (fatia B registrada)

**Status:** Aceito pelo usuário 0 em 28/12/2026 — fatia A (ZIP) implementada nesta fatia; fatia B (Health Connect) registrada, não implementada.
**Data:** 2026-12-28
**Escopo:** fatia A em `:app` (`ImportStaging`, `ImportCoordinator`) + testes; `docs/PRODUCT.md`/`ROADMAP.md`/`PROGRESS.md`. Sem schema, sem dependência nova (`java.util.zip` é JDK/Android), sem tocar `ImportService`/parsers/dedup.
**Relacionados:** ADR 0103 §2.3 (conectores registrados), ADR 0003 (FIT canônico), ADR 0005 (Health Connect), ADR 0024 (evidência), PRODUCT.md §4 (importação manual FIT/TCX/GPX; HC `ExerciseSession` é FR-007 “ciclo 2”), ROADMAP P0-08/P1-04.

---

## 1. Contexto

Depois do seed de volume (ADR 0103), o maior atrito do migrante é **trazer** o histórico: os exports em massa de Garmin/Strava chegam como **ZIP** com dezenas/centenas de arquivos, mas o importer aceita apenas arquivos individuais FIT/TCX/GPX selecionados um a um (`OpenMultipleDocuments` exige descompactar fora do app e selecionar manualmente). O Health Connect hoje lê só sono/RHR/HRV/SpO₂ — corridas (`ExerciseSessionRecord`) não entram (FR-007), então quem sincroniza pelo celular também não tem backfill automático.

Referências externas conferidas (Context7/docs oficiais do Android): leitura histórica de dados de terceiros no Health Connect é limitada a **30 dias** sem a permissão `PERMISSION_READ_HEALTH_DATA_HISTORY`; com ela, o histórico completo pode ser lido. Concorrentes fazem backfill de 90–180 dias via sync de conta (Strava/Garmin) — fora do nosso escopo local-first (sem backend/sync no MVP, ADR 0002/0008).

## 2. Decisão

### 2.1 Fatia A (implementada): expansão de ZIP na borda de staging

1. **Ponto de expansão:** `ImportStaging.expandZip` + detecção por magic bytes (`PK\x03\x04`, `PK\x05\x06`, `PK\x07\x08`) no arquivo já copiado para storage privado. O ZIP **não** vira job: cada entrada de atividade vira um `StagedImport` próprio e segue pelo pipeline existente sem alteração (`ImportWorker` → `StagedImportProcessor` → `ImportService` → parsers/dedup). O staged do ZIP é apagado após expandir (sucesso ou falha da expansão).
2. **Entradas aceitas:** `.fit`, `.tcx`, `.gpx` (case-insensitive), em qualquer subpasta (nome achatado para exibição; o arquivo em disco é sempre nome gerado — zip-slip impossível por construção). Entradas `.fit.gz`/`.tcx.gz`/`.gpx.gz` (export Strava) são descompactadas com `GZIPInputStream` e tratadas pela extensão interna. Demais entradas (`.txt`, `__MACOSX`, CSVs de metadados) são ignoradas silenciosamente.
3. **Guardas:** reaproveita o teto por arquivo do staging (64 MiB, `copyLimited`) por entrada descompactada; máx. **2.000 entradas** por ZIP (as já expandidas ficam; o excedente vira uma falha nomeada); entrada vazia ou acima do teto vira falha **daquela entrada**, sem abortar as demais. ZIP corrompido (erro ao abrir/ler) ou sem nenhuma corrida: nenhuma job enfileirada e **uma falha nomeada** para o ZIP (“Nenhuma corrida (FIT/TCX/GPX) encontrada neste ZIP.” / erro de leitura), surfada na mesma lista de falhas do enqueue.
4. **Auditoria/dedup inalterados:** cada entrada gera seu `ImportJobEntity` com SHA-256 próprio; duplicidade entre formatos (FIT+TCX+GPX da mesma corrida dentro/fora do ZIP) continua resolvida pelo `ImportService`/alternates. O nome exibido da job é o nome da entrada (segmento final sanitizado, máx. 200 caracteres como no staging atual).
5. Picker múltiplo e share intent funcionam sem mudança: um URI ZIP entre os demais expande no mesmo `enqueue`.

### 2.2 Fatia B (registrada, não implementada): Health Connect `ExerciseSession`

Desenho mínimo para o ADR próprio da fatia, quando for aberta:

- Novo adapter em `core:data` ao lado de `HealthConnectDailySource` produzindo o modelo canônico (`ImportedActivity`) a partir de `ExerciseSessionRecord` (+ `DistanceRecord` agregado no mesmo intervalo quando disponível): laps a partir de segmentos quando existirem; sem route/samples quando a sessão não os trouxer (o modelo canônico já tolera ausência — ver ADR 0101 “distância ausente”); fonte `HEALTH_CONNECT` já tem prioridade de dedup definida (`ActivityDeduplicator`).
- **Permissão de histórico:** sem `PERMISSION_READ_HEALTH_DATA_HISTORY`, o backfill inicial limita-se a 30 dias; pedir a permissão exige fluxo explícito (tela de Saúde/Dados) + declaração de finalidade — decisão de produto/privacidade própria, não automática no onboarding.
- Prontidão histórica (sono/RHR/HRV) continua vindo das fontes atuais; `ExerciseSession` alimenta só atividades/carga/volume — coerente com a fatia 1 do ADR 0103.

## 3. Alternativas consideradas

| Alternativa | Por que não (nesta fatia) |
|---|---|
| Expandir o ZIP dentro de `ImportService.import()` | O contrato atual é 1 arquivo → 1 `ImportResult`/job auditado/`ImportResult` único no worker e nas notificações; expandir na borda reutiliza tudo sem plumbagem nova nem mudança de contrato em `core:data`. |
| Sync de conta Garmin/Strava (OAuth) | Exige backend/segredos/LGPD novos (Fase 2/3 do roadmap) e vira dependência de serviço externo; o ZIP é o formato de exportação oficial dessas plataformas e funciona offline/local-first. |
| Aceitar `.fit.gz` solto como formato | Sem o ZIP, o migrante ainda precisaria descompactar centenas de arquivos à mão; tratar `.gz` **dentro** do ZIP resolve o export real do Strava onde ele aparece. |
| Ler `ExerciseSession` já nesta fatia | Permissão de histórico + fluxo de consentimento pedem desenho próprio (fatia B); o ZIP destrava o migrante hoje sem nenhuma permissão nova. |

## 4. Critérios de aceite da fatia A (TDD)

1. ZIP com FIT+TCX+GPX em subpastas + entradas não-atividade → enfileira só as atividade, com os bytes corretos relidos do staging e o ZIP apagado.
2. Entrada `.fit.gz` descompacta e enfileira como FIT.
3. ZIP corrompido → 0 jobs + 1 falha nomeada; ZIP sem corridas → 0 jobs + falha “Nenhuma corrida…”.
4. Entrada vazia/acima do teto falha sozinha; as demais entradas continuam.
5. Arquivo comum (não-ZIP) e seleção múltipla mista seguem idênticos ao comportamento atual (testes legados verdes sem edição de assert).
6. Dedup entre formatos dentro do ZIP continua no `ImportService` (sem mudança; coberto pelas suítes existentes).

## 5. Consequências

- **Positivas:** o migrante importa meses de histórico escolhendo **um** arquivo; nenhum contrato novo em `core:data`/domínio; defesa em camadas existente (teto de cópia, `.part`+rename, jobs isoladas por arquivo) preservada por entrada.
- **Limites conhecidos:** ZIP maior que 64 MiB **compactado** ainda é recusado no staging como hoje (export Strava completo de anos pode passar disso — subir o teto para containers é decisão própria se o piloto mostrar necessidade); ZIPs aninhados (ZIP dentro de ZIP) não são expandidos recursivamente; entradas sem extensão com magic FIT válido dentro do ZIP são ignoradas (a detecção por magic do `ImportService` continua valendo para arquivos soltos).
- **Fora:** sync de conta, `ExerciseSession` (fatia B), TCX/GPX de outros esportes além do que os parsers já aceitam, e qualquer mudança de dedup/parser.
