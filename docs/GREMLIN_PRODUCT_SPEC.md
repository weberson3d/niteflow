# Gremlin — especificação autoritativa do produto

Esta especificação tem prioridade sobre propostas anteriores deste worktree. O Gremlin deve ser entregue como aplicativo Android completo e funcional, e não apenas como demonstração visual.

## Identidade e resultado principal

- Nome: **Gremlin**.
- Slogan: **Seu próximo lugar começa aqui.**
- Propósito: ajudar o usuário a decidir rapidamente qual é o melhor lugar para sair naquele dia.
- Escopo de lugares: bares, restaurantes, cafeterias, baladas, eventos, parques, pontos turísticos e outras opções de lazer.
- Resultado principal: o usuário abre o Gremlin sem saber onde ir e recebe, em poucos segundos, uma escolha personalizada, confiável e adequada ao momento.
- Visual jovem, urbano e marcante, com fundo escuro, laranja como cor principal, cards grandes, boas fotos, textos claros e poucas informações por vez.

## Escolha do Gremlin

A experiência principal destaca primeiro o lugar com maior chance de agradar, em vez de mostrar dezenas de opções iguais. A recomendação apresenta:

- foto, nome, categoria, distância, faixa de preço, nota e horário;
- nível de movimento;
- motivos claros da recomendação;
- ações `Ver detalhes`, `Abrir no Google Maps` e `Quero outra opção`.

Exemplos de motivos: compatibilidade com música ao vivo, estar aberto e movimentado, semelhança com escolhas anteriores, proximidade e boa avaliação recente.

Ao pedir outra opção, o usuário informa implicitamente uma recusa. O sistema deve aprender com ela. Também deve existir `Não gostei dessa recomendação`, com escolha de motivo.

## Intenção do momento

O modo `O que você quer fazer agora?` oferece escolhas rápidas e visuais:

- Comer bem;
- Beber e conversar;
- Lugar movimentado;
- Lugar tranquilo;
- Música ao vivo;
- Encontro a dois;
- Sair com amigos;
- Passeio em família;
- Conhecer a cidade;
- Surpreenda-me.

A intenção é temporária e deve ser combinada com as preferências permanentes.

## Entrada e personalização

Permitir cadastro e entrada por e-mail, Google ou como visitante. Firebase será usado exclusivamente para cadastro, login e recuperação de acesso.

No primeiro acesso, coletar:

- tipos de comida;
- estilos de música;
- preferência por ambientes tranquilos ou movimentados;
- faixa de preço;
- distância máxima;
- companhia habitual: sozinho, amigos, família ou parceiro;
- tipos de lugares que não deseja receber.

## Recomendação inteligente

O modelo de recomendação deve aprender com:

- visualizações e tempo observado;
- recomendações aceitas, recusadas e respectivos motivos;
- favoritos, pesquisas e filtros;
- visitas confirmadas;
- avaliações e comentários;
- fotos e vídeos publicados;
- categorias inferidas pelo uso e preços preferidos;
- dias e horários de uso e de saída;
- abertura de rota;
- pessoas e perfis com gostos semelhantes.

O ranking deve combinar contexto, preferências e comportamento, equilibrar familiaridade e descoberta e evitar repetição excessiva. Toda recomendação deve ter explicações compreensíveis.

## Home

Após a Escolha do Gremlin, exibir seções curtas:

- Acontecendo agora;
- Em alta na cidade;
- Próximos de você;
- Eventos de hoje;
- Lugares tranquilos;
- Lugares movimentados;
- Novidades que combinam com você;
- Bem avaliados por pessoas parecidas com você;
- Lugares salvos.

## Pesquisa e filtros

Pesquisar por nome, categoria, bairro ou cidade. Disponibilizar filtros de:

- aberto agora;
- categoria;
- distância e tempo estimado para chegar;
- faixa de preço;
- avaliação;
- nível de movimento;
- música ao vivo;
- ambiente interno ou externo;
- encontro;
- família;
- acessibilidade;
- eventos de hoje.

