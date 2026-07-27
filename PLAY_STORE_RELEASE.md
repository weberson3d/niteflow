# Publicação do Niteflow no Google Play

## URLs públicas

- Política de privacidade: `https://niteflow-legal.weberson-desenvolved.chatgpt.site/privacy`
- Termos de uso: `https://niteflow-legal.weberson-desenvolved.chatgpt.site/terms`
- Exclusão de conta: `https://niteflow-legal.weberson-desenvolved.chatgpt.site/delete-account`
- Contato: `weberson.v10@gmail.com`

## Segurança dos dados

Marque que o app coleta dados e que os dados são criptografados em trânsito.
Marque também que o usuário pode solicitar a exclusão dos dados.

Dados coletados para funcionalidade do app:

- Informações pessoais: nome, e-mail, identificador e foto do perfil.
- Localização: aproximada e precisa.
- Fotos e vídeos: stories publicados pelo usuário.
- Mensagens: chat de amigos, chat de local e mensagens anônimas.
- Atividade no app: eventos, presença, amizades, bloqueios e denúncias.
- Identificadores: identificador da conta Firebase.

Fornecedores usados: Firebase/Google, Supabase, Google Places e Outscraper. O
app não contém SDK de anúncios nem SDK de analytics.

## Declarações no Play Console

- Localização é funcionalidade principal para lugares próximos e presença.
- A localização é usada enquanto o app está aberto para atualizar lugares
  próximos, distância e presença. Não há rastreamento contínuo em segundo plano
  nem notificação persistente de localização.
- O app contém conteúdo gerado por usuários e oferece denúncia de usuários,
  mensagens, stories e eventos, além de bloqueio.
- O app permite criar conta com Google e excluir a conta dentro do app e pela web.
- Público-alvo recomendado: 18 anos ou mais. Não declarar o app como direcionado
  a crianças.
- Anúncios: não contém anúncios.

## Instruções para revisão

Forneça ao revisor uma conta Google de teste. Explique que:

1. A localização é solicitada na primeira abertura para mostrar lugares próximos.
2. A localização é atualizada somente enquanto o app está aberto.
3. Configurações > Excluir conta remove a conta e os dados.
4. Conteúdo de terceiros mostra a opção Denunciar; perfis permitem denunciar e
   bloquear.

## Artefato

Envie o arquivo `app/build/outputs/bundle/release/app-release.aab`. Ative o Play
App Signing e guarde o keystore de upload fora do repositório.
