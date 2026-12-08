# Atlas Fit

Aplicativo Android em português para acompanhar as fichas A, B e C, os treinos no condomínio e a evolução corporal. Os registros ficam no aparelho.

## Treinos

- Segunda, quarta e sexta na academia. A versão completa alterna entre A, B e C a partir de 09/11/2026. As outras duas fichas são expressas e usam exercícios da ficha original.
- Terça com cardio e mobilidade no condomínio. Sábado com cardio e pesos.
- Marque cada exercício realizado e registre carga, séries e repetições, ou minutos para atividades por tempo.
- O relatório mostra dias ativos, sessões por modalidade e detalhes dos exercícios. Use os filtros de 7 dias, 30 dias ou todo o histórico.
- Os botões de execução abrem vídeos específicos no YouTube, com o canal identificado na tela.

## Bioimpedância

Acompanhe peso, percentual de gordura e massa adiposa em gráficos. O histórico também aceita cintura, IMC, água, massa muscular, massa livre de gordura, nível de gordura visceral e metabolismo basal. Registre as unidades como aparecem no laudo.

Para importar avaliações, abra **Evolução → Importar histórico de avaliações** e selecione um JSON com uma lista de avaliações. Exemplo de estrutura:

```json
[
  {"date":"2026-10-01","source":"Minha balança","weight":80.0,"fat":20.0,"fatKg":16.0}
]
```

Use uma data ISO e pelo menos um indicador. Os demais campos são `leanKg`, `muscle`, `water`, `waist`, `bmi`, `visceralLevel` e `bmrKcal`. As unidades opcionais `muscleUnit` e `waterUnit` aceitam `%` ou `kg`. `muscleUnit` também aceita `kg esquelética`. Datas e origens já registradas são ignoradas durante a importação.

## APK Android

