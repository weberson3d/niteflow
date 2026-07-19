# Tela de Desenvolvedor — Niteflow (UX/UI 2026)

## Visão geral

Adicionar acesso a uma tela de diagnóstico no Perfil para inspecionar chamadas de API (Google Places e Outscraper) e gerenciar (deletar) áreas e lugares salvos por região.

---

## Arquitetura da mudança

### Fluxo de navegação
```
BottomNavBar (Home | Events | Friends | Profile)
  └─ Profile → "Painel Dev" (ActionChip no final da tela)
       └─ DeveloperScreen (nova tela full-screen)
```

### Estrutura: 1 novo arquivo + modificações no MainActivity + SupabaseClient

---

## FASE 1 — Navegação

### 1.1 `MainActivity.kt` — Enum `RootScreen`
- Adicionar `Developer("Dev")` ao enum (linha 133)

### 1.2 `MainActivity.kt` — `when(screen)` (linha 592)
- Adicionar case:
```kotlin
RootScreen.Developer -> DeveloperScreen(
    areaStats = areaStats,
    liveMovementStats = liveMovementStats,
    onDeleteArea = { ... },
    onBack = { screen = RootScreen.Profile },
    onRefresh = { /* recarrega stats */ }
)
```

### 1.3 `MainActivity.kt` — `ProfileScreenClone` (linha 1658)
- Adicionar parâmetro `onNavigateTo: (RootScreen) -> Unit`
- Adicionar `ActionChip` ao final do Column (antes da linha 1709):
```kotlin
ActionChip(
    label = "Painel Dev",
    filled = false,
    onClick = { onNavigateTo(RootScreen.Developer) },
    modifier = Modifier.fillMaxWidth().padding(top = 14.dp)
)
```
- Atualizar chamada no `when(screen)`:
```kotlin
RootScreen.Profile -> ProfileScreenClone(
    events = events.toList(),
    onNavigateTo = { screen = it }
)
```

### 1.4 `MainActivity.kt` — Variáveis de estado
- Adicionar `areaStats` e `liveMovementStats` no `NearbyPlacesCloneApp`
- `LaunchedEffect(screen)` que carrega stats quando `screen == RootScreen.Developer`

---

## FASE 2 — DeveloperScreen (Composable no MainActivity.kt)

### Layout (3 seções empilhadas em LazyColumn)

#### Seção 1: Google Places API
- Card com título "Google Places API"
- Chips de estatísticas:
  - Total de áreas mapeadas (count `area_cache`)
  - Áreas com status "mapped" / "mapping" / "failed" (com cores LiveLow / LiveMedium / LiveHigh)
  - Total de lugares salvos no banco
  - Última sincronização (timestamp mais recente de `google_data_fetched_at`)

#### Seção 2: Outscraper API
- Card com título "Outscraper (Live Movement)"
- Chips de estatísticas:
  - Lugares com live data disponível (count `has_live_data = true`)
  - Lugares sem live data (count `has_live_data = false`)
  - Lugares em espera (count `no_live_until > now()`)
  - Total de tentativas falhas (sum `no_live_attempts`)
  - Último erro (concat dos 3 últimos `last_error` não-nulos)
- Se houver erros, mostrar em Surface com LiveMedium/ LiveHigh

#### Seção 3: Gerenciar áreas (deletar por região)
- Card com título "Áreas mapeadas"
- Campo de busca/filtro (`InputBox`) para digitar `area_key`
- Lista das áreas (`LazyColumn` interna ou items filtráveis):
  - Cada área mostra: `area_key`, `status` (badge colorido), `places_count`, `mapped_at`
  - Botão "Deletar" (ícone de lixeira ou ActionChip vermelho) com confirm dialog
- Confirm dialog (Material3 `AlertDialog` no tema escuro):
  - Título: "Deletar área?"
  - Texto: "Isso removerá X lugares e seus dados de live movement. Não pode ser desfeito."
  - Botões: "Cancelar" (CardBorder) e "Deletar" (LiveHigh/NiteflowAccent)
- Após deletar: toast de confirmação e refresh automático dos stats

### UX/UI 2026 aplicada:
- **Confirm dialog** para ações destrutivas (nunca deleta sem confirmação)
- **Loading indicator** enquanto carrega stats (já existe `isLoadingPlaces`, reutilizar padrão)
- **Empty states**: se 0 áreas, mostrar texto "Nenhuma área mapeada ainda"
- **Cores semânticas**: verde/azul para sucesso, amarelo para warning, vermelho para erro — usando `LiveHigh`, `LiveMedium`, `LiveLow`, `PresenceBlue` do tema
- **Consistência visual**: mesmos `Surface`, `RoundedCornerShape(16.dp)`, `CardBorder`, `NiteflowTextMuted` do resto do app
- **Header com botão voltar**: ícone "<" + título "Desenvolvedor" (padrão igual a EventDetailScreen)
- **Pull-to-refresh implícito**: botão "Atualizar" no header

