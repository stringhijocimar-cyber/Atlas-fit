# STRONGHI Coach híbrido — ativação opcional

O APK utiliza um Coach local por padrão. A IA conectada precisa de um gateway HTTPS operacional, hospedagem, conta de API OpenAI com faturamento independente do ChatGPT e um modelo compatível com Structured Outputs na Responses API. **Não existe gateway público provisionado nesta prévia.** Não coloque a chave OpenAI no APK, em mensagens ou no Git.

## Implantação pessoal (exemplo)

1. Hospede `coach_server.py` em servidor confiável com Python 3.11+, como serviço supervisionado. Defina segredos no gerenciador do servidor: `OPENAI_API_KEY`, `OPENAI_MODEL` (modelo que sua conta autoriza e que suporta Structured Outputs), `STRONGHI_COACH_TOKEN` (aleatório, mínimo 32 caracteres). Gere o token localmente com `python -c 'import secrets;print(secrets.token_urlsafe(32))'`. Não registre os segredos.
2. Execute `python coach_server.py`. O serviço escuta somente 127.0.0.1:8080 por padrão. Configure um proxy HTTPS com certificado válido, timeout de 60 segundos, limites de requisição e roteamento exclusivo de POST /v1/coach/refine para loopback. Bloqueie a porta interna externamente.
3. No STRONGHI, gere um plano offline. Em IA conectada, informe `https://SEU-DOMINIO/v1/coach/refine` e o token do gateway (não a chave OpenAI). Leia e confirme o envio mínimo; revise as alterações antes de aplicar.
4. Revogue/rotacione o token se exposto. O gateway inclui limite global de 5 solicitações/minuto para uso pessoal, mas uma implantação pública exige autenticação individual, controle de abuso/custos, política de retenção, segurança e revisão LGPD.

## Dados e segurança

A requisição inclui objetivo/nível/prioridade, recuperação auto-informada e grupos/IDs de alternativas permitidas, com familiaridade agregada. Não inclui valores ou laudos de bioimpedância, peso, nome, idade exata, datas, cargas nem registros brutos. Mesmo esses dados mínimos saem do aparelho somente após autorização para uma solicitação. A API recebe `store:false`; isso não promete retenção zero. Confira política de dados do provedor e da hospedagem. Não há armazenamento do token no app nem logs de corpos no gateway. HTTPS, token e resposta JSON estruturada são exigidos; o servidor e o cliente rejeitam escolhas fora do conjunto e duplicadas. O cliente mantém as prescrições/tempo e apresenta revisão. Falha, recusa ou falta de rede preservam a proposta offline.

## Teste

`python -m unittest -v test_coach_server.py` testa validação, schema e autenticação sem fazer chamada real. Teste integração real somente com serviço implantado e autorização; use perfil de teste sem dados pessoais. Referências: https://developers.openai.com/api/docs/guides/structured-outputs ; https://developers.openai.com/api/reference/overview .