[Baixar a versão publicada](https://github.com/stringhijocimar-cyber/Atlas-fit/releases/latest/download/atlas-fit.apk)

O APK de teste é destinado à instalação inicial. Uma atualização de uma instalação existente depende de ambas as versões terem a mesma assinatura.

## Compilação

Requer Android SDK 35, JDK 17 e Gradle 8.9.

```sh
gradle testDebugUnitTest assembleDebug
```

O APK local fica em `app/build/outputs/apk/debug/app-debug.apk`.

## Interface 2.0

A aba **Exercícios** reúne ilustrações em duas fases, músculos-alvo, instruções e links diretos para demonstrações. As fichas e as ilustrações são locais. O YouTube usa conexão à internet.

No modo treino, registre repetições e carga por série. Marcar uma série inicia o descanso configurado. O treino em andamento é salvo no aparelho, incluindo o cronômetro e os campos preenchidos. Finalize para gravar a sessão no histórico e consultar a evolução de carga por exercício.


## Imagens e vídeos na versão 2.1

A biblioteca e o modo treino usam ilustrações 3D geradas para o Atlas Fit. A galeria alterna as duas posições em sequência e permite pausar em qualquer uma delas. Verde identifica os músculos principais e âmbar identifica os auxiliares. A imagem do equipamento é uma referência visual com instruções de ajuste.

Os vídeos são links externos. A seleção prioriza Leandro Twin quando a demonstração corresponde à variante da ficha. Os créditos aparecem junto a cada link.

Referências para os grupos musculares e as variantes: [biblioteca de exercícios da ACE](https://www.acefitness.org/resources/everyone/exercise-library/), [biblioteca de exercícios da NASM](https://www.nasm.org/workout-exercise-guidance) e [estudo de ativação muscular em ângulos de supino](https://pmc.ncbi.nlm.nih.gov/articles/PMC7579505/).


## Versão 3.0
Painel de evolução, metas intermediárias, comparação de medidas, análise local, desempenho por grupo muscular, agenda por data, galeria privada e relatório PDF. O backup JSON mescla registros sem substituir valores existentes. Fotos ficam em armazenamento interno e não integram o backup JSON. A assinatura dos APKs de teste não é garantida entre builds; exporte o backup antes de atualizar. Nenhum dado pessoal é incluído no código.

## Atlas Coach 3.3.1
Planejamento local por regras com objetivo, dias, duração, experiência, foco muscular e equipamentos; a aplicação confirmada atualiza sete dias de agenda, preservando dias com registros/rascunhos. Metas opcionais, biblioteca existente, exercícios personalizados integrados ao histórico. Seis animações articuladas 2D com pausa e velocidade; demais exercícios mantêm poses e links de vídeo. Não é IA generativa, nem modelo 3D ou aconselhamento clínico. O catálogo atual é de academia.

### 3.3.2 — Animações anatômicas
As seis demonstrações contínuas retornam à arte anatômica original (sem bonecos esquemáticos). A transição usa deformação de malha guiada por pontos correspondentes nas duas poses; posições intermediárias são estimadas, não filmagem ou captura 3D. Controles de pausa, reinício, velocidade e modo de poses originais. Outros exercícios mantêm as imagens originais e vídeos.

### 3.4 — Atlas 3D
Visualizador OpenGL ES 2.0, malha humana MakeHuman CC0 com 13.380 vértices, 26.756 triângulos, deformação por pesos de esqueleto e câmera orbitável. Primeiros exercícios: tríceps pulley, elevação frontal e agachamento. A sinalização muscular é regional aproximada e as animações são didáticas, não captura de movimento. Arte original e vídeos permanecem disponíveis. Créditos em assets/anatomy/LICENSE.txt.

## STRONGHI 4.0
Nova identidade (Strong + Stringhi), mesmo applicationId e armazenamento. Coach com seleção visual de objetivo, Fuel com conteúdo educacional local e Analytics com relatório por período e gráficos PDF. Mantidos backups, histórico e visualizador 3D. Nome comercial sem pesquisa de registro de marca. Não é avaliação clínica nem IA generativa.

### 4.1 — Treino em qualquer lugar
26 novos exercícios com guias textuais, seleção explícita de equipamentos, filtros de baixo impacto, plano para casa/academia/viagem e edição antes de aplicar. Nome da categoria doméstica editável. Poses originais sem deformação por interpolação; 3D real preservado nos três exercícios já suportados. Novos guias ainda não têm arte dedicada ou vídeo verificado; pesquisa externa claramente indicada. As categorias de máquinas representam disponibilidade do aparelho correspondente; confira a ficha antes de aplicar.

### 4.2 — Motion Pro / Ficha A
Visualizador 3D com trajetórias dedicadas para todos os nove exercícios da ficha A (incluindo esteira) e agachamento da ficha B. Cinemática de dois segmentos, controles de início/final, rotação, zoom, pausa e velocidade; máquinas ilustrativas simplificadas. Poses originais preservadas. Teste de cobertura do catálogo; não equivale a validação biomecânica ou visual no dispositivo. Fichas B/C e calistenia ainda têm exercícios pendentes de animação 3D.

### 4.3 — Motion Pro / Fichas B e C
Mais 15 exercícios tridimensionais: extensora, leg press horizontal, flexoras sentada e deitada, adutora, panturrilha sentada, puxada alta, três remadas, fly inverso, encolhimento, rosca martelo, Scott e bicicleta. 25 movimentos únicos das fichas A/B/C; equipamentos e regiões musculares ilustrativos. Controles e poses originais mantidos. Ainda não há validação biomecânica ou visual em dispositivo; os exercícios de casa/calistenia, mobilidade e pesos livres genéricos não têm animação 3D própria.

### 4.4 — Motion Pro / Casa e calistenia
26 trajetórias domésticas específicas com modelo 3D, equipamentos ilustrativos quando aplicáveis e controles de reprodução. Total: 51 dos 53 registros da biblioteca, com mobilidade e pesos livres genéricos excluídos por não representarem exercícios únicos. Poses originais das fichas A/B/C preservadas. As novas animações são demonstrações aproximadas; testes de cobertura não validam qualidade visual, contato ou biomecânica. Links de busca de vídeos domésticos continuam não verificados.

### 4.5 — Identidade STRONGHI
Símbolo geométrico consistente no cabeçalho e ícone, slogan e nomenclatura dos módulos. Objetivos com cartões maiores e seleção explícita. Fuel com abas pré/durante/pós e ilustrações alimentares próprias offline (não são as fotografias das referências). Mantém as 51 animações da versão 4.4 e armazenamento existente.
