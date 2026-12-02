-- Checkpoints do universo e resultados de benchmark (docs/09, fase 8).

create table checkpoint (
    id           bigserial primary key,
    universe_id  text        not null,
    scenario_id  text        not null,
    tick         bigint      not null,
    sim_time     double precision not null,
    body_count   integer     not null,
    payload      bytea       not null,          -- UniverseSnapshot serializado em protobuf
    created_at   timestamptz not null default now()
);
-- O mais recente é o de maior id: carregar um cenário volta o tick a 0 (decisão D60).
create index idx_checkpoint_universe_id on checkpoint (universe_id, id desc);

create table benchmark_run (
    id               text primary key,
    label            text,
    workers          integer not null,
    bodies           integer not null,
    ticks            integer not null,
    avg_tick_ms      double precision not null,
    p95_tick_ms      double precision not null,
    avg_compute_ms   double precision not null,
    avg_overhead_ms  double precision not null,
    created_at       timestamptz not null default now()
);
