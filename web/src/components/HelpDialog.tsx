import { Group, Kbd, List, Modal, Stack, Table, Text, Title } from '@mantine/core';
import { SHORTCUT_HELP } from '../lib/shortcuts.ts';
import { useUi } from '../state/ui.ts';

/** Janela de ajuda: gestos do mouse, ferramentas e atalhos de teclado. */
export function HelpDialog() {
  const open = useUi((state) => state.helpOpen);
  const setHelpOpen = useUi((state) => state.setHelpOpen);

  return (
    <Modal opened={open} onClose={() => setHelpOpen(false)} title="Ajuda" size="lg">
      <Stack gap="md">
        <Stack gap={4}>
          <Title order={6}>Mouse</Title>
          <List size="sm" spacing={2}>
            <List.Item>Botão esquerdo: usa a ferramenta escolhida na barra do topo.</List.Item>
            <List.Item>Roda: aproxima e afasta no ponto do ponteiro.</List.Item>
            <List.Item>Botão direito ou do meio, arrastando: move a câmera.</List.Item>
          </List>
        </Stack>
        <Stack gap={4}>
          <Title order={6}>Ferramentas</Title>
          <List size="sm" spacing={2}>
            <List.Item>Selecionar: clique num corpo para ver os dados e a órbita prevista.</List.Item>
            <List.Item>
              Planeta, Estrela, Asteroide e Buraco negro: pressione onde o corpo vai nascer e arraste. A seta é a
              velocidade; 100 pixels dão a órbita circular naquele ponto. A massa vem do slider do painel esquerdo.
            </List.Item>
            <List.Item>Empurrar: clique num corpo e arraste; a seta é a variação de velocidade.</List.Item>
          </List>
          <Text size="xs" c="dimmed">
            O universo é compartilhado: todos os conectados veem o que você cria, empurra ou remove.
          </Text>
        </Stack>
        <Stack gap={4}>
          <Title order={6}>Atalhos</Title>
          <Table verticalSpacing={4} fz="sm">
            <Table.Tbody>
              {SHORTCUT_HELP.map((help) => (
                <Table.Tr key={help.description}>
                  <Table.Td w={120}>
                    <Group gap={4}>
                      {help.keys.map((key) => (
                        <Kbd key={key}>{key}</Kbd>
                      ))}
                    </Group>
                  </Table.Td>
                  <Table.Td>{help.description}</Table.Td>
                </Table.Tr>
              ))}
            </Table.Tbody>
          </Table>
        </Stack>
      </Stack>
    </Modal>
  );
}
