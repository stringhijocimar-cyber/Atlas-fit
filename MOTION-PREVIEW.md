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