---

## FASE 3 — SupabaseClient (novos métodos)

### 3.1 `fetchAreaStats(): List<AreaStat>`
```kotlin
data class AreaStat(
    val areaKey: String,
    val centerLat: Double,
    val centerLng: Double,
    val status: String,
    val placesCount: Int,
    val mappedAt: String?
)
```
- `GET /rest/v1/area_cache?select=*&order=mapped_at.desc`

### 3.2 `fetchLiveMovementStats(): LiveMovementStats`
```kotlin
data class LiveMovementStats(
    val totalPlaces: Int,
    val withLiveData: Int,
    val withoutLiveData: Int,
    val inCooldown: Int,
    val totalFailedAttempts: Int,
    val recentErrors: List<String>
)
```
- `GET /rest/v1/place_live_movement?select=*` e computa agregações no client
- Para os erros recentes: filtra `last_error` não-nulo, ordena por `updated_at`, pega últimos 3

### 3.3 `deletePlacesByArea(areaKey: String): Int`
- `DELETE /rest/v1/places?source_area_key=eq.{areaKey}` + header `Prefer: return=representation`
- Retorna count de linhas afetadas

### 3.4 `deleteArea(areaKey: String)`
- `DELETE /rest/v1/area_cache?area_key=eq.{areaKey}`
- O cascade da FK em `place_live_movement` (que referencia `places.place_id`) não existe — então antes de deletar places, deletar `place_live_movement` para aqueles places, depois `place_photos` e `place_types`, depois `places`, depois `area_cache`
- Ou mais simples: usar o método já existente `deleteRows(table, placeId)` privado — torná-lo público com sobrecarga por `source_area_key`
- Alternativa RPC: criar function SQL `delete_area_cascade(area_key text)` no Supabase que faz tudo em uma transação. Isso é mais seguro e atômico.

**Recomendação**: criar RPC `delete_area_cascade` no Supabase via migration, chamada pelo client. Evita inconsistências.

---

## FASE 4 — Migration SQL (nova RPC)

Arquivo `supabase/migrations/20260710_delete_area_cascade.sql`:
```sql
CREATE OR REPLACE FUNCTION public.delete_area_cascade(p_area_key text)
RETURNS integer AS $$
DECLARE
  deleted_count integer;
BEGIN
  -- Deleta live movement dos lugares da area
  DELETE FROM public.place_live_movement
  WHERE place_id IN (SELECT place_id FROM public.places WHERE source_area_key = p_area_key);

  -- Deleta fotos
  DELETE FROM public.place_photos
  WHERE place_id IN (SELECT place_id FROM public.places WHERE source_area_key = p_area_key);

  -- Deleta tipos
  DELETE FROM public.place_types
  WHERE place_id IN (SELECT place_id FROM public.places WHERE source_area_key = p_area_key);

  -- Deleta lugares
  DELETE FROM public.places WHERE source_area_key = p_area_key;

  GET DIAGNOSTICS deleted_count = ROW_COUNT;

  -- Deleta area_cache
  DELETE FROM public.area_cache WHERE area_key = p_area_key;

  RETURN deleted_count;
END;
$$ LANGUAGE plpgsql SECURITY DEFINER;
```

E no `SupabaseClient`:
```kotlin
suspend fun deleteAreaCascade(areaKey: String): Int
// POST /rest/v1/rpc/delete_area_cascade com body {"p_area_key": "..."}
```

---

## Resumo de arquivos

**Novos:**
- `supabase/migrations/20260710_delete_area_cascade.sql` — RPC de deleção em cascata

**Modificados:**
- `MainActivity.kt` — + `RootScreen.Developer`, + `DeveloperScreen()`, + `onNavigateTo` no Profile, + `areaStats`/`liveMovementStats`, + case no when
- `SupabaseClient.kt` — + `fetchAreaStats()`, + `fetchLiveMovementStats()`, + `deleteAreaCascade()`

---

## Ordem de implementação
FASE 4 (migration) → FASE 3 (SupabaseClient) → FASE 1 (navegação) → FASE 2 (UI)

Assim a RPC e os métodos de dados existem antes da UI referenciá-los.