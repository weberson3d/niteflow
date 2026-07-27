import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "content-type",
};

const html = (body: string, status = 200) => new Response(`<!doctype html>
<html lang="pt-BR"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Niteflow</title><style>body{font:16px/1.55 system-ui,sans-serif;max-width:760px;margin:40px auto;padding:0 20px;color:#172033}h1{margin-bottom:4px}h2{margin-top:28px}small{color:#596579}input,button{box-sizing:border-box;width:100%;padding:12px;font:inherit;margin:8px 0}button{background:#ff5d73;color:#fff;border:0;border-radius:8px;font-weight:700;cursor:pointer}a{color:#b3334b}</style></head><body>${body}</body></html>`, { status, headers: { ...cors, "Content-Type": "text/html; charset=utf-8" } });

const privacyPage = () => html(`
  <h1>Política de Privacidade — Niteflow</h1><small>Última atualização: 24 de julho de 2026</small>
  <p>O Niteflow ajuda você a descobrir lugares próximos e interagir com outras pessoas. Esta política explica como tratamos os dados usados para fornecer esses recursos.</p>
  <h2>Responsável e contato</h2><p>O Niteflow é responsável pelo tratamento descrito nesta política. Dúvidas, denúncias e solicitações de privacidade podem ser enviadas para <a href="mailto:weberson.v10@gmail.com">weberson.v10@gmail.com</a>.</p>
  <h2>Dados tratados</h2><p>Podemos tratar dados de conta do Google (identificador, nome, e-mail e foto, quando disponíveis), localização aproximada ou precisa, dados de presença em locais, conteúdo que você publica (stories, eventos e mensagens), denúncias, bloqueios e dados técnicos estritamente necessários para segurança e funcionamento.</p>
  <h2>Como usamos</h2><p>Usamos esses dados para autenticar sua conta, mostrar lugares próximos, calcular distância, permitir recursos sociais e de segurança, prevenir abuso e atender solicitações de suporte e exclusão.</p>
  <h2>Compartilhamento e fornecedores</h2><p>Usamos Firebase/Google para autenticação e localização, Supabase para armazenamento e processamento, Google Places para catálogo de lugares e Outscraper para dados de movimentação. Esses fornecedores recebem somente os dados necessários à função executada. Não vendemos dados pessoais. Conteúdo público e informações de perfil escolhidas por você podem ser visíveis a outros usuários conforme o recurso utilizado.</p>
  <h2>Localização</h2><p>A localização é usada enquanto o app está aberto. O rastreamento em segundo plano só é ativado por uma escolha explícita nas configurações e mostra uma notificação persistente. Você pode desativá-lo no app ou revogar a permissão nas configurações do Android.</p>
  <h2>Retenção e segurança</h2><p>Presenças e mensagens anônimas expiram conforme indicado no app. Stories expiram automaticamente. Dados de conta e conteúdo permanecem enquanto a conta estiver ativa ou pelo período necessário para prestar o serviço. Usamos conexões criptografadas e controles de acesso no servidor.</p>
  <h2>Exclusão</h2><p>Você pode excluir a conta e os dados associados no app em Configurações › Excluir conta. Também oferecemos uma solicitação pela web. Após uma solicitação válida, os dados são excluídos, salvo retenção limitada exigida por lei, segurança ou prevenção de abuso.</p>
  <p><a href="?page=delete-account">Solicitar exclusão de conta pela web</a></p>
  <p><a href="?page=terms">Termos de uso</a></p>
`);

const termsPage = () => html(`
  <h1>Termos de Uso — Niteflow</h1><small>Última atualização: 24 de julho de 2026</small>
  <p>Ao criar uma conta ou usar o Niteflow, você concorda com estes termos e com a Política de Privacidade.</p>
  <h2>Uso permitido</h2><p>Use o app de forma legal, respeitosa e segura. Você é responsável pelo conteúdo que publica e pelas interações que realiza.</p>
  <h2>Conteúdo proibido</h2><p>Não publique assédio, ameaças, discurso de ódio, conteúdo sexual ou exploratório, violência gráfica, fraude, spam, dados pessoais de terceiros, conteúdo ilegal ou que viole direitos autorais.</p>
  <h2>Localização e presença</h2><p>Os recursos de presença dependem da localização do dispositivo. Não use simulações, manipulações ou outras formas de enganar usuários sobre sua localização.</p>
  <h2>Denúncia, bloqueio e moderação</h2><p>O app oferece controles para denunciar conteúdo ou usuários e para bloquear pessoas. Podemos remover conteúdo, limitar recursos ou suspender contas quando houver violação destes termos ou risco à comunidade.</p>
  <h2>Disponibilidade</h2><p>Podemos alterar, suspender ou encerrar recursos para manutenção, segurança ou cumprimento legal. Informações de movimentação e localização podem conter imprecisões e não devem ser usadas em situações de emergência.</p>
  <h2>Contato</h2><p>Dúvidas sobre estes termos: <a href="mailto:weberson.v10@gmail.com">weberson.v10@gmail.com</a>.</p>
  <p><a href="?page=privacy">Política de privacidade</a></p>
`);

const deletePage = (notice = "") => html(`
  <h1>Solicitar exclusão da conta Niteflow</h1>
  <p>Informe o e-mail usado para entrar no Niteflow. A solicitação será registrada para atendimento. Para exclusão imediata, entre no app e use Configurações › Excluir conta.</p>
  ${notice ? `<p><strong>${notice}</strong></p>` : ""}
  <form method="post"><input name="email" type="email" autocomplete="email" required placeholder="seu@email.com"><button type="submit">Solicitar exclusão</button></form>
  <p><a href="?page=privacy">Política de privacidade</a></p>
`);

async function requestEmail(req: Request): Promise<string> {
  const contentType = req.headers.get("content-type") || "";
  if (contentType.includes("application/json")) return String((await req.json()).email || "");
  return String((await req.formData()).get("email") || "");
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  const page = new URL(req.url).searchParams.get("page");
  if (req.method === "GET") {
    if (page === "delete-account") return deletePage();
    if (page === "terms") return termsPage();
    return privacyPage();
  }
  if (req.method !== "POST") return html("<h1>Método não permitido</h1>", 405);
  try {
    const email = (await requestEmail(req)).trim().toLowerCase();
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) return deletePage("Informe um e-mail válido.");
    const db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!, { auth: { persistSession: false } });
    const { error } = await db.from("account_deletion_requests").insert({ email });
    if (error) throw error;
    return deletePage("Solicitação recebida. Vamos processá-la conforme esta política.");
  } catch (error) {
    console.error("account deletion request failed", error);
    return deletePage("Não foi possível registrar a solicitação agora. Tente novamente mais tarde.");
  }
});
