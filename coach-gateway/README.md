# STRONGHI Coach híbrido — ativação opcional

O APK utiliza um Coach local por padrão. A IA conectada precisa de um gateway HTTPS operacional, hospedagem, conta de API OpenAI com faturamento independente do ChatGPT e um modelo compatível com Structured Outputs na Responses API. **O gateway está preparado para implantação; o endereço público só existirá após aprovação e implantação na conta de hospedagem.** Não coloque a chave OpenAI no APK, em mensagens ou no Git.

## Implantação no Render (prévia pessoal)

O arquivo `render.yaml` na raiz do repositório descreve um único Web Service Python, plano gratuito, branch `stronghi-5.0-motion-preview`, sem banco e sem implantação automática. O código define `STRONGHI_BIND_HOST=0.0.0.0` somente para o serviço gerenciado; o proxy Render fornece HTTPS. O Render atribui a porta por `PORT`.

1. Conecte o Render ao repositório e crie um Blueprint usando essa branch; revise o plano e os termos antes de confirmar.
2. Configure `OPENAI_API_KEY` no gerenciador de segredos do serviço (chave de projeto dedicada à prévia); o Blueprint declara `sync: false`, portanto o valor não existe no Git. O modelo inicial é `gpt-5.4-mini`, configurável em `OPENAI_MODEL`. Confirme disponibilidade e faturamento da sua conta.
3. O Render gera `STRONGHI_COACH_TOKEN` aleatoriamente. Consulte-o somente no painel Environment do serviço; não publique, não coloque a chave OpenAI no app e não envie nenhum dos segredos por chat.
4. Use o domínio HTTPS exibido pelo Render, sem inventar endereço. Abra `/healthz`: deve retornar {"status":"ok","service":"stronghi-coach","protocol":1}. Isso confirma apenas a disponibilidade HTTP, sem consumir a API.
5. No Android 5.0.7 ou superior: Ajustes > IA conectada (opcional), salve `https://DOMINIO-REAL/v1/coach/refine`. Gere um plano, selecione Solicitar sugestão da IA, informe o token do gateway e autorize o envio mínimo.
6. Antes da primeira consulta em um servidor gratuito inativo, abra /healthz e espere a resposta JSON. A inicialização do Render gratuito após inatividade pode levar aproximadamente um minuto e exceder o timeout do APK; nesse caso, preserve o plano local e tente novamente após o serviço acordar.

O limite inicial é 20 tentativas de modelo por janela de 24 horas e 5 por minuto, com no máximo 2 consultas simultâneas, **por processo**. Requisições inválidas ou sem token não usam a API. O contador em memória reinicia em redeploy, suspensão ou reinício, portanto não é um teto financeiro garantido. Configure orçamento e alertas do projeto OpenAI; monitore uso e suspenda o serviço se necessário. Para uso multiusuário são necessários autenticação individual, limitação persistente, controle financeiro e revisão de segurança e privacidade. O projeto não armazena treinos ou medidas no servidor.

Referências oficiais: https://render.com/docs/blueprint-spec ; https://render.com/docs/free ; https://developers.openai.com/api/docs/quickstart ; https://developers.openai.com/api/docs/models/gpt-5.4-mini.

## Implantação em servidor próprio (exemplo)

1. Hospede `coach_server.py` em servidor confiável com Python 3.11+, como serviço supervisionado. Defina segredos no gerenciador do servidor: `OPENAI_API_KEY`, `OPENAI_MODEL` (modelo que sua conta autoriza e que suporta Structured Outputs), `STRONGHI_COACH_TOKEN` (aleatório, mínimo 32 caracteres). Gere o token localmente com `python -c 'import secrets;print(secrets.token_urlsafe(32))'`. Não registre os segredos.
2. Execute `python coach_server.py`. O serviço escuta somente 127.0.0.1:8080 por padrão. Configure um proxy HTTPS com certificado válido, timeout de 60 segundos, limites de requisição e roteamento exclusivo de POST /v1/coach/refine para loopback. Bloqueie a porta interna externamente.
3. No STRONGHI, gere um plano offline. Em IA conectada, informe `https://SEU-DOMINIO/v1/coach/refine` e o token do gateway (não a chave OpenAI). Leia e confirme o envio mínimo; revise as alterações antes de aplicar.
4. Revogue/rotacione o token se exposto. O gateway inclui limites por processo de 5 solicitações/minuto e uma janela diária configurável para uso pessoal, mas uma implantação pública exige autenticação individual, controle de abuso/custos, política de retenção, segurança e revisão LGPD.

## Dados e segurança

A requisição inclui objetivo/nível/prioridade, recuperação auto-informada e grupos/IDs de alternativas permitidas, com familiaridade agregada. Não inclui valores ou laudos de bioimpedância, peso, nome, idade exata, datas, cargas nem registros brutos. Mesmo esses dados mínimos saem do aparelho somente após autorização para uma solicitação. A API recebe `store:false`; isso não promete retenção zero. Confira política de dados do provedor e da hospedagem. Não há armazenamento do token no app nem logs de corpos no gateway. HTTPS, token e resposta JSON estruturada são exigidos; o servidor e o cliente rejeitam escolhas fora do conjunto e duplicadas. O cliente mantém as prescrições/tempo e apresenta revisão. Falha, recusa ou falta de rede preservam a proposta offline.

## Teste

`python -m unittest -v test_coach_server.py` testa validação, schema, autenticação, liveness HTTP, falha do provedor e limite de uso sem fazer chamada real. Teste integração real somente com serviço implantado e autorização; use perfil de teste sem dados pessoais. Referências: https://developers.openai.com/api/docs/guides/structured-outputs ; https://developers.openai.com/api/reference/overview .
