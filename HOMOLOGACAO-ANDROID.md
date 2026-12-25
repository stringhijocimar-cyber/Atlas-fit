# STRONGHI Motion 5.0.6 — homologação Android
Candidato de teste. Faça backup antes de instalar, especialmente se já usa a prévia. Abra Diário > Segurança e dados, exporte backup privado JSON e confirme que o arquivo está salvo fora do aplicativo. Não desinstale versão existente sem confirmar a recuperação dos dados. A 5.0.6 usa br.com.atlasfit.motionpreview506, distinta das prévias anteriores e da versão oficial 4.x, pois a assinatura de debug do CI mudou. Instale lado a lado e, no Diário, mescle o backup JSON. Fotos NÃO integram o JSON e permanecem no app anterior; conserve-o instalado.

| ID | Cenário | Resultado esperado |
| --- | --- | --- |
| H01 | Instalar e abrir no Android, ler versão | Identidade 5.0.6, sem encerramento; versão 4.7 intacta |
| H02 | Conferir backup, histórico, bioimpedância | Registros e fichas anteriores intactos após atualização/migração |
| H03 | Abrir Fly, caminhada, supino inclinado | Poses aprovadas preservadas, duas fases, sem 3D |
| H04 | Abrir 40 novos exercícios (lista em ExpandedCatalog) | Duas poses distintas, músculo correto, aparelho correto e alinhamento coerente; marcar ajustes por exercício |
| H05 | Guia visual com marcadores e ficha técnica | Dois pontos por fase legíveis no aparelho, sem cortes, texto específico |
| H06 | Pausa/reinício/lento, isometrias | Duas fases; sustentação estática, sem quatro fases |
| H07 | Agenda: semana anterior/próxima/hoje e tocar dia | Barra semanal igual à do início, abre dia correto |
| H08 | Sem rede, Coach academia com polia mas sem peck deck | Ficha gerada localmente, sem sugerir peck deck |
| H09 | Calistenia casa sem equipamento; ar livre; local misto | Somente opções compatíveis, coberturas parciais explícitas |
| H10 | Iniciante e adulto 65+, evitar impacto/chão | Filtros respeitados, equilíbrio com apoio quando disponível |
| H11 | Histórico de 28 dias ligado/desligado e recuperação baixa | Adaptação por familiaridade; recuperação baixa reduz séries e teto para 24 min |
| H12 | Comparar bioimpedância de mesma origem e de origem diferente | Tendências comparáveis apenas com mesma origem; não prescreve dieta/carga |
| H13 | Trocar/adicionar/remover, aplicar 1/4 semanas | Tempo e equipamentos respeitados; sessões e rascunhos preservados |
| H14 | Conectar gateway inexistente ou cancelar autorização | Plano offline mantido, sem envio sem consentimento |
| H15 | Gateway real configurado (após deploy), autorizar sugestão | Alternativas válidas, revisão prévia, aceitar ou manter; nunca guarda token |
| H16 | Registrar treino, cronômetro, descanso e histórico | Dados persistem após fechar/reabrir |
| H17 | Abrir 10 guias consecutivos por 1 min | Imagens legíveis, sem travamento ou lentidão percebida |

Anotar modelo, Android, resultado Aprovado/Ajustar/Bloqueado e observação por item. H04 e H05 exigem avaliação visual e técnica; aprovação de tela isolada não equivale a homologação operacional. H15 depende de publicação autorizada do gateway e API real. Não promover para produção sem finalizar assinatura oficial, migração, revisão de execução e ensaio ponta a ponta.

## 5.0.7 — roteiro de homologação física (pendente)
1. Instalar ao lado da versão anterior; verificar histórico antigo intacto e importar backup JSON.
2. Abrir Treino > Biblioteca / Explorar calistenia; filtrar Sem equipamento; observar posicionamento de cada uma das 32 novas poses e dicas.
3. Ajustes > Coach: selecionar academia segunda (45 min), calistenia em casa terça (15 min), ao ar livre sábado (30 min); marcar equipamentos por local. Confirmar seleção, revisar cobertura, justificativa, metas de 4/12/24 semanas.
4. Editar ficha programada: trocar, retirar, acrescentar e reordenar; bloquear excesso de tempo e duplicidade. Salvar, reabrir agenda e conferir persistência.
5. Iniciar ficha, navegar e fechar/reabrir; conferir barra de tempo real, registro, pausas, snapshots e ausência de alteração retroativa. Verificar registro parcialmente concluído e tempo excedido (não interromper automaticamente).
6. Conferir aderência ao bloco, replanejamento e backup/restauração dos novos campos; testar offline e gateway opcional apenas com servidor próprio.
7. Conferir 6 abas no celular em telas estreitas, texto, toque e acessibilidade.