Os filtros mais usados devem aparecer como atalhos para evitar telas cheias.

## Página do lugar

Cada lugar deve mostrar:

- nome, fotos, descrição e categoria;
- endereço, distância, horário e faixa de preço;
- nota geral e nível de movimento;
- eventos do dia;
- avaliações recentes;
- fotos e vídeos de visitantes;
- contato;
- salvar, compartilhar, confirmar visita, avaliar e abrir no Google Maps.

O Google Maps deve abrir diretamente o estabelecimento e permitir iniciar a rota.

## Pulso do lugar

O Pulso informa:

- Tranquilo;
- Começando a movimentar;
- Movimentado;
- Muito movimentado.

A estimativa considera visitas confirmadas, check-ins, avaliações, comentários e publicações recentes. Sempre exibir o horário da atualização e confiança baixa, média ou alta.

## Visitas, avaliações e publicações

Após visitar um lugar, permitir:

- nota geral;
- notas de atendimento, ambiente, preço e experiência;
- comentário;
- fotos e vídeos;
- nível de movimento observado;
- companhia;
- recomendação para tipos de pessoas.

Conteúdo feito durante ou depois de uma visita confirmada recebe o selo `Visita confirmada`.

## Agora na cidade

Feed personalizado com:

- fotos e vídeos recentes;
- eventos;
- lugares começando a movimentar;
- publicações de amigos;
- pessoas com gostos semelhantes;
- novos estabelecimentos;
- recomendações da comunidade.

Priorizar conteúdo recente, próximo e relevante, sem copiar mecanicamente outra rede social.

## Perfil e recursos sociais

O perfil representa a história do usuário:

- foto e biografia;
- categorias e padrões de uso inferidos de forma privada;
- lugares visitados e cidades conhecidas;
- publicações, avaliações e favoritos;
- listas personalizadas;
- conquistas e estatísticas;
- linha do tempo de experiências.

Cada informação pode ser pública, privada ou visível apenas para amigos.

Recursos sociais obrigatórios:

- seguir usuários e adicionar amigos;
- curtir e comentar publicações;
- compartilhar lugares;
- listas como `Quero conhecer` e `Melhores bares`;
- recomendações de amigos;
- bloquear usuários e denunciar conteúdo;
- controlar a privacidade do perfil.

## Responsabilidade dos serviços

### Firebase

Uso exclusivo para:

- cadastro;
- login;
- recuperação de acesso.

### Supabase

Responsável por:

- perfis e preferências;
- estabelecimentos;
- avaliações e comentários;
- favoritos e listas;
- histórico e confirmação de visitas;
- fotos e vídeos;
- feed e eventos;
- interações sociais;
- recomendações e sinais de aprendizado;
- Pulso e movimento;
- denúncias, bloqueios e moderação.

## Telas obrigatórias

Todas devem estar conectadas e funcionais:

1. Abertura;
2. Boas-vindas;
3. Cadastro;
4. Login;
5. Recuperação de senha;
6. Personalização inicial;
7. Escolha do Gremlin;
8. Home;
9. Pesquisa;
10. Filtros;
11. Lista de lugares;
12. Detalhes do lugar;
13. Avaliações;
14. Criação de publicação;
15. Feed da cidade;
16. Favoritos;
17. Histórico de visitas;
18. Perfil;
19. Perfil de outros usuários;
20. Amigos e seguidores;
21. Central de atividades;
22. Configurações e privacidade;
23. Denúncia e bloqueio.

## Critérios obrigatórios de entrega

- Todas as telas, botões, filtros e navegações funcionam.
- Existem estados de carregamento, erro, falta de internet, permissão de localização, listas vazias e confirmação de ações.
- O fluxo completo permite entrar, informar gostos, receber recomendação, encontrar o lugar, abrir o Google Maps, confirmar visita, publicar avaliação e observar essa atividade influenciar as próximas recomendações.
- Dados e mudanças relevantes persistem no serviço correto.
- Privacidade, bloqueio, denúncia e moderação fazem parte do fluxo real, não apenas da interface.
