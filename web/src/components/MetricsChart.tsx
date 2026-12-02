import { Group, Text } from '@mantine/core';
import { formatNumber } from '../lib/format.ts';
import { chartGeometry, recentAverage } from '../lib/metrics.ts';
import { useUi } from '../state/ui.ts';

const WIDTH = 300;
const HEIGHT = 80;
const MARK_COLORS = { joined: '#59A14F', left: '#E15759' };

function Figure({ label, value }: { label: string; value: string }) {
  return (
    <Text size="xs" c="dimmed">
      {label}{' '}
      <Text span c="bright" ff="monospace">
        {value}
      </Text>
    </Text>
  );
}

/**
 * Métricas (ticks por segundo na média dos últimos 5 s; tick médio e overhead de coordenação do último
 * segundo) e o gráfico de ticks por segundo dos últimos 60 s, com marcadores verticais na entrada (verde)
 * e na saída (vermelho) de workers. A borda direita é a amostra ou o marcador mais recente: o gráfico
 * anda quando chegam métricas (1 por segundo).
 */
export function MetricsChart() {
  const metrics = useUi((state) => state.metrics);
  const series = useUi((state) => state.series);
  const now = Math.max(series.samples.at(-1)?.at ?? 0, series.marks.at(-1)?.at ?? 0);
  const chart = chartGeometry(series, now, WIDTH, HEIGHT);
  const average = recentAverage(series, now);
  const ms = (value: number | undefined) => (value === undefined ? '—' : `${formatNumber(value)} ms`);

  return (
    <div>
      <Group gap="md" mb={6}>
        <Figure label="ticks/s" value={average === null ? '—' : formatNumber(average)} />
        <Figure label="tick" value={ms(metrics?.avgTickMs)} />
        <Figure label="overhead" value={ms(metrics?.avgOverheadMs)} />
      </Group>
      <svg viewBox={`0 0 ${WIDTH} ${HEIGHT}`} width="100%" height={HEIGHT} preserveAspectRatio="none" role="img" aria-label="Ticks por segundo nos últimos 60 s">
        <rect width={WIDTH} height={HEIGHT} fill="#0b1020" />
        <line x1={0} y1={HEIGHT / 2} x2={WIDTH} y2={HEIGHT / 2} stroke="#2c2e33" strokeDasharray="3 3" />
        {chart.marks.map((mark, i) => (
          <line key={i} x1={mark.x} y1={0} x2={mark.x} y2={HEIGHT} stroke={MARK_COLORS[mark.kind]} strokeWidth={1.5} vectorEffect="non-scaling-stroke" />
        ))}
        <polyline points={chart.points} fill="none" stroke="#8EC5FF" strokeWidth={1.5} vectorEffect="non-scaling-stroke" />
      </svg>
      <Group justify="space-between">
        <Text size="xs" c="dimmed">
          −60 s
        </Text>
        <Text size="xs" c="dimmed">
          escala: 0 a {chart.top} ticks/s
        </Text>
        <Text size="xs" c="dimmed">
          agora
        </Text>
      </Group>
    </div>
  );
}