## 5.1.1 — acompanhamento de esforço e treino real
- Registrar séries com repetições, carga e esforço percebido opcional; sair e retomar, salvar, reabrir detalhes e restaurar backup. Entradas legadas continuam sem esforço, sem inferência.
- Conferir a última sessão recente por exercício (até 28 dias), com séries separadas, inclusive carga/repetições ausentes; sem comparar registros resumidos como séries reais.
- Dois dias distintos, mesma ficha, séries com valores iguais e esforço leve: sinal de conversa sobre progressão, nunca carga automática. Não considerar registros incompletos, dia duplicado, futuro ou antigo.
- Dor na última avaliação recente: não repetir movimento doloroso; gerar nova ficha com histórico ligado e verificar exclusão do exercício, mesmo após registro sem avaliação; conferir justificativa e cobertura parcial. Feedback é salvo junto de séries realizadas, não é registro clínico.
- Esforço alto: revisar recuperação e técnica; histórico desligado: Coach não usa sinais. Verificar modo local e lista elegível para IA opcional.
- Confirmar instalação isolada da versão 5.1.1; importar backup se desejar migrar. Homologação física ainda necessária.

## 5.1.2 — seleção e gestão de avaliações
- Importar Excel/PDF/imagem/JSON com mais de um registro; confirmar que nenhum é gravado antes da seleção e confirmação.
- Selecionar todos, limpar, escolher avaliações em páginas distintas; abrir uma e desmarcar campos (incluindo unidades associadas), corrigir data e valores, voltar sem alterar ou confirmar. Importar apenas o conjunto escolhido. Cancelar deve manter histórico inalterado.
- Conferir histórico por data/horário com três indicadores e travessão quando não medidos; tocar cartão para detalhes completos; gráficos continuam acessíveis.
- Escolher múltiplos registros, cancelar exclusão, depois confirmar; verificar que avaliações não marcadas, inclusive outra hora no mesmo dia, e todos os treinos/metas permanecem.
- Importar novamente a mesma pesagem identificada por origem/data/horário e verificar que somente campos ausentes são complementados; não substituir valores originais. Zeros de composição que representam ausência não devem aparecer como medição.
- Verificar exclusão do registro legado e ausência de reaparecimento por espelho; conflito de edição com data/origem existente não deve apagar outra avaliação.
- Instalar candidata independente, importar backup, validar em telefone e conferir telas estreitas/acessibilidade.

## 5.1.3 — periodização adaptativa (revisão semanal local)
- Confirmar plano de 1 ou 4 semanas; conferir aviso na tela inicial e em Ajustes → Periodização. Antes de fechar os primeiros sete dias não deve haver proposta.
- Registrar exercícios, séries e esforço durante a semana. Ao fechar uma semana, verificar total previsto, fichas com registro, fichas com todos os exercícios registrados, minutos e feedback; ausência de dados não deve contar como concluído.
- Recuperação boa e dois registros de séries comparáveis com esforço leve: no máximo um exercício pode receber uma meta de +1 repetição dentro da faixa existente, sem alterar carga; falta de dados, ambientes diferentes, recuperação normal ou técnica não confirmada bloqueiam aumento.
- Recuperação baixa ou esforço alto: conferir redução estruturada de séries ou minutos, ou aviso para rever manualmente. Dor registrada: retirada preventiva do movimento, sem substituição terapêutica. Se ficha ficar vazia, sugerir descanso.
- Revisar antes/depois e cancelar; verificar que nada mudou. Confirmar, verificar só datas futuras livres, não modificar hoje, sessões, rascunhos, snapshots ou overrides conflitantes.
- Encerrar bloco de uma semana: proposta de renovação de uma semana alinhada aos dias da ficha anterior; preservar datas com alterações explícitas. Conferir histórico de revisão e backup/restore; não aplicar duas vezes a mesma revisão.
- Comparar bioimpedância somente quando consentida e disponível; não aumentar intensidade devido apenas à composição corporal. Testar no celular; a revisão é manual dentro do app, não notificação em segundo plano.
