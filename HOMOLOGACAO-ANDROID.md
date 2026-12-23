# STRONGHI Motion 5.0.6 — homologação Android
Candidato de teste. Faça backup antes de instalar, especialmente se já usa a prévia. Abra Evolução / Controle, exporte backup privado JSON e confirme que o arquivo está salvo fora do aplicativo. Não desinstale versão existente sem confirmar a recuperação dos dados. A prévia usa br.com.atlasfit.motionpreview, distinta da versão oficial 4.x; atualizar a prévia exige assinatura compatível. Se incompatível, não force instalação; migre somente com backup confirmado.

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
