# Niteflow

## Projeto

- Aplicativo Android em Kotlin com Jetpack Compose.
- Módulo principal: `app`.
- Não versionar arquivos locais, credenciais, keystores ou artefatos de build.

## Especificação prioritária do produto

- O produto deste worktree é o **Gremlin**.
- A especificação autoritativa está em `docs/GREMLIN_PRODUCT_SPEC.md` e tem prioridade sobre nomes, navegação, fluxos e decisões de produto legadas do Niteflow/Atlas.
- Implemente a especificação como produto funcional de ponta a ponta, não como demonstração visual.
- Preserve somente infraestrutura e recursos legados que sejam compatíveis com a experiência e os limites definidos para o Gremlin.
- Firebase é exclusivo para cadastro, login e recuperação de acesso. Perfis, preferências, catálogo, conteúdo, interações, recomendações, movimento e moderação pertencem ao Supabase.
- Não declare uma função concluída sem validar navegação, persistência, carregamento, erro, offline, listas vazias e confirmação das ações relevantes.

## Configuração local

- `local.properties` contém o caminho do Android SDK e as chaves locais.
- O keystore de depuração fica em `app/auria-debug.jks` e é ignorado pelo Git.
- A configuração de assinatura já está definida em `app/build.gradle.kts`; não altere credenciais de assinatura sem autorização explícita.

## Compilação e validação

Use Java 21 e o Android SDK configurado em `local.properties`.

```bash
./gradlew --no-daemon --max-workers=2 assembleDebug --console=plain
```

- APK de depuração: `app/build/outputs/apk/debug/app-debug.apk`.
- Valide a assinatura com `apksigner verify --print-certs` quando gerar um APK para instalação.

## Entrega para o celular

- Mantenha `/home/ubuntu/n.apk` apontando para o APK recém-gerado.
- O comando preferido no Termux é:

```bash
scp ubuntu@163.176.185.45:n.apk n.apk
termux-open n.apk
```

## Notificações

- O horário relativo deve usar `created_at` retornado pela API, nunca um texto fixo como `agora`.
- Quando a tela de notificações estiver aberta, atualize o horário relativo periodicamente.

## Sistema de design

- Use os tokens e componentes de `app/src/main/java/com/niteflow/app/ui/theme/DesignSystem.kt`.
- Cores semânticas ficam em `Color.kt`; evite adicionar novos valores `Color(0x...)` diretamente nas telas.
- Tipografia, formas, campos, cabeçalhos, abas e estados vazios devem ser compartilhados entre fluxos.
- Preserve uma hierarquia visual simples: uma ação primária por contexto, listas abertas e controles compactos.
