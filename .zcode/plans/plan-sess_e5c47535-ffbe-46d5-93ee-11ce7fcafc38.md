## Plano de Correção: Design JSX → App Kotlin/Compose

### Fase 1: Cores (Color.kt)
Corrigir 8 cores: acento `#FF637D→#FF5D73`, superfície `#161C24→#161B22`, superfície alt `#1D2530→#1F2630`, borda `#293241→#2E3440`, LiveHigh `#E85A45→#E8483F`, LiveMedium `#F2BB4C→#F5B841`, LiveLow `#7F8A9A→#8B93A1`, texto muted `#8C95A3→#8B93A1`

### Fase 2: Ícones Reais (build.gradle.kts + MainActivity.kt)
Adicionar `material-icons-extended` + substituir TODOS placeholders de texto ("O", "o", "!", "?", "F", "U") por `Icon` com ícones Material reais (LocationOn, Flag, People, Person, Notifications, Search, Star, PersonAdd, Lock, Navigation, Chat)

### Fase 3: Fotos com Coil (build.gradle.kts + MainActivity.kt)
Adicionar `io.coil-kt.coil3:coil-compose` + campo `photoSeed` no model Place + `AsyncImage` nas bolhas do mapa, detalhe do lugar, lista, e avatares de story com fallback de letra da categoria

### Fase 4: Anel Circular de Ocupação (MainActivity.kt)
Canvas.drawArc no BubbleMap ao redor de cada bolha mostrando a % de ocupação como um progresso circular (substitui a borda sólida atual)

### Fase 5: Toast de Notificação (MainActivity.kt)
ToastBanner composable no topo com notificação inline + pushNotification simulada após 3s

### Fase 6: Bordas Tracejadas (MainActivity.kt)
drawBehind com PathEffect.dashPathEffect no avatar "Seu story" e avatar de perfil

### Fase 7: Ajustes Tipográficos (Type.kt + locais)
Corrigir tamanhos de fonte para bater com o design JSX

### Fase 8: Barra de Protótipo (MainActivity.kt)
Mover StatusAndPresenceBar para fora do frame do celular (como no design JSX)
