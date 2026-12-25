# STRONGHI Motion — prévia 5.0.0

**Branch de teste, não mesclar como está.** A fonte em `main` é 4.5; as releases 4.6–4.9 guardam APKs, sem os respectivos fontes. Esta prévia tem identificador `br.com.atlasfit.motionpreview` para instalar separadamente e não tocar nos registros do aplicativo original. Não é uma atualização da versão 4.7 ou 4.9.

## Mudanças em 3D

- Skinning experimental por quaternions duais para preservar melhor o volume local. Na tela de cada animação, alternar "Malha: preservar volume" e "Malha: original (comparação)".
- Projeto piloto da caminhada: ciclo contínuo de duas passadas, apoio de 60%, passagem do pé, flexão do pé, oscilação oposta dos braços, tronco/pelve e deslocamento sincronizado da superfície da esteira. Altura da sola calculada a partir dos vértices próximos do pé.
- Iluminação e regiões musculares suavizadas na caminhada, nova aparência simplificada da esteira e câmera inicial quase lateral.
- Poses 2D originais, opções de câmera e vídeo permanecem. Os demais exercícios mantêm suas trajetórias anteriores; somente a deformação experimental é compartilhada.

## Validação antes de ampliar

- Compilar e executar `gradle --no-daemon testDebugUnitTest assembleDebug`.
- Testar em Android com alongamento, zoom, rotação, pausa, velocidade lenta e alternância da malha.
- Observar o ciclo completo de perfil e frente: pés não devem atravessar a esteira, quadril não deve saltar e o corpo deve manter volume sem movimentos robóticos.
- Comparar agachamento, supino inclinado, tríceps e exercícios de casa entre os dois métodos de malha. Avaliar contato com aparelhos e possíveis saliências/deformações.
- Apenas depois de aprovar a prova visual, consolidar a fonte 4.9, reassinar corretamente, revisar trajetórias restantes e restaurar o identificador e versão oficiais.

Os métodos são ilustrações procedurais sobre a malha existente, não captura de movimento, não modelo fotorealista nem validação biomecânica.


## 5.0.1 — Athlete + fases
Feedback de homologação: 51/51 animações requerem ajuste visual; pausa, cronômetro, fluidez e isolamento aprovados pelo usuário. Não declarar animações aprovadas sem reteste.
- Modelo ATLASMESH2 (14.517 vértices / 26.756 faces), mapas de cor, normal e especular recuperados da release 4.9, licença CC0 preservada. O arquivo .deflate é o conteúdo original athlete.mesh comprimido; descompressão raw no Android. Fallback para human.mesh se arquivo não estiver disponível. Material anatômico cinza, detalhes de pele e iluminação em tempo real; o novo shader foi compilado e linkado em Mesa OpenGL ES 2.0, ainda precisa de teste no Android.
- Quatro posições manuais no visualizador 3D dos 51 exercícios; ciclo completo para cardio e quatro pontos do gesto para força. Isometrias não têm quatro poses distintas. Pausa/reinício/velocidade preservados.
- Caminhada em esteira: sequência piloto de quatro renders independentes, sem interpolação de bitmap. As poses clássicas ficam acessíveis. Elevação frontal, supino inclinado e fly têm os pares HD recuperados do APK 4.9. Outras poses antigas continuam com duas imagens.
- Caminhada e marcha em casa passam a usar o ciclo de apoio/balanço e braços da esteira, adaptado ao chão.
- **Não é captura de movimento ou novo rig clínico:** 12 transformações ósseas, mãos e equipamentos simplificados, regiões musculares aproximadas. Não é uma homologação visual. A malha é a mesma base texturizada da 4.9, não um personagem fotorrealista novo. As trajetórias dos demais exercícios continuam para revisão individual.
- APK de prévia isolada continua com package br.com.atlasfit.motionpreview. Não mesclar antes de resolver fonte 4.9 e assinatura da versão oficial.


