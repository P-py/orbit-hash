import { Text } from '@mantine/core';
import { WORKER_COLORS } from '../lib/palette.ts';
import { arcPath, polar, ringArcs } from '../lib/ring.ts';
import { useUi } from '../state/ui.ts';
import classes from './RingView.module.css';

const SIZE = 150;
const CENTER = SIZE / 2;
const OUTER = 70;
const INNER = 56;
const POINTS_RADIUS = 63;

/**
 * Anel de hash consistente: os trechos de cada worker na cor dele, com os 128 × N nós virtuais marcados
 * por pontos escuros. Quando chega
 * um rebalanceamento, o anel pisca e mostra por 8 s quantos corpos mudaram de dono comparado ao módulo
 * (animações CSS reiniciadas pela `key`, a cada rebalanceamento).
 */
export function RingView() {
  const cluster = useUi((state) => state.cluster);
  const lastRebalance = useUi((state) => state.lastRebalance);

  const colorOf = new Map(cluster.workers.map((worker) => [worker.workerId, WORKER_COLORS[worker.colorIndex % WORKER_COLORS.length]]));
  const color = (workerId: string) => colorOf.get(workerId) ?? '#5c5f66';

  return (
    <div style={{ textAlign: 'center' }}>
      <svg
        key={`anel-${lastRebalance?.at ?? 0}`}
        className={lastRebalance ? classes.flash : undefined}
        viewBox={`0 0 ${SIZE} ${SIZE}`}
        width={SIZE}
        height={SIZE}
        role="img"
        aria-label="Anel de hash consistente"
      >
        <circle cx={CENTER} cy={CENTER} r={(OUTER + INNER) / 2} fill="none" stroke="#2c2e33" strokeWidth={OUTER - INNER} />
        {ringArcs(cluster.ring).map((arc) => (
          <path
            key={`${arc.workerId}-${arc.start}`}
            d={arcPath(CENTER, CENTER, OUTER, INNER, arc.start, arc.end)}
            fill={color(arc.workerId)}
            fillOpacity={0.85}
          />
        ))}
        {cluster.ring.map((point) => {
          const [x, y] = polar(CENTER, CENTER, POINTS_RADIUS, point.angle);
          return <circle key={`${point.workerId}-${point.angle}`} cx={x} cy={y} r={0.9} fill="#0b1020" fillOpacity={0.6} />;
        })}
        <text x={CENTER} y={CENTER - 2} textAnchor="middle" fill="#e6edf3" fontSize={20} fontWeight={700}>
          {cluster.workers.length}
        </text>
        <text x={CENTER} y={CENTER + 13} textAnchor="middle" fill="#909296" fontSize={9}>
          {cluster.workers.length === 1 ? 'worker' : 'workers'}
        </text>
        <text x={CENTER} y={CENTER + 24} textAnchor="middle" fill="#909296" fontSize={9}>
          {cluster.virtualNodesPerWorker} nós cada
        </text>
      </svg>
      {lastRebalance && (
        <Text key={`texto-${lastRebalance.at}`} className={classes.text} size="xs" c="yellow.3" data-testid="rebalance-text">
          ⚖️ {lastRebalance.text}
        </Text>
      )}
    </div>
  );
}
