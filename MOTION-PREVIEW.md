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