## 5.0.2 — melhoria visual em andamento
- Feedback: preservar a apresentação em duas fases HD; remover sequência experimental de quatro imagens da esteira.
- Novo mesh local ATLASMESH3 (17.290 vértices, 31.691 triângulos) com escultura suave e peças de roupa/tênis/cabelo, preservando rig e UVs. Continua com fallback para 4.9 e 4.5.
- Pele em cor natural, textura de normais, materiais separados e iluminação key/fill/rim; equipamento arredondado e normal correta sob escala.
- Fly: equipamento dedicado com braços articulados, pilha de pesos, apoios e acabamentos; câmera inicial frontal. Não é reprodução fotorrealista da ilustração de referência. As mãos ainda não têm rig de dedos; demais aparelhos mantêm a estrutura anterior.
- Identificador de teste permanece isolado da 4.7; não mesclar na main.

## 5.0.3 — Fichas técnicas e duas poses realistas

Feedback de Jocimar: retirar o visualizador 3D de todos os exercícios e priorizar imagens de duas fases com o estilo do Fly. A interface não abre mais o 3D nem a interpolação experimental; as poses são imagens independentes exibidas em sequência. Mantidos os controles de pausa, fases e ritmo normal/lento. A versão de teste continua isolada da instalação 4.7.

- Ficha técnica individual para os 53 IDs (inclusive as opções genéricas de mobilidade e pesos). Inclui objetivo/mecanismo, benefícios, preparação, execução, erros e tipo de estímulo. Cardio e estabilidade são distinguidos de hipertrofia.
- 12 ilustrações anatômicas regionais geradas para o projeto, exibidas conforme o exercício; o verde é localização aproximada, não medição de ativação muscular. As imagens não são fotografias clínicas.
- As três duplas HD aprovadas (Fly, elevação frontal e supino inclinado) são preservadas sem alterações. Os demais pares novos são ilustrações geradas a partir das referências originais ou das instruções do catálogo.
- Base original preservada como fallback caso imagens novas estejam ausentes. As poses não são vídeos nem captura de movimento. A revisão visual é preliminar e precisa de homologação prática por um profissional de Educação Física.
- Referências gerais para o conteúdo técnico: ACSM, [Resistance Training Guidelines Update 2026](https://acsm.org/resistance-training-guidelines-update-2026/); ACE, [Exercise Library](https://www.acefitness.org/resources/everyone/exercise-library/). Textos originais em português; não se trata de prescrição individual.
- Nesta versão são 50 novas duplas de imagens (26 para casa e 24 para academia/variantes) e as 3 duplas HD aprovadas, totalizando 106 poses. A resolução individual varia de aproximadamente 309 a 887 pixels conforme a origem, sem alegar que todos os arquivos são 887 × 887. Cada par foi checado visualmente para identidade do exercício; ajustes nas articulações, proporções e aparelhos permanecem sujeitos a homologação técnica.
- Renderizadores 3D não fazem mais parte da interface nem do pacote: classes de visualização e seus modelos/texturas e a sequência experimental de quatro fases foram retirados. O histórico Git mantém as versões de teste anteriores.

### 5.0.4 — Guia visual de execução

- Novo guia separado das poses limpas, acessível pela ficha, animação e detalhes técnicos.
- Todos os 53 exercícios recebem dois pontos de atenção por fase, com texto específico para ambas as poses (212 referências ilustrativas). Setas indicativas em movimentos selecionados, somente no início; prancha e ciclos sem sentido linear permanecem sem seta.
- Anotações em coordenadas relativas à ilustração, independentes do tamanho da tela e sem modificar as imagens. Marcação orientativa, não captura de movimento nem medição de ângulos articulares. As poses geradas e as marcações ainda requerem homologação visual e técnica em dispositivo real.
- Mantém duas fases, ficha técnica, anatomia, controles de reprodução e identidade da prévia isolada. Nenhum retorno ao 3D.

### 5.0.5 — Coach e calendário
- Agenda semanal compartilhada com Início, toque para abrir dia, hoje/anterior/próxima, status e totais da semana.
- Coach local por regras (não LLM): idade adulta, objetivo, experiência, foco, tempo, preferências de impacto/chão, dias e localização independentes; equipamentos específicos confirmados por local.
- 40 novas fichas de técnica e músculos, total 93 exercícios no acervo (53 com poses realistas e anotações já existentes; as 40 novas fichas são textuais com atlas regional e pesquisa de vídeo, sem reutilização de poses de outro exercício).
- Revisão de bioimpedância: última leitura, tendência somente entre origens identificadas iguais, unidades, massa livre de gordura calculada quando pertinente; não determina diagnóstico, dieta, carga ou intensidade. Propostas conservadoras para iniciantes e ≥65, equilíbrio e controle quando compatíveis.
- Proposta editável, orçamento estimado de minutos, bloqueio de incompatibilidades, cobertura parcial explicitada, bloco de 1 ou 4 semanas com preservação de sessões e rascunhos.
- Referências gerais: CDC Physical Activity Basics — Older Adult Activity (https://www.cdc.gov/physical-activity-basics/guidelines/older-adults.html); limitações de bioimpedância, https://pmc.ncbi.nlm.nih.gov/articles/PMC8399582/.
- Homologação em aparelho, revisão profissional das fichas e novas imagens por exercício permanecem necessárias.

### 5.0.6 — 93 guias visuais e Coach híbrido
- 40 novos pares de fases independentes, 93 exercícios com 186 poses e 372 marcadores de atenção, incluindo os 53 guias anteriores. Imagens fotorealistas ilustrativas geradas, não registro de atletas reais; não constituem comprovação clínica da execução. Isometrias usam preparação/sustentação sem reprodução automática.
- Adaptação offline por familiaridade com movimentos registrados nos últimos 28 dias (opt-out) e recuperação autoinformada. Recuperação baixa reduz séries, complexidade e tempo (máximo 24 min, incluindo preparação). Não eleva cargas automaticamente.
- Refinamento generativo opcional, com consentimento por consulta, gateway HTTPS próprio, alternativas enumeradas por grupo, equipamento, tipo e duração. Nenhuma chave da OpenAI no app. Dados brutos, idade exata e medições corporais permanecem locais. A resposta só vira proposta após validação e confirmação; falhas preservam a proposta local.
- Gateway de referência e testes em `coach-gateway/`. Ainda não implantado nem exercitado com API real. Requer hospedagem, credenciais de servidor, TLS, monitoramento e controle de custos.
- Homologação física e profissional pendente: ver `HOMOLOGACAO-ANDROID.md`. APK isolado de 4.7/4.9, assinatura de debug não é assinatura oficial de publicação.
- O APK 5.0.6 foi isolado com identificador `br.com.atlasfit.motionpreview506` porque a assinatura de debug do CI difere da 5.0.5. Instala ao lado das versões anteriores; migre os registros por backup JSON sem desinstalar. Fotos permanecem no app de origem e não integram o backup.

## STRONGHI Motion 5.0.7 Preview — calistenia e Coach
- Biblioteca visual acessível também pelo treino/início, com filtros Calistenia, Sem equipamento e busca por grupo muscular. São 125 exercícios (32 novos de peso corporal, barras e apoios), com duas poses próprias, explicação e indicações técnicas; as ilustrações não são avaliação biomecânica.
- Ajustes concentra Coach, plano confirmado, preferências, bioimpedância e backup. Modelo híbrido: regras adaptativas locais e refinamento generativo por gateway HTTPS opcional previamente configurado; nenhum serviço externo foi implantado neste preview.
- Fichas podem ser personalizadas por data e modelos A/B/C e casa editados (adicionar/trocar/retirar/reordenar). Equipamentos, nível e restrições filtram novas opções. Templates antigos podem exigir revisão manual. Snapshots congelam a estrutura ao iniciar; histórico não é reescrito.
- Barra de orçamento inclui 4 min de preparação, execução e intervalos estimados. Cronômetro indica uso real; atingir o limite não encerra a atividade automaticamente. O plano respeita duração por dia e exibe quantidade por local.
- Justificativa baseada no objetivo, grupos cobertos/ausentes, anamnese, histórico e medidas comparáveis. Metas de processo e revisões em 4, 12 e 24 semanas; não garantem mudanças corporais nem substituem avaliação profissional. Apenas o bloco confirmado entra na agenda.
- Instalação isolada: `br.com.atlasfit.motionpreview507`. Backup JSON da versão anterior deve ser importado manualmente. Fotos locais não integram o arquivo.
